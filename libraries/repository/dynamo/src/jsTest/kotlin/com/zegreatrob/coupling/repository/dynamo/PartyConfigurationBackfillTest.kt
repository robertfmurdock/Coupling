package com.zegreatrob.coupling.repository.dynamo

import com.zegreatrob.coupling.model.Record
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.defaultParty
import com.zegreatrob.coupling.repository.dynamo.external.awslibdynamodb.DynamoDBDocumentClient
import com.zegreatrob.coupling.repository.dynamo.external.awslibdynamodb.TransactWriteCommand
import com.zegreatrob.coupling.repository.dynamo.external.awslibdynamodb.TransactionCanceledError
import com.zegreatrob.coupling.repository.dynamo.external.awslibdynamodb.TypedQueryCommand
import com.zegreatrob.coupling.repository.dynamo.external.deleteIt
import com.zegreatrob.coupling.repository.dynamo.external.get
import com.zegreatrob.coupling.repository.dynamo.external.put
import com.zegreatrob.coupling.repository.dynamo.external.query
import com.zegreatrob.coupling.repository.party.PartyDetailsGet
import com.zegreatrob.coupling.repository.party.PartyIdLoadSyntax
import com.zegreatrob.coupling.repository.validation.MagicClock
import com.zegreatrob.coupling.stubmodel.stubPartyDetails
import com.zegreatrob.coupling.stubmodel.stubUserDetails
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.testmints.async.asyncSetup
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.await
import kotlinx.coroutines.promise
import kotlin.js.Json
import kotlin.js.json
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.time.Instant

class PartyConfigurationBackfillTest {

    @Test
    fun loadImportsBeforeReturningCurrentParty() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Source")
    } exercise {
        loadParty()
    } verify { result ->
        result?.data?.name.assertIsEqualTo("Source")
        checkpoint()?.get("complete").assertIsEqualTo(true)
    }

    @Test
    fun loadRejectsAnUnavailableRunEvenWhenCoreHasAParty() = asyncSetup(Fixture()) {
        prepare()
        changePhase("DISABLED")
        TargetPartyConfigurationRepository(actor.id, MagicClock()).save(party)
    } exercise {
        assertFailsWith<IllegalStateException> { loadParty() }
    } verify {
        checkpoint().assertIsEqualTo(null)
        metadata()?.get("name").assertIsEqualTo(party.name)
    }

    @Test
    fun importsAllPagesAndReplaysWithoutDuplicatingHistory() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Original")
        source("20240102000000.000", "Updated")
        source("20240103000000.000", "Current")
        source("20240101000000.000", "Integration", id = "INTEGRATION-${party.id.value}")
    } exercise {
        val sourceBefore = JSON.stringify(legacy().toTypedArray())
        val first = loadParty(pageSize = 1)
        val persisted = importProgress()
        val second = loadParty(pageSize = 1)
        ImportReplay(first, second, persisted) to sourceBefore
    } verify { (replayResult, sourceBefore) ->
        val (first, second, persisted) = replayResult
        persisted.checkpoint?.get("completedCount").assertIsEqualTo(3)
        persisted.checkpoint?.get("lastKey").assertIsEqualTo("20240103000000.000")
        persisted.checkpoint?.get("complete").assertIsEqualTo(true)
        second.assertIsEqualTo(first)
        importProgress().assertMatches(persisted)
        val revisions = persisted.history
        revisions.map { it["version"] }.assertIsEqualTo(listOf(1, 2, 3))
        revisions.map { it["actorId"] }.assertIsEqualTo(List(3) { actor.id.value.toString() })
        revisions.map { it["timestamp"] }.assertIsEqualTo(listOf("20240101000000.000", "20240102000000.000", "20240103000000.000"))
        revisions.map { it["party"].unsafeCast<Json>()["name"] }.assertIsEqualTo(listOf("Original", "Updated", "Current"))
        revisions.map { it["SK"].toString() }.let { it.assertIsEqualTo(it.sorted()) }
        val current = first
        current?.data.assertIsEqualTo(defaultParty.copy(id = party.id, name = "Current", defaultBadgeName = "", alternateBadgeName = ""))
        current?.timestamp.assertIsEqualTo(Instant.parse("2024-01-03T00:00:00Z"))
        current?.modifyingUserId.assertIsEqualTo(actor.id.value)
        ledger()?.get("phase").assertIsEqualTo("BACKFILLING")
        JSON.stringify(legacy().toTypedArray()).assertIsEqualTo(sourceBefore)
    }

    @Test
    fun completedSnapshotImportsMultiplePagesOfLaterRevisions() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Snapshot")
        loadParty()
        source("20240102000000.000", "First append")
        source("20240103000000.000", "Second append")
    } exercise {
        loadParty(pageSize = 1)
    } verify { result ->
        result?.data?.name.assertIsEqualTo("Second append")
        history().map { it["party"].unsafeCast<Json>()["name"] }.assertIsEqualTo(listOf("Snapshot", "First append", "Second append"))
        metadata()?.get("name").assertIsEqualTo("Second append")
    }

    @Test
    fun completedEmptySnapshotImportsFirstRevision() = asyncSetup(Fixture()) {
        prepare()
        loadParty()
        source("20240101000000.000", "First")
    } exercise {
        loadParty()
    } verify { result ->
        result?.data?.name.assertIsEqualTo("First")
        history().single()["timestamp"].assertIsEqualTo("20240101000000.000")
        metadata()?.get("name").assertIsEqualTo("First")
    }

    @Test
    fun lateLegacyRevisionIsImportedOnceWithoutReplacingCurrentMetadata() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "First")
        source("20240103000000.000", "Current")
        loadParty()
        source("20240102000000.000", "Late", deleted = true)
    } exercise {
        val before = JSON.stringify(metadata())
        val result = loadParty(pageSize = 1)
        val persisted = importProgress()
        val replay = loadParty(pageSize = 1)
        ImportReplay(result, replay, persisted) to before
    } verify { (replayResult, before) ->
        val (result, replay, persisted) = replayResult
        result?.data?.name.assertIsEqualTo("Current")
        replay.assertIsEqualTo(result)
        persisted.checkpoint?.get("completedCount").assertIsEqualTo(3)
        persisted.checkpoint?.get("lastKey").assertIsEqualTo("20240103000000.000")
        persisted.checkpoint?.get("complete").assertIsEqualTo(true)
        importProgress().assertMatches(persisted)
        val revisions = persisted.history
        revisions.map { it["party"].unsafeCast<Json>()["name"] }.assertIsEqualTo(listOf("First", "Late", "Current"))
        revisions.map { it["version"] }.assertIsEqualTo(listOf(1, 3, 2))
        revisions.map { it["isDeleted"] }.assertIsEqualTo(listOf(false, true, false))
        JSON.stringify(metadata()).assertIsEqualTo(before)
    }

    @Test
    fun laterAppendAdvancesMetadataAfterImportingAnOlderRevision() = asyncSetup(Fixture()) {
        prepare()
        source("20240103000000.000", "Current")
        loadParty()
        source("20240102000000.000", "Late")
        loadParty()
        source("20240104000000.000", "Append")
    } exercise {
        loadParty()
    } verify { result ->
        result?.data?.name.assertIsEqualTo("Append")
        metadata()?.get("name").assertIsEqualTo("Append")
        metadata()?.get("version").assertIsEqualTo(3)
    }

    @Test
    fun missingOlderHistoryIsRecreatedWithItsOriginalIdentity() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "First", deleted = true)
        source("20240102000000.000", "Current")
        loadParty()
        val older = history().first()
        removedRevision = older
        removeHistory(older)
    } exercise {
        loadParty(pageSize = 1)
    } verify { result ->
        result?.data?.name.assertIsEqualTo("Current")
        val recovered = history().first()
        val original = checkNotNull(removedRevision)
        listOf("SK", "timestamp", "actorId", "action", "source", "sourceId", "sourceTimestamp", "isDeleted").forEach { field ->
            recovered[field].assertIsEqualTo(original[field])
        }
        JSON.stringify(recovered["party"]).assertIsEqualTo(JSON.stringify(original["party"]))
        metadata()?.get("version").assertIsEqualTo(2)
    }

    @Test
    fun appendResumesCheckpointWrittenBeforeMetadataVersionWasStored() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "First")
        loadParty()
        val state = checkpoint()!!
        js("delete state.metadataVersion")
        put("test-coupling-core", state)
        source("20240102000000.000", "Append")
    } exercise {
        loadParty()
    } verify { result ->
        result?.data?.name.assertIsEqualTo("Append")
        checkpoint()?.get("metadataVersion").assertIsEqualTo(2)
        history().map { it["version"] }.assertIsEqualTo(listOf(1, 2))
    }

    @Test
    fun appendDuringComparisonIsPickedUpOnTheNextLoad() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Original")
        loadParty()
    } exercise {
        val syntax = interceptCommands { command ->
            if (command is TypedQueryCommand && command.input.tableName == "test-coupling-history") {
                source("20240102000000.000", "Concurrent append")
            }
        }
        val bounded = loadParty(syntax)
        val next = loadParty()
        bounded to next
    } verify { (bounded, next) ->
        bounded?.data?.name.assertIsEqualTo("Original")
        next?.data?.name.assertIsEqualTo("Concurrent append")
        history().map { it["timestamp"] }.assertIsEqualTo(listOf("20240101000000.000", "20240102000000.000"))
    }

    @Test
    fun reconciliationResumesAfterLosingAnOlderRevisionWriteResponse() = asyncSetup(Fixture()) {
        prepare()
        source("20240103000000.000", "Current")
        loadParty()
        source("20240101000000.000", "First late arrival")
        source("20240102000000.000", "Second late arrival")
    } exercise {
        val syntax = interceptTransactions(after = { transaction ->
            if (transaction.input.transactItems.any { it.put?.tableName == "test-coupling-history" }) error("response lost")
        }) { }
        val failure = assertFailsWith<IllegalStateException> { loadParty(syntax, pageSize = 1) }
        val interruptedHistory = history()
        val result = loadParty(pageSize = 1)
        Triple(failure, interruptedHistory, result)
    } verify { (failure, interruptedHistory, result) ->
        failure.message.assertIsEqualTo("response lost")
        interruptedHistory.map { it["timestamp"] }.assertIsEqualTo(listOf("20240101000000.000", "20240103000000.000"))
        result?.data?.name.assertIsEqualTo("Current")
        history().map { it["timestamp"] }.assertIsEqualTo(listOf("20240101000000.000", "20240102000000.000", "20240103000000.000"))
        checkpoint()?.get("completedCount").assertIsEqualTo(3)
    }

    @Test
    fun changedLegacyRevisionIsReportedWithoutOverwritingTheImport() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Imported")
        loadParty()
        source("20240101000000.000", "Changed")
    } exercise {
        assertFailsWith<IllegalStateException> { loadParty() }
    } verify { failure ->
        failure.message.assertIsEqualTo("Catch-up conflict for party ${party.id.value} through 20240101000000.000 at 20240101000000.000")
        history().single()["party"].unsafeCast<Json>()["name"].assertIsEqualTo("Imported")
        metadata()?.get("name").assertIsEqualTo("Imported")
    }

    @Test
    fun targetOnlyHistoryOnALaterPageStopsLoad() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Source")
        loadParty()
        put("test-coupling-history", history().single().also { it["SK"] = "REV#zz-extra" })
    } exercise {
        assertFailsWith<IllegalStateException> { loadParty(pageSize = 1) }
    } verify { failure ->
        failure.message?.contains("target-only History").assertIsEqualTo(true)
        history().size.assertIsEqualTo(2)
        metadata()?.get("name").assertIsEqualTo("Source")
    }

    @Test
    fun unexpectedCoreForAnEmptySourceStopsLoad() = asyncSetup(Fixture()) {
        prepare()
        loadParty()
        put("test-coupling-core", json("PK" to "PARTY#${party.id.value}", "SK" to "META", "name" to party.name))
    } exercise {
        assertFailsWith<IllegalStateException> { loadParty() }
    } verify { failure ->
        failure.message?.contains("Core differs").assertIsEqualTo(true)
        metadata()?.get("name").assertIsEqualTo(party.name)
        checkpoint()?.get("completedCount").assertIsEqualTo(0)
    }

    @Test
    fun changedCoreContentStopsLoadWithoutAnAppend() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Source")
        loadParty()
        put("test-coupling-core", metadata()!!.also { it["name"] = "Target edit" })
    } exercise {
        assertFailsWith<IllegalStateException> { loadParty() }
    } verify { failure ->
        failure.message?.contains("Core differs").assertIsEqualTo(true)
        metadata()?.get("name").assertIsEqualTo("Target edit")
        history().size.assertIsEqualTo(1)
    }

    @Test
    fun appendDoesNotOverwriteCoreChangedAfterItsOwnershipWasRead() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Source")
        loadParty()
        source("20240102000000.000", "Append")
    } exercise {
        val syntax = interceptTransactions { transaction ->
            if (transaction.input.transactItems.any { it.put?.tableName == "test-coupling-history" }) {
                put("test-coupling-core", metadata()!!.also { it["name"] = "Target edit" })
            }
        }
        runCatching { loadParty(syntax) }.exceptionOrNull()
    } verify { failure ->
        failure?.unsafeCast<TransactionCanceledError>()?.name.assertIsEqualTo("TransactionCanceledException")
        metadata()?.get("name").assertIsEqualTo("Target edit")
        history().size.assertIsEqualTo(1)
        checkpoint()?.get("completedCount").assertIsEqualTo(1)
    }

    @Test
    fun matchingTargetEditsToCoreAndHistoryDoNotGrantAppendOwnership() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Source")
        loadParty()
        val revision = history().single()
        revision["party"].unsafeCast<Json>()["name"] = "Target edit"
        put("test-coupling-history", revision)
        put("test-coupling-core", metadata()!!.also { it["name"] = "Target edit" })
        source("20240102000000.000", "Append")
    } exercise {
        assertFailsWith<IllegalStateException> { loadParty() }
    } verify { failure ->
        failure.message?.contains("Catch-up conflict").assertIsEqualTo(true)
        metadata()?.get("name").assertIsEqualTo("Target edit")
        history().size.assertIsEqualTo(1)
        checkpoint()?.get("completedCount").assertIsEqualTo(1)
    }

    @Test
    fun historyDisappearingDuringComparisonStopsLoad() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Source")
        loadParty()
    } exercise {
        val syntax = interceptCommands { command ->
            if (command is TypedQueryCommand && command.input.tableName == "test-coupling-history") {
                removeHistory(history().single())
            }
        }
        assertFailsWith<IllegalStateException> { loadParty(syntax) }
    } verify { failure ->
        failure.message?.contains("Incomplete catch-up").assertIsEqualTo(true)
        history().assertIsEqualTo(emptyList())
        metadata()?.get("name").assertIsEqualTo("Source")
    }

    @Test
    fun incompleteHistoryStopsLoadBeforeReadingCore() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Source")
        loadParty()
        removeHistory(history().single())
    } exercise {
        assertFailsWith<IllegalStateException> {
            loadParty(target = PartyDetailsGet { error("Core read was attempted") })
        }
    } verify { failure ->
        failure.message.assertIsEqualTo("Incomplete catch-up for party ${party.id.value} through 20240101000000.000")
        history().assertIsEqualTo(emptyList())
        metadata()?.get("name").assertIsEqualTo("Source")
    }

    @Test
    fun interruptionResumesFromTheLastAtomicCheckpointAndExcludesLaterWrites() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "First")
        source("20240102000000.000", "Snapshot")
    } exercise {
        var imports = 0
        val syntax = interceptTransactions { command ->
            if (command.input.transactItems.any { it.put?.tableName == "test-coupling-history" }) {
                imports++
                if (imports == 2) error("interrupted")
            }
        }
        assertFailsWith<IllegalStateException> {
            loadParty(syntax, pageSize = 1)
        }
        val interruptedCheckpoint = checkpoint()
        val interruptedHistory = history()
        val interruptedMetadata = metadata()
        source("20240103000000.000", "Outside snapshot")
        val result = loadParty(pageSize = 1)
        ResumeResult(interruptedCheckpoint, interruptedHistory, interruptedMetadata, result)
    } verify { result ->
        result.checkpoint?.get("completedCount").assertIsEqualTo(1)
        result.history.size.assertIsEqualTo(1)
        result.metadata?.get("name").assertIsEqualTo("First")
        result.result?.data?.name.assertIsEqualTo("Snapshot")
        history().size.assertIsEqualTo(2)
        metadata()?.get("name").assertIsEqualTo("Snapshot")
    }

    @Test
    fun deletedLatestRevisionLeavesNoCurrentMetadata() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "First")
        source("20240102000000.000", "First", deleted = true)
    } exercise {
        loadParty()
    } verify { result ->
        result.assertIsEqualTo(null)
        metadata().assertIsEqualTo(null)
        history().map { it["action"] }.assertIsEqualTo(listOf("SAVE_PARTY", "DELETE_PARTY"))
        history().map { it["isDeleted"] }.assertIsEqualTo(listOf(false, true))
    }

    @Test
    fun restorationAfterDeletionRecreatesCurrentMetadata() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "First")
        source("20240102000000.000", "First", deleted = true)
        source("20240103000000.000", "Restored")
    } exercise {
        loadParty()
    } verify {
        metadata()?.get("name").assertIsEqualTo("Restored")
        metadata()?.get("version").assertIsEqualTo(3)
        history().size.assertIsEqualTo(3)
    }

    @Test
    fun absentPartyCompletesAnEmptySnapshot() = asyncSetup(Fixture()) {
        prepare()
    } exercise {
        loadParty()
    } verify { result ->
        result.assertIsEqualTo(null)
        checkpoint()?.get("completedCount").assertIsEqualTo(0)
        checkpoint()?.get("lastKey").assertIsEqualTo(null)
        history().assertIsEqualTo(emptyList())
        checkpoint()?.get("complete").assertIsEqualTo(true)
    }

    @Test
    fun existingTargetMetadataFailsWithoutHistoryOrCheckpointAdvancement() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Source")
        TargetPartyConfigurationRepository(actor.id, MagicClock()).save(party)
    } exercise {
        val failure = try {
            loadParty()
            null
        } catch (error: Throwable) {
            error
        }
        failure
    } verify { failure ->
        (failure != null).assertIsEqualTo(true)
        metadata()?.get("name").assertIsEqualTo(party.name)
        history().size.assertIsEqualTo(1)
        checkpoint().assertIsEqualTo(null)
    }

    @Test
    fun unsupportedLedgerIsPreservedAndNoImportStarts() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Source")
        val state = ledger()!!
        state["targetSchemaVersion"] = 2
        put("test-coupling-core", state)
    } exercise {
        assertFailsWith<IllegalStateException> {
            loadParty()
        }
    } verify {
        ledger()?.get("targetSchemaVersion").assertIsEqualTo(2)
        checkpoint().assertIsEqualTo(null)
        history().assertIsEqualTo(emptyList())
    }

    @Test
    fun competingWorkerCannotAdvanceAStaleCheckpoint() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "First")
        source("20240102000000.000", "Second")
        source("20240103000000.000", "Third")
    } exercise {
        var imports = 0
        val syntax = interceptTransactions { transaction ->
            if (transaction.input.transactItems.any { it.put?.tableName == "test-coupling-history" }) {
                imports++
                if (imports == 2) loadParty(pageSize = 1)
            }
        }
        val failure = try {
            loadParty(syntax, pageSize = 1)
            null
        } catch (error: Throwable) {
            error
        }
        failure to loadParty()
    } verify { (failure, replay) ->
        failure?.unsafeCast<TransactionCanceledError>()?.name.assertIsEqualTo("TransactionCanceledException")
        replay?.data?.name.assertIsEqualTo("Third")
        history().map { it["version"] }.assertIsEqualTo(listOf(1, 2, 3))
        metadata()?.get("name").assertIsEqualTo("Third")
        checkpoint()?.get("completedCount").assertIsEqualTo(3)
    }

    @Test
    fun ledgerVersionChangeDuringImportPreventsAllRevisionEffects() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Source")
    } exercise {
        val syntax = interceptTransactions { transaction ->
            if (transaction.input.transactItems.any { it.put?.tableName == "test-coupling-history" }) {
                val state = ledger()!!
                state["ledgerVersion"] = state["ledgerVersion"].unsafeCast<Number>().toInt() + 1
                put("test-coupling-core", state)
            }
        }
        try {
            loadParty(syntax)
            null
        } catch (error: Throwable) {
            error
        }
    } verify { failure ->
        failure?.unsafeCast<TransactionCanceledError>()?.name.assertIsEqualTo("TransactionCanceledException")
        checkpoint()?.get("completedCount").assertIsEqualTo(0)
        history().assertIsEqualTo(emptyList())
        metadata().assertIsEqualTo(null)
    }

    @Test
    fun missingLedgerSchemaIsRejectedBeforeAnyWrites() = asyncSetup(Fixture()) {
        prepare()
        val state = ledger()!!
        js("delete state.targetSchemaVersion")
        put("test-coupling-core", state)
    } exercise {
        assertFailsWith<IllegalStateException> {
            loadParty()
        }
    } verify { failure ->
        failure.message.assertIsEqualTo("Unsupported target schema version in MIGRATION#$stage")
        checkpoint().assertIsEqualTo(null)
    }

    @Test
    fun dualWriteAndCutoverLedgersRejectBackfill() = asyncSetup(object {
        val dualWrite = Fixture()
        val cutover = Fixture()
    }) {
        dualWrite.prepare()
        cutover.prepare()
        dualWrite.changePhase("DUAL_WRITE")
        cutover.changePhase("CUTOVER")
    } exercise {
        assertFailsWith<IllegalStateException> { dualWrite.loadParty() }
        assertFailsWith<IllegalStateException> { cutover.loadParty() }
    } verify {
        dualWrite.ledger()?.get("phase").assertIsEqualTo("DUAL_WRITE")
        cutover.ledger()?.get("phase").assertIsEqualTo("CUTOVER")
        dualWrite.checkpoint().assertIsEqualTo(null)
        cutover.checkpoint().assertIsEqualTo(null)
    }

    @Test
    fun differentRunCannotTakeOverAnExistingCheckpoint() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Source")
        loadParty()
        val state = ledger()!!
        state["activeRunId"] = "different-run"
        put("test-coupling-core", state)
    } exercise {
        assertFailsWith<IllegalStateException> { loadParty() }
    } verify {
        checkpoint()?.get("runId").assertIsEqualTo(runId)
        history().size.assertIsEqualTo(1)
    }

    @Test
    fun lostTransactionResponseReplaysTheDurableOutcome() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Source")
    } exercise {
        val syntax = interceptTransactions(after = { transaction ->
            if (transaction.input.transactItems.any { it.put?.tableName == "test-coupling-history" }) error("response lost")
        }) { }
        assertFailsWith<IllegalStateException> {
            loadParty(syntax)
        }
        val committedCheckpoint = JSON.stringify(checkpoint())
        val replay = loadParty()
        replay to committedCheckpoint
    } verify { (replay, committedCheckpoint) ->
        replay?.data?.name.assertIsEqualTo("Source")
        history().size.assertIsEqualTo(1)
        metadata()?.get("version").assertIsEqualTo(1)
        JSON.stringify(checkpoint()).assertIsEqualTo(committedCheckpoint)
        Regex("[0-9a-f]{64}").matches(checkpoint()!!["checksum"].toString()).assertIsEqualTo(true)
    }

    @Test
    fun historyCollisionDuringImportDoesNotAdvanceMetadataOrCheckpoint() = asyncSetup(Fixture()) {
        prepare()
        source("20240101000000.000", "Source")
    } exercise {
        val syntax = interceptTransactions { transaction ->
            transaction.input.transactItems.mapNotNull { it.put }.find { it.tableName == "test-coupling-history" }?.let {
                put("test-coupling-history", json("PK" to it.item["PK"], "SK" to it.item["SK"], "marker" to "preexisting"))
            }
        }
        try {
            loadParty(syntax)
            null
        } catch (error: Throwable) {
            error
        }
    } verify { failure ->
        failure?.unsafeCast<TransactionCanceledError>()?.name.assertIsEqualTo("TransactionCanceledException")
        metadata().assertIsEqualTo(null)
        checkpoint()?.get("completedCount").assertIsEqualTo(0)
        history().single()["marker"].assertIsEqualTo("preexisting")
    }

    @Test
    fun disabledLedgerCannotResumeAnExistingCheckpoint() = asyncSetup(Fixture()) {
        prepare()
        loadParty()
        changePhase("DISABLED")
    } exercise {
        assertFailsWith<IllegalStateException> {
            loadParty()
        }
    } verify {
        ledger()?.get("phase").assertIsEqualTo("DISABLED")
        checkpoint()?.get("complete").assertIsEqualTo(true)
    }
}

private class Fixture {
    val party = stubPartyDetails()
    val actor = stubUserDetails()
    val stage = "party-backfill-${party.id.value}"
    val runId = "run-${party.id.value}"
    var removedRevision: Json? = null

    suspend fun loadParty(
        syntax: DynamoDBSyntax = DynamoDbProvider,
        pageSize: Int = 100,
        target: PartyDetailsGet = TargetPartyConfigurationRepository(actor.id, MagicClock(), dynamoDBSyntax = syntax),
    ) = with(object : PartyIdLoadSyntax {
        override val partyRepository = DynamoMigrationPartyRepository(stage, target, syntax, pageSize)
    }) { party.id.load() }

    suspend fun prepare() {
        TargetSchemaBootstrap.ensureUncached(stage, MigrationMode.DISABLED)
        val state = ledger()!!
        state["phase"] = "BACKFILLING"
        state["activeRunId"] = runId
        put("test-coupling-core", state)
        DynamoPartyRepository(actor.id, MagicClock())
    }

    suspend fun source(timestamp: String, name: String, deleted: Boolean = false, id: String = party.id.value.toString()) = put(
        "test-TRIBE",
        json("id" to id, "timestamp" to timestamp, "name" to name, "modifyingUserEmail" to actor.id.value.toString(), "isDeleted" to deleted),
    )

    suspend fun metadata() = get("PARTY#${party.id.value}", "META")
    suspend fun ledger() = get("MIGRATION#$stage", "STATE")
    suspend fun checkpoint() = get("MIGRATION#$stage", "BACKFILL#TRIBE#${party.id.value}")
    suspend fun history() = query("test-coupling-history", "PK", "ENTITY#PARTY#PARTY#${party.id.value}")
    suspend fun removeHistory(revision: Json) {
        DynamoDbProvider.dynamoDBClient.deleteIt(
            json("TableName" to "test-coupling-history", "Key" to json("PK" to revision["PK"], "SK" to revision["SK"])),
        ).await()
    }

    suspend fun importProgress() = ImportProgress(history(), checkpoint())

    suspend fun legacy() = query("test-TRIBE", "id", party.id.value.toString())

    private suspend fun get(pk: String, sk: String) = DynamoDbProvider.dynamoDBClient.get(
        json("TableName" to "test-coupling-core", "Key" to json("PK" to pk, "SK" to sk), "ConsistentRead" to true),
    ).await()["Item"].unsafeCast<Json?>()

    private suspend fun query(table: String, key: String, value: String) = DynamoDbProvider.dynamoDBClient.query(
        json("TableName" to table, "KeyConditionExpression" to "#key = :key", "ExpressionAttributeNames" to json("#key" to key), "ExpressionAttributeValues" to json(":key" to value), "ConsistentRead" to true),
    ).await()["Items"].unsafeCast<Array<Json>>().toList()

    suspend fun changePhase(phase: String) {
        val state = ledger()!!
        state["phase"] = phase
        put("test-coupling-core", state)
    }

    suspend fun put(table: String, item: Json) {
        DynamoDbProvider.dynamoDBClient.put(json("TableName" to table, "Item" to item)).await()
    }
}

private fun interceptTransactions(
    after: suspend (TransactWriteCommand) -> Unit = {},
    before: suspend (TransactWriteCommand) -> Unit,
) = interceptCommands(
    after = { command -> if (command is TransactWriteCommand) after(command) },
    before = { command -> if (command is TransactWriteCommand) before(command) },
)

private fun interceptCommands(
    after: suspend (Any) -> Unit = {},
    before: suspend (Any) -> Unit,
) = object : DynamoDBSyntax {
    override val dynamoDB = DynamoDbProvider.dynamoDB
    override val dynamoDBClient = js("({})").unsafeCast<DynamoDBDocumentClient>().also { client ->
        client.asDynamic().send = { command: Any ->
            MainScope().promise {
                before(command)
                val result = DynamoDbProvider.dynamoDBClient.send<Json>(command).await()
                after(command)
                result
            }
        }
    }
}

private data class ResumeResult(
    val checkpoint: Json?,
    val history: List<Json>,
    val metadata: Json?,
    val result: Record<PartyDetails>?,
)

private data class ImportReplay(
    val first: Record<PartyDetails>?,
    val replay: Record<PartyDetails>?,
    val progress: ImportProgress,
)

private data class ImportProgress(val history: List<Json>, val checkpoint: Json?) {
    fun assertMatches(expected: ImportProgress) {
        JSON.stringify(history.toTypedArray()).assertIsEqualTo(JSON.stringify(expected.history.toTypedArray()))
        JSON.stringify(checkpoint).assertIsEqualTo(JSON.stringify(expected.checkpoint))
    }
}
