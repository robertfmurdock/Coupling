package com.zegreatrob.coupling.repository.dynamo

import com.zegreatrob.coupling.model.Record
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.repository.dynamo.external.awslibdynamodb.DynamoConditionCheck
import com.zegreatrob.coupling.repository.dynamo.external.awslibdynamodb.DynamoDeleteItemInput
import com.zegreatrob.coupling.repository.dynamo.external.awslibdynamodb.DynamoKey
import com.zegreatrob.coupling.repository.dynamo.external.awslibdynamodb.DynamoPutItemInput
import com.zegreatrob.coupling.repository.dynamo.external.awslibdynamodb.DynamoQueryInput
import com.zegreatrob.coupling.repository.dynamo.external.awslibdynamodb.GetItemCommandInput
import com.zegreatrob.coupling.repository.dynamo.external.awslibdynamodb.TransactWriteCommandInput
import com.zegreatrob.coupling.repository.dynamo.external.awslibdynamodb.TransactWriteItem
import com.zegreatrob.coupling.repository.dynamo.external.dynamoOptional
import com.zegreatrob.coupling.repository.dynamo.external.getItem
import com.zegreatrob.coupling.repository.dynamo.external.queryItems
import com.zegreatrob.coupling.repository.dynamo.external.transactWrite
import com.zegreatrob.coupling.repository.party.PartyDetailsGet
import js.objects.Object.Companion.keys
import kotlinx.coroutines.await
import kotlin.js.Json
import kotlin.js.json

internal class DynamoMigrationPartyRepository(
    stage: String,
    private val target: PartyDetailsGet,
    private val dynamoDBSyntax: DynamoDBSyntax = DynamoDbProvider,
    private val pageSize: Int = 100,
) : PartyDetailsGet,
    LegacyPartyConfigurationMapping,
    DynamoLoggingSyntax,
    DynamoDBSyntax by dynamoDBSyntax {

    private val ledgerPartition = "MIGRATION#$stage"

    init {
        require(pageSize in 1..1000) { "Page size must be between 1 and 1000" }
        require(stage.isNotBlank()) { "STAGE is required for DynamoDB schema migration" }
    }

    override suspend fun getDetails(partyId: PartyId): Record<PartyDetails>? {
        val ledger = loadActiveLedger()
        val run = Run(partyId.value.toString(), ledger.getDynamoStringValue("activeRunId")!!)
        val outcome = catchUp(run, ledger)
        val scope = "party ${run.partyId} through ${outcome.watermark ?: "empty source"}"
        logger.info {
            mapOf(
                "event" to "partyConfigurationCatchUp",
                "partyId" to run.partyId,
                "watermark" to outcome.watermark,
                "status" to outcome.status.name,
                "reason" to outcome.conflict,
            )
        }
        check(outcome.status != CatchUpStatus.CONFLICT) { "Catch-up conflict for $scope ${outcome.conflict}" }
        check(outcome.status == CatchUpStatus.COMPLETE) { "Incomplete catch-up for $scope" }
        return target.getDetails(partyId)
    }

    private suspend fun catchUp(run: Run, ledger: Json): CatchUpOutcome {
        val existing = loadCheckpoint(run)
        var checkpoint = if (existing == null) initialize(run, ledger) else reopenIfAppended(run, ledger, existing)
        val watermark = checkpoint.watermark
        val startingCount = checkpoint.count
        logger.info {
            mapOf(
                "event" to "partyConfigurationCatchUpStarted",
                "partyId" to run.partyId,
                "watermark" to watermark,
                "completedCount" to startingCount,
            )
        }
        while (!checkpoint.complete) checkpoint = importPage(run, ledger, checkpoint)
        return reconcileSourceHistory(run, ledger, checkpoint)
    }

    private suspend fun loadActiveLedger(): Json {
        val ledger = get(coreTable, ledgerPartition, "STATE") ?: error("Migration ledger is required")
        check(ledger["targetSchemaVersion"] == TARGET_SCHEMA_VERSION) { "Unsupported target schema version in $ledgerPartition" }
        check(ledger["phase"] == "BACKFILLING" && !ledger.getDynamoStringValue("activeRunId").isNullOrBlank()) {
            "An active backfill run is required in $ledgerPartition"
        }
        check(ledger["ledgerVersion"] is Number) { "Migration ledger version is required" }
        return ledger
    }

    private suspend fun loadCheckpoint(run: Run): Checkpoint? = get(coreTable, ledgerPartition, run.checkpointKey)?.let {
        check(it["runId"] == run.id && it["targetSchemaVersion"] == TARGET_SCHEMA_VERSION) { "Backfill checkpoint belongs to another run or schema" }
        check(it["source"] == sourceTable && it["partyId"] == run.partyId) { "Backfill source identity changed" }
        Checkpoint(
            watermark = it.getDynamoStringValue("sourceWatermark"),
            lastKey = it.getDynamoStringValue("lastKey"),
            count = it.getDynamoNumberValue("completedCount")!!.toInt(),
            checksum = it.getDynamoStringValue("checksum")!!,
            complete = it.getDynamoBoolValue("complete")!!,
            metadataPresent = it.getDynamoBoolValue("metadataPresent")!!,
            metadataVersion = it.getDynamoNumberValue("metadataVersion")?.toInt() ?: it.getDynamoNumberValue("completedCount")!!.toInt(),
        )
    }

    private suspend fun initialize(run: Run, ledger: Json): Checkpoint {
        check(get(coreTable, run.corePartition, "META") == null) { "Target party metadata already exists" }
        check(queryHistory(run, limit = 1).items.isEmpty()) { "Target party history already exists" }
        val watermark = latestSourceKey(run)
        val checkpoint = Checkpoint(watermark, null, 0, sha256(""), watermark == null, false)
        val items = arrayOf(ledgerGuard(run, ledger), checkpointPut(run, checkpoint, null))
        dynamoDBClient.transactWrite(TransactWriteCommandInput(transactItems = items)).await()
        return checkpoint
    }

    private suspend fun reopenIfAppended(run: Run, ledger: Json, checkpoint: Checkpoint): Checkpoint {
        if (!checkpoint.complete) return checkpoint
        val watermark = latestSourceKey(run) ?: return checkpoint
        if (checkpoint.lastKey?.let { watermark <= it } == true) return checkpoint

        val reopened = checkpoint.copy(watermark = watermark, complete = false)
        val items = arrayOf(ledgerGuard(run, ledger), checkpointPut(run, reopened, checkpoint))
        dynamoDBClient.transactWrite(TransactWriteCommandInput(transactItems = items)).await()
        return reopened
    }

    private suspend fun latestSourceKey(run: Run) = querySource(run, descending = true).items.firstOrNull()?.getDynamoStringValue("timestamp")

    private suspend fun importPage(run: Run, ledger: Json, start: Checkpoint): Checkpoint {
        val page = querySource(run, through = start.watermark, after = start.lastKey)
        check(page.items.isNotEmpty()) { "Legacy snapshot changed before its watermark was imported" }
        var checkpoint = start
        for (source in page.items) checkpoint = importRevision(run, ledger, checkpoint, source)
        return checkpoint
    }

    private suspend fun reconcileSourceHistory(run: Run, ledger: Json, start: Checkpoint): CatchUpOutcome {
        val watermark = start.watermark
        var checkpoint = start
        val sourceKeys = mutableSetOf<String>()
        var latest: Json? = null
        var missingRevision = false
        var after: String? = null
        while (watermark != null) {
            val page = querySource(run, through = watermark, after = after)
            for (source in page.items) {
                latest = source
                val timestamp = source.getDynamoStringValue("timestamp")!!
                val revisionId = sourceRevisionId(run, source)
                val historyKey = "REV#$revisionId"
                sourceKeys.add(historyKey)
                val imported = get(historyTable, run.historyPartition, historyKey)
                if (imported == null && checkpoint.lastKey?.let { timestamp < it } == true) {
                    checkpoint = importOlderRevision(run, ledger, checkpoint, source, revisionId)
                } else if (imported == null) {
                    missingRevision = true
                } else if (!matchesSourceRevision(run, source, imported)) {
                    return CatchUpOutcome(watermark, CatchUpStatus.CONFLICT, "at $timestamp")
                }
            }
            after = page.lastEvaluatedKey?.getDynamoStringValue("timestamp") ?: break
        }
        if (hasUnexpectedHistoryKeys(run, sourceKeys)) {
            return CatchUpOutcome(watermark, CatchUpStatus.CONFLICT, "because target-only History exists")
        }
        if (missingRevision || sourceKeys.isNotEmpty() || latest?.getDynamoStringValue("timestamp") != watermark) {
            return CatchUpOutcome(watermark, CatchUpStatus.INCOMPLETE)
        }
        if (!coreMatches(run, checkpoint, latest)) {
            return CatchUpOutcome(watermark, CatchUpStatus.CONFLICT, "because Core differs from the bounded source")
        }
        val currentLedger = loadActiveLedger()
        if (currentLedger["ledgerVersion"] != ledger["ledgerVersion"] || currentLedger["activeRunId"] != run.id || loadCheckpoint(run) != checkpoint) {
            return CatchUpOutcome(watermark, CatchUpStatus.INCOMPLETE)
        }
        return CatchUpOutcome(watermark, CatchUpStatus.COMPLETE)
    }

    private suspend fun hasUnexpectedHistoryKeys(run: Run, unmatchedSourceKeys: MutableSet<String>): Boolean {
        var after: Json? = null
        do {
            val page = queryHistory(run, after = after)
            if (page.items.any { !unmatchedSourceKeys.remove(it.getDynamoStringValue("SK")) }) return true
            after = page.lastEvaluatedKey
        } while (after != null)
        return false
    }

    private suspend fun coreMatches(run: Run, checkpoint: Checkpoint, latest: Json?): Boolean {
        val actual = get(coreTable, run.corePartition, "META")
        if (latest == null || latest.getDynamoBoolValue("isDeleted") == true) return actual == null
        val expected = metadataItem(run, checkpoint.metadataVersion, latest)
        return actual?.containsFields(expected) == true
    }

    private suspend fun importOlderRevision(run: Run, ledger: Json, previous: Checkpoint, source: Json, revisionId: String): Checkpoint {
        val history = historyItem(run, previous, source, revisionId)
        val next = previous.copy(
            count = previous.count + 1,
            checksum = sha256("${previous.checksum}\n${JSON.stringify(history)}"),
        )
        val guard = metadataGuard(run, previous)
        val items = arrayOf(
            ledgerGuard(run, ledger),
            historyPut(history),
            TransactWriteItem(
                conditionCheck = DynamoConditionCheck(
                    tableName = coreTable,
                    key = DynamoKey(partitionKey = run.corePartition, sortKey = "META"),
                    conditionExpression = guard.expression,
                    expressionAttributeNames = guard.names.dynamoOptional(),
                    expressionAttributeValues = guard.values.dynamoOptional(),
                ),
            ),
            checkpointPut(run, next, previous),
        )
        dynamoDBClient.transactWrite(TransactWriteCommandInput(transactItems = items)).await()
        return next
    }

    private fun matchesSourceRevision(run: Run, source: Json, imported: Json): Boolean {
        val party = imported["party"].unsafeCast<Json?>() ?: return false
        return imported.containsFields(sourceHistoryFields(run, source)) && party.containsFields(canonicalParty(source))
    }

    @OptIn(ExperimentalWasmJsInterop::class)
    private fun Json.containsFields(expected: Json) = keys(expected).all { key -> this[key] == expected[key] }

    private suspend fun importRevision(run: Run, ledger: Json, previous: Checkpoint, source: Json): Checkpoint {
        val revisionId = sourceRevisionId(run, source)
        val history = historyItem(run, previous, source, revisionId)
        val next = Checkpoint(
            previous.watermark,
            source.getDynamoStringValue("timestamp"),
            previous.count + 1,
            sha256("${previous.checksum}\n${JSON.stringify(history)}"),
            source["timestamp"] == previous.watermark,
            source.getDynamoBoolValue("isDeleted") != true,
            previous.count + 1,
        )
        val items = arrayOf(
            ledgerGuard(run, ledger),
            historyPut(history),
            metadataWrite(run, previous, next, source),
            checkpointPut(run, next, previous),
        )
        dynamoDBClient.transactWrite(TransactWriteCommandInput(transactItems = items)).await()
        return next
    }

    private fun historyPut(history: Json) = TransactWriteItem(
        put = DynamoPutItemInput(tableName = historyTable, item = history, conditionExpression = "attribute_not_exists(PK)"),
    )

    private fun sourceRevisionId(run: Run, source: Json): String {
        val timestamp = source.getDynamoDateTimeValue("timestamp") ?: error("Source timestamp is required")
        check(timestamp.isoWithMillis() == source["timestamp"]) { "Source timestamp must use canonical millisecond precision" }
        return backfillRevisionId(timestamp, JSON.stringify(arrayOf(sourceTable, run.partyId, source["timestamp"])))
    }

    private fun historyItem(run: Run, previous: Checkpoint, source: Json, revisionId: String) = json(
        "PK" to run.historyPartition,
        "SK" to "REV#$revisionId",
        "version" to previous.count + 1,
        "party" to canonicalParty(source),
    ).add(sourceHistoryFields(run, source))

    private fun sourceHistoryFields(run: Run, source: Json) = json(
        "actorId" to source.getDynamoStringValue("modifyingUserEmail"),
        "action" to if (source.getDynamoBoolValue("isDeleted") == true) "DELETE_PARTY" else "SAVE_PARTY",
        "timestamp" to source["timestamp"],
        "isDeleted" to (source.getDynamoBoolValue("isDeleted") == true),
        "source" to sourceTable,
        "sourceId" to run.partyId,
        "sourceTimestamp" to source["timestamp"],
    )

    private fun canonicalParty(source: Json): Json = source.toParty().let { party ->
        party.asDynamoJson().add(json("imageURL" to party.imageURL))
    }

    @OptIn(ExperimentalWasmJsInterop::class)
    private suspend fun metadataGuard(run: Run, checkpoint: Checkpoint): MetadataGuard {
        if (!checkpoint.metadataPresent) return MetadataGuard("attribute_not_exists(PK)")
        val timestamp = checkNotNull(checkpoint.lastKey)
        val source = querySource(run, descending = true, through = timestamp).items.firstOrNull()
        check(source?.getDynamoStringValue("timestamp") == timestamp) {
            "Incomplete catch-up for party ${run.partyId} at $timestamp"
        }
        val historyKey = "REV#${sourceRevisionId(run, source)}"
        val history = get(historyTable, run.historyPartition, historyKey)
        check(history != null && history["version"] == checkpoint.metadataVersion && history["isDeleted"] == false) {
            "Incomplete catch-up for party ${run.partyId} at ${checkpoint.lastKey}"
        }
        check(matchesSourceRevision(run, source, history)) { "Catch-up conflict for party ${run.partyId} at $timestamp" }
        val expected = canonicalParty(source).add(metadataFields(run, checkpoint.metadataVersion, source))
        val names = json()
        val values = json()
        val expression = keys(expected).withIndex().joinToString(" AND ") { (index, field) ->
            val name = "#field$index"
            val value = ":value$index"
            names[name] = field
            values[value] = expected[field]
            "$name = $value"
        }
        return MetadataGuard(expression, names, values)
    }

    private fun metadataFields(run: Run, version: Int, source: Json) = json(
        "version" to version,
        "modifyingUserId" to source.getDynamoStringValue("modifyingUserEmail"),
        "timestamp" to source["timestamp"],
        "backfillRunId" to run.id,
    )

    private fun metadataItem(run: Run, version: Int, source: Json) = canonicalParty(source)
        .add(metadataFields(run, version, source))
        .add(json("PK" to run.corePartition, "SK" to "META"))

    private suspend fun metadataWrite(run: Run, previous: Checkpoint, next: Checkpoint, source: Json): TransactWriteItem {
        val guard = metadataGuard(run, previous)
        return if (next.metadataPresent) {
            TransactWriteItem(
                put = DynamoPutItemInput(
                    tableName = coreTable,
                    item = metadataItem(run, next.metadataVersion, source),
                    conditionExpression = guard.expression,
                    expressionAttributeNames = guard.names.dynamoOptional(),
                    expressionAttributeValues = guard.values.dynamoOptional(),
                ),
            )
        } else {
            TransactWriteItem(
                delete = DynamoDeleteItemInput(
                    tableName = coreTable,
                    key = json("PK" to run.corePartition, "SK" to "META"),
                    conditionExpression = guard.expression,
                    expressionAttributeNames = guard.names.dynamoOptional(),
                    expressionAttributeValues = guard.values.dynamoOptional(),
                ),
            )
        }
    }

    private fun checkpointPut(run: Run, next: Checkpoint, previous: Checkpoint?) = TransactWriteItem(
        put = DynamoPutItemInput(
            tableName = coreTable,
            item = json(
                "PK" to ledgerPartition, "SK" to run.checkpointKey,
                "targetSchemaVersion" to TARGET_SCHEMA_VERSION, "runId" to run.id, "source" to sourceTable, "partyId" to run.partyId,
                "sourceWatermark" to next.watermark, "lastKey" to next.lastKey, "completedCount" to next.count,
                "checksum" to next.checksum, "complete" to next.complete, "metadataPresent" to next.metadataPresent,
                "metadataVersion" to next.metadataVersion,
            ),
            conditionExpression = if (previous == null) {
                "attribute_not_exists(PK)"
            } else {
                "runId = :run AND completedCount = :count AND checksum = :checksum AND complete = :complete"
            },
            expressionAttributeValues = previous?.let {
                json(":run" to run.id, ":count" to it.count, ":checksum" to it.checksum, ":complete" to it.complete)
            }.dynamoOptional(),
        ),
    )

    private fun ledgerGuard(run: Run, ledger: Json) = TransactWriteItem(
        conditionCheck = DynamoConditionCheck(
            tableName = coreTable,
            key = DynamoKey(partitionKey = ledgerPartition, sortKey = "STATE"),
            conditionExpression = "targetSchemaVersion = :schema AND ledgerVersion = :version AND phase = :phase AND activeRunId = :run",
            expressionAttributeValues = json(
                ":schema" to TARGET_SCHEMA_VERSION,
                ":version" to ledger["ledgerVersion"],
                ":phase" to "BACKFILLING",
                ":run" to run.id,
            ),
        ),
    )

    private suspend fun querySource(
        run: Run,
        descending: Boolean = false,
        through: String? = null,
        after: String? = null,
    ) = dynamoDBClient.queryItems(
        DynamoQueryInput(
            tableName = sourceTable,
            keyConditionExpression = if (through == null) "#id = :id" else "#id = :id AND #timestamp <= :watermark",
            expressionAttributeNames = if (through == null) json("#id" to "id") else json("#id" to "id", "#timestamp" to "timestamp"),
            expressionAttributeValues = if (through == null) json(":id" to run.partyId) else json(":id" to run.partyId, ":watermark" to through),
            consistentRead = true,
            scanIndexForward = !descending,
            limit = if (descending) 1 else pageSize,
            exclusiveStartKey = after?.let { json("id" to run.partyId, "timestamp" to it) }.dynamoOptional(),
        ),
    ).await()

    private suspend fun queryHistory(run: Run, limit: Int = pageSize, after: Json? = null) = dynamoDBClient.queryItems(
        DynamoQueryInput(
            tableName = historyTable,
            keyConditionExpression = "#pk = :pk",
            expressionAttributeNames = json("#pk" to "PK"),
            expressionAttributeValues = json(":pk" to run.historyPartition),
            consistentRead = true,
            scanIndexForward = true,
            limit = limit,
            exclusiveStartKey = after.dynamoOptional(),
        ),
    ).await()

    private suspend fun get(table: String, pk: String, sk: String) = dynamoDBClient.getItem(
        GetItemCommandInput(tableName = table, key = DynamoKey(partitionKey = pk, sortKey = sk), consistentRead = true),
    ).await().item

    private val coreTable = targetTableName("coupling-core")
    private val historyTable = targetTableName("coupling-history")
    private val sourceTable = "${legacyDynamoPrefix()}TRIBE"

    private data class Run(val partyId: String, val id: String) {
        val corePartition get() = "PARTY#$partyId"
        val historyPartition get() = "ENTITY#PARTY#PARTY#$partyId"
        val checkpointKey get() = "BACKFILL#TRIBE#$partyId"
    }

    private data class CatchUpOutcome(
        val watermark: String?,
        val status: CatchUpStatus,
        val conflict: String? = null,
    )

    private enum class CatchUpStatus { COMPLETE, INCOMPLETE, CONFLICT }

    private data class MetadataGuard(val expression: String, val names: Json? = null, val values: Json? = null)

    private data class Checkpoint(
        val watermark: String?,
        val lastKey: String?,
        val count: Int,
        val checksum: String,
        val complete: Boolean,
        val metadataPresent: Boolean,
        val metadataVersion: Int = count,
    )
}
