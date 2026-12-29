@file:OptIn(ExperimentalEncodingApi::class)

package com.zegreatrob.coupling.sdk

import com.zegreatrob.coupling.action.CommandResult
import com.zegreatrob.coupling.action.VoidResult
import com.zegreatrob.coupling.action.pairassignmentdocument.SavePairAssignmentsCommand
import com.zegreatrob.coupling.action.pairassignmentdocument.fire
import com.zegreatrob.coupling.action.party.SaveContributionCommand
import com.zegreatrob.coupling.action.party.SavePartyCommand
import com.zegreatrob.coupling.action.party.fire
import com.zegreatrob.coupling.action.player.SavePlayerCommand
import com.zegreatrob.coupling.action.player.fire
import com.zegreatrob.coupling.action.secret.CreateSecretCommand
import com.zegreatrob.coupling.action.secret.DeleteSecretCommand
import com.zegreatrob.coupling.action.secret.fire
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.party.Secret
import com.zegreatrob.coupling.sdk.gql.GqlQuery
import com.zegreatrob.coupling.sdk.mapper.toDomain
import com.zegreatrob.coupling.sdk.schema.BuildContributorsQuery
import com.zegreatrob.coupling.sdk.schema.CreateSecretsForTwoPartiesMutation
import com.zegreatrob.coupling.sdk.schema.CurrentPairAssignmentsQuery
import com.zegreatrob.coupling.sdk.schema.PartyDetailsAndListQuery
import com.zegreatrob.coupling.sdk.schema.PartyDetailsQuery
import com.zegreatrob.coupling.sdk.schema.PartyPlayersDetailsQuery
import com.zegreatrob.coupling.sdk.schema.PartySecretListQuery
import com.zegreatrob.coupling.sdk.schema.type.CreateSecretInput
import com.zegreatrob.coupling.stubmodel.stubContributionInput
import com.zegreatrob.coupling.stubmodel.stubPairAssignmentDoc
import com.zegreatrob.coupling.stubmodel.stubPartyDetails
import com.zegreatrob.coupling.stubmodel.stubPartyId
import com.zegreatrob.coupling.stubmodel.stubPlayer
import com.zegreatrob.coupling.stubmodel.uuidString
import com.zegreatrob.minassert.assertIsEqualTo
import com.zegreatrob.minassert.assertIsNotEqualTo
import com.zegreatrob.testmints.action.DispatcherPipeCannon
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.uuid.Uuid

class SdkSecretTest {

    private class SecretFixture(val readOnly: Boolean = true) {
        val party = stubPartyDetails()
        val other = stubPartyDetails()
        val temporaryDeadline = Instant.fromEpochSeconds(Clock.System.now().epochSeconds + 600, 456000000)
        val player = stubPlayer()
        val pairs = stubPairAssignmentDoc()
        lateinit var tokenSdk: DispatcherPipeCannon<CouplingSdkDispatcher>
        lateinit var secret: Secret

        suspend fun issue(expiresAt: Instant? = null) {
            sdk().fire(SavePartyCommand(party))
            val issued = sdk().fire(CreateSecretCommand(party.id, "reporting", readOnly, expiresAt))!!
            secret = issued.first
            tokenSdk = couplingSdk({ issued.second }, buildClient(traceId = Uuid.random()))
        }

        suspend fun players() = sdk().fire(GqlQuery(PartyPlayersDetailsQuery(party.id)))
            ?.party?.playerList?.map { it.playerDetails.toDomain().id }

        suspend fun secrets() = sdk().fire(GqlQuery(PartySecretListQuery(party.id)))
            ?.party?.secretList?.map { it.partySecret.toDomain() }
    }

    @Test
    fun usePreservesTheIssuedDeadlineToWholeSeconds() = asyncSetup(SecretFixture()) {
        issue(temporaryDeadline)
    } exercise {
        tokenSdk.fire(GqlQuery(PartyDetailsQuery(party.id)))?.party?.partyDetails?.toDomain() to secrets()
    } verify { (details, stored) ->
        details.assertIsEqualTo(party)
        secret.expiresAt.assertIsEqualTo(Instant.fromEpochSeconds(temporaryDeadline.epochSeconds))
        val used = stored!!.single()
        used.lastUsedTimestamp.assertIsNotEqualTo(null)
        used.assertIsEqualTo(secret.copy(lastUsedTimestamp = used.lastUsedTimestamp))
    }

    @Test
    fun pastDeadlineCreatesNothing() = asyncSetup(SecretFixture()) {
        sdk().fire(SavePartyCommand(party))
    } exercise {
        sdk().fire(CreateSecretCommand(party.id, "elapsed", expiresAt = Clock.System.now() - 60.seconds)) to secrets()
    } verify { (issued, stored) ->
        issued.assertIsEqualTo(null)
        stored.assertIsEqualTo(emptyList())
    }

    @Test
    fun readOnlyCanReadCurrentPairsAndRetainsAccessLevelAfterUse() = asyncSetup(SecretFixture()) {
        issue()
        sdk().fire(SavePairAssignmentsCommand(party.id, pairs))
    } exercise {
        tokenSdk.fire(GqlQuery(CurrentPairAssignmentsQuery(party.id)))?.party?.currentPairingSet to secrets()
    } verify { (current, stored) ->
        current?.pairingSetDetails?.toDomain()?.id.assertIsEqualTo(pairs.id)
        secret.readOnly.assertIsEqualTo(true)
        stored?.single()?.readOnly.assertIsEqualTo(true)
        stored?.single()?.lastUsedTimestamp.assertIsNotEqualTo(null)
    }

    @Test
    fun readOnlySeesOnlyItsOwnPartyContributorsForTheLastCommit() = asyncSetup(SecretFixture()) {
        issue()
        sdk().fire(SavePlayerCommand(party.id, player))
        val unrelated = stubPlayer()
        sdk().fire(SavePlayerCommand(party.id, unrelated))
        val matched = stubContributionInput().copy(
            firstCommit = "a".repeat(40),
            integrationDateTime = Clock.System.now() - 60.seconds,
            hash = "b".repeat(40),
            commitCount = 2,
            participantEmails = setOf(player.email),
        )
        val newer = stubContributionInput().copy(
            integrationDateTime = Clock.System.now(),
            participantEmails = setOf(unrelated.email),
        )
        sdk().fire(SaveContributionCommand(party.id, listOf(matched, newer)))
        sdk().fire(SavePartyCommand(other))
        sdk().fire(SaveContributionCommand(other.id, listOf(matched.copy(participantEmails = setOf(unrelated.email)))))
    } exercise {
        tokenSdk.fire(GqlQuery(BuildContributorsQuery(party.id, other.id, head = "b".repeat(40), first = "a".repeat(40))))
    } verify { result ->
        result?.party?.head?.contributors?.map { it.playerId }.assertIsEqualTo(listOf(player.id))
        result?.party?.first?.contributors?.map { it.playerId }.assertIsEqualTo(emptyList())
        result?.party?.blank.assertIsEqualTo(null)
        result?.other.assertIsEqualTo(null)
    }

    @Test
    fun readOnlyCannotGainAnotherPartyThroughMatchingPlayerEmail() = asyncSetup(SecretFixture()) {
        issue()
        sdk().fire(SavePartyCommand(other))
        sdk().fire(SavePlayerCommand(other.id, player.copy(email = secret.id.value.toString())))
    } exercise {
        tokenSdk.fire(GqlQuery(PartyDetailsAndListQuery(other.id)))
    } verify { result ->
        result?.partyList?.map { it.partyDetails.toDomain() }.assertIsEqualTo(listOf(party))
        result?.party.assertIsEqualTo(null)
    }

    @Test
    fun readOnlyCannotSavePlayer() = asyncSetup(SecretFixture()) {
        issue()
    } exercise {
        tokenSdk.fire(SavePlayerCommand(party.id, player)) to players()
    } verify { (result, ids) ->
        ids.assertIsEqualTo(emptyList())
        result.assertIsEqualTo(CommandResult.Unauthorized)
    }

    @Test
    fun fullAccessCanSavePlayer() = asyncSetup(SecretFixture(readOnly = false)) {
        issue()
    } exercise {
        tokenSdk.fire(SavePlayerCommand(party.id, player)) to players()
    } verify { (result, ids) ->
        ids.assertIsEqualTo(listOf(player.id))
        result.assertIsEqualTo(VoidResult.Accepted)
    }

    @Test
    fun readOnlyCannotDeleteSecret() = asyncSetup(SecretFixture()) {
        issue()
    } exercise {
        tokenSdk.fire(DeleteSecretCommand(party.id, secret.id)) to secrets()
    } verify { (result, stored) ->
        stored?.map { it.id }.assertIsEqualTo(listOf(secret.id))
        result.assertIsEqualTo(CommandResult.Unauthorized)
    }

    @Test
    fun readOnlySecretCannotDelegateThroughMultipleMutationFields() = asyncSetup(SecretFixture()) {
        issue()
    } exercise {
        val response = tokenSdk.executeMutation(
            CreateSecretsForTwoPartiesMutation(
                CreateSecretInput(party.id, "first"),
                CreateSecretInput(party.id, "second"),
            ),
        )
        response to secrets()
    } verify { (response, secrets) ->
        secrets?.map { it.id }.assertIsEqualTo(listOf(secret.id))
        (response.data == null).assertIsEqualTo(true)
        response.errors.isNullOrEmpty().assertIsEqualTo(false)
    }

    @Test
    fun canGenerateSecretThatCanBeUsedInSdk() = asyncSetup(object {
        val party = stubPartyDetails()
        val secretDescription = uuidString()
    }) {
        sdk().fire(SavePartyCommand(party))
    } exercise {
        sdk().fire(CreateSecretCommand(party.id, secretDescription))
    } verify { result ->
        val (secret, token) = result!!
        secret.expiresAt.assertIsEqualTo(null)
        token.assertIsValidToken(party.id)
        sdk().fire(GqlQuery(PartySecretListQuery(party.id)))
            ?.party
            ?.secretList
            ?.map { it.partySecret.toDomain() }
            .assertIsEqualTo(listOf(secret))

        val tokenSdk = couplingSdk({ token }, buildClient(traceId = Uuid.random()))
        tokenSdk.fire(GqlQuery(PartyDetailsQuery(party.id)))
            ?.party
            ?.partyDetails
            ?.toDomain()
            .assertIsEqualTo(party)
    }

    @Test
    fun whenSecretIsUsedTheLastUsedTimestampIsUpdated() = asyncSetup(object {
        val party = stubPartyDetails()
        val secretDescription = uuidString()
        lateinit var tokenSdk: DispatcherPipeCannon<CouplingSdkDispatcher>
        lateinit var secret: Secret
    }) {
        sdk().fire(SavePartyCommand(party))
        val (createdSecret, token) = sdk().fire(CreateSecretCommand(party.id, secretDescription))!!
        secret = createdSecret
        tokenSdk = couplingSdk({ token }, buildClient(traceId = Uuid.random()))
    } exercise {
        tokenSdk.fire(GqlQuery(PartyDetailsQuery(party.id)))
        sdk().fire(GqlQuery(PartySecretListQuery(party.id)))
            ?.party
            ?.secretList
            ?.map { it.partySecret.toDomain() }
    } verify { result ->
        val lastUsedTimestamp = result?.first()?.lastUsedTimestamp
        lastUsedTimestamp.assertIsNotEqualTo(secret.lastUsedTimestamp)
        val lastUsedAge = lastUsedTimestamp?.let { Clock.System.now() - it }
        lastUsedAge
            ?.let { it < 1.seconds }
            .assertIsEqualTo(
                true,
                "lastUsedTimestamp should be less than one second old, but was $lastUsedAge earlier, at $lastUsedTimestamp",
            )
    }

    @Test
    fun deletingSecretWillPreventTokenFromBeingUsed() = asyncSetup(object {
        val party = stubPartyDetails()
        val secretDescription = uuidString()
        lateinit var secret: Secret
        lateinit var token: String
    }) {
        sdk().fire(SavePartyCommand(party))
        val result = sdk().fire(CreateSecretCommand(party.id, secretDescription, readOnly = true, expiresAt = Clock.System.now() + 600.seconds))!!
        secret = result.first
        token = result.second
    } exercise {
        sdk().fire(DeleteSecretCommand(party.id, secret.id))
    } verify {
        sdk().fire(GqlQuery(PartySecretListQuery(party.id)))
            ?.party
            ?.secretList
            ?.map { it.partySecret.toDomain() }
            .assertIsEqualTo(emptyList())
        val tokenSdk = couplingSdk({ token }, buildClient(traceId = Uuid.random()))
        runCatching { tokenSdk.fire(GqlQuery(PartyDetailsQuery(party.id))) }
            .exceptionOrNull()
            .assertIsNotEqualTo(null, "Expect this to fail")
    }

    @Test
    fun secretTokenCanOnlySeeRelevantParty() = asyncSetup(object {
        val party1 = stubPartyDetails()
        val party2 = stubPartyDetails()
        val party3 = stubPartyDetails()
        val secretDescription = uuidString()
    }) {
        listOf(party1, party2, party3)
            .map { SavePartyCommand(it) }
            .forEach { sdk().fire(it) }
    } exercise {
        sdk().fire(CreateSecretCommand(party1.id, secretDescription))
    } verify { result ->
        val (_, token) = result!!
        val tokenSdk = couplingSdk({ token }, buildClient(traceId = Uuid.random()))
        val queryResult = tokenSdk.fire(
            GqlQuery(PartyDetailsAndListQuery(party2.id)),
        )
        queryResult
            ?.partyList
            ?.map { it.partyDetails.toDomain() }
            .assertIsEqualTo(listOf(party1))
        queryResult?.party
            .assertIsEqualTo(null)
    }

    @Test
    fun canNotGenerateSecretForArbitraryParty() = asyncSetup(object {
        val partyId = stubPartyId()
        val secretDescription = uuidString()
    }) exercise {
        sdk().fire(CreateSecretCommand(partyId, secretDescription))
    } verify { result ->
        result.assertIsEqualTo(null)
    }

    @Test
    fun earlierAuthorizedMutationDoesNotAuthorizeAnotherOwnersParty() = asyncSetup(object {
        val callerParty = stubPartyDetails()
        val otherParty = stubPartyDetails()
        suspend fun otherSdk() = altAuthorizedSdkDeferred.await()
    }) {
        sdk().fire(SavePartyCommand(callerParty))
        otherSdk().fire(SavePartyCommand(otherParty))
        sdk().fire(GqlQuery(PartyDetailsQuery(otherParty.id)))
            ?.party
            .assertIsEqualTo(null, "Caller must not already have access to the other party")
    } exercise {
        val response = sdk().executeMutation(
            CreateSecretsForTwoPartiesMutation(
                CreateSecretInput(callerParty.id, "first party secret"),
                CreateSecretInput(otherParty.id, "second party secret"),
            ),
        )
        Triple(
            response,
            sdk().fire(GqlQuery(PartySecretListQuery(callerParty.id)))?.party?.secretList,
            otherSdk().fire(GqlQuery(PartySecretListQuery(otherParty.id)))?.party?.secretList,
        )
    } verify { (response, callerSecrets, otherSecrets) ->
        response.errors.assertIsEqualTo(null)
        callerSecrets?.map { it.partySecret.id }
            .assertIsEqualTo(listOf(response.data?.first?.secretId))
        callerSecrets?.size.assertIsEqualTo(1)
        otherSecrets.assertIsEqualTo(emptyList())
        (response.data?.second == null).assertIsEqualTo(true, "Unauthorized secret must not be returned")
    }

    @Test
    fun authorizedMutationsInOneRequestStoreSecretsUnderTheirOwnParties() = asyncSetup(object {
        val firstParty = stubPartyDetails()
        val secondParty = stubPartyDetails()
    }) {
        sdk().fire(SavePartyCommand(firstParty))
        sdk().fire(SavePartyCommand(secondParty))
    } exercise {
        val response = sdk().executeMutation(
            CreateSecretsForTwoPartiesMutation(
                CreateSecretInput(firstParty.id, "first party secret"),
                CreateSecretInput(secondParty.id, "second party secret"),
            ),
        )
        Triple(
            response,
            sdk().fire(GqlQuery(PartySecretListQuery(firstParty.id)))?.party?.secretList,
            sdk().fire(GqlQuery(PartySecretListQuery(secondParty.id)))?.party?.secretList,
        )
    } verify { (response, firstSecrets, secondSecrets) ->
        response.errors.assertIsEqualTo(null)
        firstSecrets?.map { it.partySecret.id }.assertIsEqualTo(listOf(response.data?.first?.secretId))
        secondSecrets?.map { it.partySecret.id }.assertIsEqualTo(listOf(response.data?.second?.secretId))
        firstSecrets?.map { it.partySecret.partyId }.assertIsEqualTo(listOf(firstParty.id))
        secondSecrets?.map { it.partySecret.partyId }.assertIsEqualTo(listOf(secondParty.id))
    }

    private fun String.assertIsValidToken(partyId: PartyId) {
        val (header, body, signature) = this.split(".")
        with(header.parseAsObject()) {
            this["alg"]?.jsonPrimitive?.content
                .assertIsEqualTo("HS256")
        }
        body.parseAsObject()["sub"]
            ?.jsonPrimitive
            ?.content
            .assertIsEqualTo(partyId.value.toString())
        signature.assertIsNotEqualTo(null)
    }

    private fun String.parseAsObject() = Base64.withPadding(option = Base64.PaddingOption.PRESENT_OPTIONAL)
        .decode(this)
        .decodeToString()
        .let(Json.Default::parseToJsonElement)
        .jsonObject
}
