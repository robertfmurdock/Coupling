package com.zegreatrob.coupling.server

import com.zegreatrob.coupling.model.ClockProvider
import com.zegreatrob.coupling.model.user.UserId
import com.zegreatrob.coupling.model.user.UserIdProvider
import com.zegreatrob.coupling.repository.LiveInfoRepository
import com.zegreatrob.coupling.repository.contribution.ContributionRepository
import com.zegreatrob.coupling.repository.discord.DiscordAccessRepository
import com.zegreatrob.coupling.repository.discord.DiscordOAuthRepository
import com.zegreatrob.coupling.repository.dynamo.DynamoContributionRepository
import com.zegreatrob.coupling.repository.dynamo.DynamoDiscordOAuthRepository
import com.zegreatrob.coupling.repository.dynamo.DynamoDiscordRepository
import com.zegreatrob.coupling.repository.dynamo.DynamoLiveInfoRepository
import com.zegreatrob.coupling.repository.dynamo.DynamoPairAssignmentDocumentRepository
import com.zegreatrob.coupling.repository.dynamo.DynamoPartyRepository
import com.zegreatrob.coupling.repository.dynamo.DynamoPinRepository
import com.zegreatrob.coupling.repository.dynamo.DynamoPlayerRepository
import com.zegreatrob.coupling.repository.dynamo.DynamoUserRepository
import com.zegreatrob.coupling.repository.dynamo.secret.DynamoSecretRepository
import com.zegreatrob.coupling.repository.dynamo.slack.DynamoSlackRepository
import com.zegreatrob.coupling.repository.pairassignmentdocument.PairAssignmentDocumentRepository
import com.zegreatrob.coupling.repository.party.PartyRepository
import com.zegreatrob.coupling.repository.pin.PinRepository
import com.zegreatrob.coupling.repository.player.PlayerEmailRepository
import com.zegreatrob.coupling.repository.secret.SecretRepository
import com.zegreatrob.coupling.repository.slack.SlackAccessRepository
import com.zegreatrob.coupling.repository.user.UserRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.time.Clock

class DynamoRepositoryCatalog private constructor(
    override val userId: UserId,
    override val clock: Clock,
    override val partyRepository: PartyRepository,
    override val playerRepository: PlayerEmailRepository,
    override val pairAssignmentDocumentRepository: PairAssignmentDocumentRepository,
    override val pinRepository: PinRepository,
    override val userRepository: UserRepository,
    override val liveInfoRepository: LiveInfoRepository,
    override val secretRepository: SecretRepository,
    override val slackAccessRepository: SlackAccessRepository,
    override val discordAccessRepository: DiscordAccessRepository,
    override val discordOAuthRepository: DiscordOAuthRepository,
    override val contributionRepository: ContributionRepository,
) : RepositoryCatalog,
    UserIdProvider,
    ClockProvider {
    companion object {
        suspend operator fun invoke(userId: UserId, clock: Clock) = coroutineScope {
            val party = async { DynamoPartyRepository(userId, clock) }
            // DynamoDB requires tables with secondary indexes to be created sequentially.
            val playerAndUser = async { DynamoPlayerRepository(userId, clock) to DynamoUserRepository(userId, clock) }
            val assignments = async { DynamoPairAssignmentDocumentRepository(userId, clock) }
            val pin = async { DynamoPinRepository(userId, clock) }
            val liveInfo = async { DynamoLiveInfoRepository(userId, clock) }
            val secret = async { DynamoSecretRepository(userId, clock) }
            val slack = async { DynamoSlackRepository(userId, clock) }
            val discord = async { DynamoDiscordRepository(userId, clock) }
            val contribution = async { DynamoContributionRepository(userId, clock) }
            val (player, user) = playerAndUser.await()
            DynamoRepositoryCatalog(
                userId,
                clock,
                party.await(),
                player,
                assignments.await(),
                pin.await(),
                user,
                liveInfo.await(),
                secret.await(),
                slack.await(),
                discord.await(),
                DynamoDiscordOAuthRepository(clock),
                contribution.await(),
            )
        }
    }
}
