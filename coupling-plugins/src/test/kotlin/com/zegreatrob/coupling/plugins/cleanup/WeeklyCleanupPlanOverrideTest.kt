package com.zegreatrob.coupling.plugins.cleanup

import org.gradle.testkit.runner.GradleRunner
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertTrue

class WeeklyCleanupPlanOverrideTest {
    private val project = createTempDirectory("weekly-cleanup-plan").toFile().apply {
        resolve("settings.gradle.kts").writeText("rootProject.name = \"weekly-cleanup-fixture\"\n")
        resolve("build.gradle.kts").writeText("plugins { id(\"com.zegreatrob.coupling.plugins.weekly-cleanup\") }\n")
    }

    @Test
    fun `later steps keep the strategy and focus chosen when the plan was derived`() {
        val week = LocalDate.now().get(WeekFields.of(Locale.ROOT).weekOfWeekBasedYear())
        val override = WEEKLY_CLEANUP_STRATEGY_ROTATION
            .first { it != weeklyCleanupRotation(week).strategy && it != "build-warnings" }
        val focus = WEEKLY_CLEANUP_FOCUSES.first { it != weeklyCleanupRotation(week).focus }
        project.resolve("$focus/src").mkdirs()
        gradle("weeklyCleanupPlan", "-PweeklyCleanupStrategyOverride=$override", "-PweeklyCleanupFocusOverride=$focus")

        gradle("weeklyCleanupCandidates")

        val candidates = project.resolve("build/weekly-cleanup/candidates.md").readText()
        assertTrue("# Focus: $focus" in candidates, candidates)
        assertTrue(project.resolve("build/weekly-cleanup/plan.env").readText().contains("STRATEGY='$override'"))
    }

    private fun gradle(vararg arguments: String) {
        GradleRunner.create().withProjectDir(project).withPluginClasspath().withArguments(*arguments).build()
    }
}
