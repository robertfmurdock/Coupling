package com.zegreatrob.coupling.repository.dynamo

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
import com.zegreatrob.coupling.repository.party.PartyConfigurationBackfill
import com.zegreatrob.coupling.repository.party.PartyConfigurationBackfillResult
import js.objects.Object.Companion.keys
import kotlinx.coroutines.await
import kotlin.js.Json
import kotlin.js.json
import kotlin.time.Clock

class DynamoPartyConfigurationBackfill internal constructor(
    stage: String,
    private val dynamoDBSyntax: DynamoDBSyntax = DynamoDbProvider,
    private val pageSize: Int = 100,
) : PartyConfigurationBackfill,
    LegacyPartyConfigurationMapping,
    DynamoDBSyntax by dynamoDBSyntax {

    constructor() : this(requireNotNull(configuredStage()) { "STAGE is required for DynamoDB schema migration" })

    private val ledgerPartition = "MIGRATION#$stage"

    init {
        require(stage.isNotBlank()) { "STAGE is required for DynamoDB schema migration" }
    }

    override suspend fun backfill(partyId: PartyId, runId: String): PartyConfigurationBackfillResult {
        require(runId.isNotBlank()) { "Run ID is required" }
        require(pageSize in 1..1000) { "Page size must be between 1 and 1000" }
        val run = Run(partyId.value.toString(), runId)
        val ledger = loadLedger(run)
        val existing = loadCheckpoint(run)
        check(existing == null || ledger["phase"] == "BACKFILLING") { "Existing checkpoint requires its active backfill ledger" }
        var checkpoint = if (existing == null) initialize(run, ledger) else reopenIfAppended(run, ledger, existing)
        while (!checkpoint.complete) checkpoint = importPage(run, ledger, checkpoint)
        return reconcileSourceHistory(run, ledger, checkpoint)
    }

    private suspend fun loadLedger(run: Run): Json {
        val ledger = get(coreTable, ledgerPartition, "STATE") ?: error("Migration ledger is required")
        check(ledger["targetSchemaVersion"] == TARGET_SCHEMA_VERSION) { "Unsupported target schema version in $ledgerPartition" }
        val phase = ledger["phase"]
        check(phase == "DISABLED" || phase == "BACKFILLING") { "Backfill requires disabled or backfilling phase" }
        check(phase == "DISABLED" || ledger["activeRunId"] == run.id) { "Migration run is owned by another worker" }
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
        check(get(coreTable, "PARTY#${run.partyId}", "META") == null) { "Target party metadata already exists" }
        check(queryHistory(run).isEmpty()) { "Target party history already exists" }
        val watermark = latestSourceKey(run)
        val checkpoint = Checkpoint(watermark, null, 0, sha256(""), watermark == null, false)
        val items = arrayOf(startLedger(run, ledger), checkpointPut(run, checkpoint, null))
        dynamoDBClient.transactWrite(TransactWriteCommandInput(transactItems = items)).await()
        if (ledger["phase"] == "DISABLED") {
            ledger["phase"] = "BACKFILLING"
            ledger["activeRunId"] = run.id
            ledger["ledgerVersion"] = ledger.getDynamoNumberValue("ledgerVersion")!!.toInt() + 1
        }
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

    private fun startLedger(run: Run, ledger: Json): TransactWriteItem = if (ledger["phase"] == "DISABLED") {
        val next = json().add(ledger).add(
            json(
                "phase" to "BACKFILLING",
                "activeRunId" to run.id,
                "ledgerVersion" to ledger.getDynamoNumberValue("ledgerVersion")!!.toInt() + 1,
                "updatedAt" to Clock.System.now().toString(),
            ),
        )
        TransactWriteItem(
            put = DynamoPutItemInput(
                tableName = coreTable,
                item = next,
                conditionExpression = "targetSchemaVersion = :schema AND ledgerVersion = :version AND phase = :phase",
                expressionAttributeValues = json(":schema" to TARGET_SCHEMA_VERSION, ":version" to ledger["ledgerVersion"], ":phase" to "DISABLED"),
            ),
        )
    } else {
        ledgerGuard(run, ledger)
    }

    private suspend fun importPage(run: Run, ledger: Json, start: Checkpoint): Checkpoint {
        val page = querySource(run, through = start.watermark, after = start.lastKey)
        check(page.items.isNotEmpty()) { "Legacy snapshot changed before its watermark was imported" }
        var checkpoint = start
        for (source in page.items) checkpoint = importRevision(run, ledger, checkpoint, source)
        return checkpoint
    }

    private suspend fun reconcileSourceHistory(run: Run, ledger: Json, start: Checkpoint): PartyConfigurationBackfillResult {
        val watermark = start.watermark ?: return PartyConfigurationBackfillResult(start.count, start.lastKey, complete = true)
        var checkpoint = start
        var missingRevision = false
        var after: String? = null
        do {
            val page = querySource(run, through = watermark, after = after)
            for (source in page.items) {
                val timestamp = source.getDynamoStringValue("timestamp")!!
                val revisionId = sourceRevisionId(run, source)
                val imported = get(historyTable, run.historyPartition, "REV#$revisionId")
                if (imported == null && checkpoint.lastKey?.let { timestamp < it } == true) {
                    checkpoint = importOlderRevision(run, ledger, checkpoint, source, revisionId)
                } else if (imported == null) {
                    missingRevision = true
                } else if (!matchesSourceRevision(run, source, imported)) {
                    return PartyConfigurationBackfillResult(checkpoint.count, checkpoint.lastKey, complete = false, conflictingSourceKey = timestamp)
                }
            }
            after = page.lastEvaluatedKey?.getDynamoStringValue("timestamp")
        } while (after != null)
        return PartyConfigurationBackfillResult(checkpoint.count, checkpoint.lastKey, complete = !missingRevision)
    }

    private suspend fun importOlderRevision(run: Run, ledger: Json, previous: Checkpoint, source: Json, revisionId: String): Checkpoint {
        val history = historyItem(run, previous, source, revisionId)
        val next = previous.copy(
            count = previous.count + 1,
            checksum = sha256("${previous.checksum}\n${JSON.stringify(history)}"),
        )
        val items = arrayOf(
            ledgerGuard(run, ledger),
            historyPut(history),
            TransactWriteItem(
                conditionCheck = DynamoConditionCheck(
                    tableName = coreTable,
                    key = DynamoKey(partitionKey = "PARTY#${run.partyId}", sortKey = "META"),
                    conditionExpression = metadataCondition(previous),
                    expressionAttributeNames = metadataConditionNames(previous).dynamoOptional(),
                    expressionAttributeValues = metadataConditionValues(run, previous).dynamoOptional(),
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

    private fun metadataCondition(checkpoint: Checkpoint) = if (checkpoint.metadataPresent) {
        "version = :version AND backfillRunId = :run AND #timestamp = :timestamp"
    } else {
        "attribute_not_exists(PK)"
    }

    private fun metadataConditionValues(run: Run, checkpoint: Checkpoint) = if (checkpoint.metadataPresent) {
        json(":version" to checkpoint.metadataVersion, ":run" to run.id, ":timestamp" to checkpoint.lastKey)
    } else {
        null
    }

    private fun metadataConditionNames(checkpoint: Checkpoint) = if (checkpoint.metadataPresent) {
        json("#timestamp" to "timestamp")
    } else {
        null
    }

    private fun metadataWrite(run: Run, previous: Checkpoint, next: Checkpoint, source: Json): TransactWriteItem {
        val condition = metadataCondition(previous)
        val values = metadataConditionValues(run, previous)
        return if (next.metadataPresent) {
            TransactWriteItem(
                put = DynamoPutItemInput(
                    tableName = coreTable,
                    item = canonicalParty(source).add(
                        json(
                            "PK" to "PARTY#${run.partyId}",
                            "SK" to "META",
                            "version" to next.metadataVersion,
                            "modifyingUserId" to source.getDynamoStringValue("modifyingUserEmail"),
                            "timestamp" to source["timestamp"],
                            "backfillRunId" to run.id,
                        ),
                    ),
                    conditionExpression = condition,
                    expressionAttributeNames = metadataConditionNames(previous).dynamoOptional(),
                    expressionAttributeValues = values.dynamoOptional(),
                ),
            )
        } else {
            TransactWriteItem(
                delete = DynamoDeleteItemInput(
                    tableName = coreTable,
                    key = json("PK" to "PARTY#${run.partyId}", "SK" to "META"),
                    conditionExpression = condition,
                    expressionAttributeNames = metadataConditionNames(previous).dynamoOptional(),
                    expressionAttributeValues = values.dynamoOptional(),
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

    private suspend fun queryHistory(run: Run) = dynamoDBClient.queryItems(
        DynamoQueryInput(
            tableName = historyTable,
            keyConditionExpression = "#pk = :pk",
            expressionAttributeNames = json("#pk" to "PK"),
            expressionAttributeValues = json(":pk" to run.historyPartition),
            consistentRead = true,
            scanIndexForward = true,
            limit = 1,
        ),
    ).await().items

    private suspend fun get(table: String, pk: String, sk: String) = dynamoDBClient.getItem(
        GetItemCommandInput(tableName = table, key = DynamoKey(partitionKey = pk, sortKey = sk), consistentRead = true),
    ).await().item

    private val coreTable = targetTableName("coupling-core")
    private val historyTable = targetTableName("coupling-history")
    private val sourceTable = "${legacyDynamoPrefix()}TRIBE"

    private data class Run(val partyId: String, val id: String) {
        val historyPartition get() = "ENTITY#PARTY#PARTY#$partyId"
        val checkpointKey get() = "BACKFILL#TRIBE#$partyId"
    }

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
