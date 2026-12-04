package com.zegreatrob.coupling.e2e.visual

import com.zegreatrob.coupling.action.party.DeletePartyCommand
import com.zegreatrob.coupling.action.party.SaveContributionCommand
import com.zegreatrob.coupling.action.party.SavePartyCommand
import com.zegreatrob.coupling.action.party.fire
import com.zegreatrob.coupling.action.player.SavePlayerCommand
import com.zegreatrob.coupling.action.player.fire
import com.zegreatrob.coupling.e2e.test.ContributionOverviewPage
import com.zegreatrob.coupling.e2e.test.TestLogin
import com.zegreatrob.coupling.e2e.test.sdk
import com.zegreatrob.coupling.model.ContributionId
import com.zegreatrob.coupling.model.ContributionInput
import com.zegreatrob.coupling.model.party.PartyDetails
import com.zegreatrob.coupling.model.party.PartyId
import com.zegreatrob.coupling.model.player.PlayerId
import com.zegreatrob.coupling.model.player.defaultPlayer
import com.zegreatrob.testmints.async.asyncSetup
import com.zegreatrob.wrapper.wdio.WebdriverBrowser
import com.zegreatrob.wrapper.wdio.testing.library.TestingLibraryBrowser
import io.github.oshai.kotlinlogging.KotlinLoggingConfiguration
import io.github.oshai.kotlinlogging.Level
import kotlinx.coroutines.await
import kotools.types.text.toNotBlankString
import org.kotools.types.ExperimentalKotoolsTypesApi
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class CaptureFixture {
    @Test
    fun captureNamedFixture() = asyncSetup(object {
        val request = captureRequest()
        val manifest = captureEnv("COUPLING_CAPTURE_MANIFEST")
        var partyToRemove: PartyId? = null
    }) {
        KotlinLoggingConfiguration.direct.logLevel = Level.WARN
    } exercise {
        try {
            captureEvidence(WdioEvidenceBrowser(), request, readManifest(manifest)) {
                when (request.fixture) {
                    DEVELOPER_SETTINGS_FIXTURE -> prepareDeveloperSettings()

                    CAPTURE_FIXTURE -> {
                        partyToRemove = fixtureParty.id
                        prepareContributionOverview()
                    }

                    PARTICIPATION_FIXTURE, PARTICIPATION_TABLE_FIXTURE, PARTICIPATION_BASELINE_FIXTURE -> {
                        partyToRemove = participationParty.id
                        prepareParticipation(request.fixture)
                    }

                    ABOUT_PAGE_FIXTURE -> prepareAboutPage()

                    in demoCallouts -> prepareDemoCallout(demoCallouts.getValue(request.fixture))
                }
            }
        } finally {
            // Only this reserved fixture is deleted; the normal E2E bootstrap deletes all parties.
            partyToRemove?.let { sdk().fire(DeletePartyCommand(it)) }
        }
    } verify { report ->
        check(report.status == "captured")
    }
}

private suspend fun prepareDeveloperSettings() {
    WebdriverBrowser.setUrl("https://localhost/")
    CaptureWdio.execute(
        """
        sessionStorage.setItem('animationDisabled', 'true');
        sessionStorage.setItem('thirdPartyAvatarsDisabled', 'true');
        """.trimIndent(),
    ).await()
    TestLogin.login {
        WebdriverBrowser.setLocation("/visual-evidence-client-logs/developer-settings/")
        WebdriverBrowser.waitUntil({ TestingLibraryBrowser.getByText("Developer settings").isDisplayed() }, timeout = 30000, timeoutMessage = "Developer settings did not become ready")
    }
    CaptureWdio.execute(
        """
        Object.keys(localStorage)
            .filter(key => key.startsWith('coupling:client-log:'))
            .forEach(key => localStorage.removeItem(key));
        """.trimIndent(),
    ).await()
    awaitVisualReadiness()
}

private suspend fun prepareAboutPage() {
    WebdriverBrowser.setUrl("https://localhost/")
    CaptureWdio.execute(
        """
        sessionStorage.setItem('animationDisabled', 'true');
        sessionStorage.setItem('thirdPartyAvatarsDisabled', 'true');
        """.trimIndent(),
    ).await()
    WebdriverBrowser.setUrl("https://localhost/about")
    WebdriverBrowser.waitUntil({ TestingLibraryBrowser.getByText("About This App").isDisplayed() }, timeout = 30000, timeoutMessage = "About page did not become ready")
    awaitVisualReadiness()
    val versionShown = CaptureWdio.execute(
        """
        window.scrollTo(0, document.documentElement.scrollHeight);
        return Array.from(document.querySelectorAll('p')).some(p => p.textContent.startsWith('Client '));
        """.trimIndent(),
    ).await()
    check(versionShown == true) { "About page client version label did not appear" }
}

private suspend fun prepareDemoCallout(callout: DemoCallout) {
    WebdriverBrowser.setUrl("https://localhost/")
    CaptureWdio.execute(
        """
        sessionStorage.setItem('animationDisabled', 'true');
        sessionStorage.setItem('thirdPartyAvatarsDisabled', 'true');
        """.trimIndent(),
    ).await()
    WebdriverBrowser.setUrl("https://localhost/demo?frame=${callout.frame}")
    WebdriverBrowser.waitUntil({ TestingLibraryBrowser.getByText(callout.heading).isDisplayed() }, timeout = 30000, timeoutMessage = "Demo callout \"${callout.heading}\" did not appear")
    awaitVisualReadiness()
}

private val fixtureParty = PartyDetails(
    id = PartyId("visual-evidence-contribution-overview-v1"),
    name = "Contribution overview example",
    animationEnabled = false,
)

private suspend fun prepareContributionOverview() {
    val sdk = sdk()
    sdk.fire(DeletePartyCommand(fixtureParty.id))
    sdk.fire(SavePartyCommand(fixtureParty))
    sdk.fire(SaveContributionCommand(fixtureParty.id, fixtureContributions()))
    WebdriverBrowser.setUrl("https://localhost/")
    CaptureWdio.execute(
        """
        sessionStorage.setItem('animationDisabled', 'true');
        sessionStorage.setItem('thirdPartyAvatarsDisabled', 'true');
        """.trimIndent(),
    ).await()
    TestLogin.login()
    ContributionOverviewPage.goTo(fixtureParty.id)
    WebdriverBrowser.waitUntil({
        ContributionOverviewPage.summaryValue("Recent contributions") == "5" &&
            ContributionOverviewPage.summaryValue("Median cycle time") == "20m" &&
            ContributionOverviewPage.summaryValue("Contributors") == "2"
    }, timeout = 30000, timeoutMessage = "Contribution evidence fixture did not become ready")
    normalizeSaveTimestamps()
    awaitVisualReadiness()
}

private val participationParty = PartyDetails(
    id = PartyId("visual-evidence-contribution-participation-v1"),
    name = "Contribution participation example",
    animationEnabled = false,
)

@OptIn(ExperimentalKotoolsTypesApi::class)
private suspend fun prepareParticipation(fixture: String) {
    val showParticipation = fixture != PARTICIPATION_BASELINE_FIXTURE
    val sdk = sdk()
    sdk.fire(DeletePartyCommand(participationParty.id))
    sdk.fire(SavePartyCommand(participationParty))
    val players = listOf("alex-engineering", "alex-research").map { handle ->
        defaultPlayer.copy(
            id = PlayerId(handle.toNotBlankString().getOrThrow()),
            name = "Alexandra Rivera-Washington",
            email = "$handle@example.invalid",
        )
    }
    players.forEach { sdk.fire(SavePlayerCommand(participationParty.id, it)) }
    val emails = players.map { it.email }.toSet()
    val contributions = listOf(
        "19" to emails,
        "19" to setOf(players.first().email),
        "21" to emails,
        "21" to setOf(players.last().email),
        "22" to emptySet(),
        null to emails,
    ).mapIndexed { index, (day, participants) ->
        ContributionInput(
            contributionId = ContributionId("participation-$index".toNotBlankString().getOrThrow()),
            participantEmails = participants,
            dateTime = day?.let { Instant.parse("2026-11-${it}T12:00:00Z") },
        )
    }
    sdk.fire(SaveContributionCommand(participationParty.id, contributions))
    WebdriverBrowser.setUrl("https://localhost/")
    CaptureWdio.execute(
        """
        sessionStorage.setItem('animationDisabled', 'true');
        sessionStorage.setItem('thirdPartyAvatarsDisabled', 'true');
        """.trimIndent(),
    ).await()
    TestLogin.login()
    WebdriverBrowser.setUrl("https://localhost/${participationParty.id.value}/contributions/visualization?window=All")
    WebdriverBrowser.waitUntil(
        {
            CaptureWdio.execute(
                """return document.querySelector('select:has(option[value="PairFrequencyHeatmap"])') !== null;""",
            ).await() == true
        },
        timeoutMessage = "Contribution visualization controls did not become ready",
    )
    if (showParticipation) {
        CaptureWdio.execute(
            """
            const style = document.querySelector('select:has(option[value="Contribution participation"])');
            style.value = 'Contribution participation';
            style.dispatchEvent(new Event('change', {bubbles: true}));
            """.trimIndent(),
        ).await()
    }
    CaptureWdio.execute(
        """
        Array.from(document.querySelectorAll('button'))
            .find(button => button.textContent === 'Select All')
            .click();
        """.trimIndent(),
    ).await()
    if (showParticipation) {
        CaptureWdio.execute(
            """
            const mode = document.querySelector('select:has(option[value="Share"])');
            mode.value = 'Share';
            mode.dispatchEvent(new Event('change', {bubbles: true}));
            mode.focus();
            """.trimIndent(),
        ).await()
        CaptureWdio.keys("Tab").await()
        CaptureWdio.keys("Enter").await()
        WebdriverBrowser.waitUntil(
            {
                CaptureWdio.execute(
                    """
                    const bars = Array.from(document.querySelectorAll('.participation-series path'));
                    const axis = Array.from(document.querySelectorAll('.participation-axis line'))
                        .find(line => line.x1.baseVal.value === line.x2.baseVal.value);
                    const top = axis ? Math.min(axis.y1.baseVal.value, axis.y2.baseVal.value) : NaN;
                    return document.querySelector('details[open] table caption')?.textContent === 'Share of recorded participations'
                        && bars.length === 4
                        && bars.filter(bar => Math.abs(bar.getBBox().y - top) < 1).length === 2;
                    """.trimIndent(),
                ).await() == true
            },
            timeoutMessage = "Participation percentage chart and keyboard-opened table did not become ready",
        )
    }
    awaitVisualReadiness()
    if (fixture == PARTICIPATION_TABLE_FIXTURE) {
        CaptureWdio.execute(
            """
            const details = document.querySelector('details[open]:has(table)');
            details.scrollIntoView({block: 'start'});
            const populated = [...details.querySelectorAll('tbody tr')].filter(row => row.textContent.includes('%'));
            if (populated.length < 2 || populated.some(row => row.getBoundingClientRect().bottom > innerHeight)) {
                throw Error('Expected two populated participation rows in the viewport');
            }
            """.trimIndent(),
        ).await()
    } else if (showParticipation) {
        CaptureWdio.execute(
            """
            Array.from(document.querySelectorAll('h2'))
                .find(heading => heading.textContent === 'Contribution participation')
                .scrollIntoView({block: 'start'});
            """.trimIndent(),
        ).await()
    }
}

private suspend fun normalizeSaveTimestamps() {
    val changed = CaptureWdio.execute(
        """
        const labels = Array.from(document.querySelectorAll('div'))
            .filter(element => element.textContent === 'Save Timestamp:');
        if (labels.length !== 5 || labels.some(label => !label.nextElementSibling)) {
            throw new Error('Expected five contribution Save Timestamp values');
        }
        labels.forEach(label => label.nextElementSibling.replaceChildren(arguments[0]));
        return labels.length;
        """.trimIndent(),
        CAPTURE_SAVE_TIMESTAMP,
    ).await()
    check(changed == 5) { "Save Timestamp normalization did not cover five contributions" }
}

@OptIn(ExperimentalKotoolsTypesApi::class)
private fun fixtureContributions() = (1..5).map { index ->
    ContributionInput(
        contributionId = ContributionId("visual-evidence-$index".toNotBlankString().getOrThrow()),
        name = "Example change $index",
        participantEmails = if (index == 1) setOf("alex@example.invalid", "sam@example.invalid") else setOf("alex@example.invalid"),
        dateTime = Instant.parse("2026-11-19T12:0$index:00Z"),
        integrationDateTime = Instant.parse("2026-11-19T12:0$index:00Z"),
        cycleTime = if (index <= 3) (index * 10).minutes else null,
        commitCount = index,
    )
}

private suspend fun awaitVisualReadiness() {
    CaptureWdio.execute(
        """
        return Promise.all([
            document.fonts.ready,
            ...Array.from(document.images).map(image => image.decode())
        ]).then(() => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve))));
        """.trimIndent(),
    ).await()
}
