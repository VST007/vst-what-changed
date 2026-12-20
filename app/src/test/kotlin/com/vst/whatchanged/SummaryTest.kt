package com.vst.whatchanged

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** All data here is made up. */
class SummaryTest {
    private fun facts(build: String, patch: String? = "2026-11-05", skin: String? = "One UI 9.0", android: String = "17", model: String = "samsung SM-X") =
        Facts(model, build, build, android, null, patch, "6.6.1", "2026-12-16T22:05:00+02:00", 505, skin)

    private fun app(title: String, label: String? = FROM_UPDATE, before: String? = "1", after: String? = "2", minor: Boolean = false) =
        Change(Group.APPS, title, before, after, label = label, score = 12, pkg = title, minor = minor)
    private fun apps(count: Int) = Array(count) { app("app$it") }
    private fun system(title: String, score: Int, before: String = "1", after: String = "2") = Change(Group.SYSTEM, title, before, after, score = score)
    private fun clue(score: Int) = Change(Group.CLUES, "Settings: Gamepad", seen = listOf("Swap sticks"), label = CLUE, score = score, pkg = "s")

    private val patch = system("Security patch", 70, "2026-11-05", "2026-12-05")
    private val build = system("Build", 0)

    private fun words(from: Facts, to: Facts, vararg changes: Change, checked: Boolean = true, fromFile: Boolean = false, missing: List<String> = emptyList()) =
        summary(Report(from, to, Comparison(emptyList(), changes.toList(), noNewTexts = if (checked) listOf("Settings") else emptyList(), missing = missing), fromFile))

    private val old = facts("ZK4")
    private val new = facts("ZL1", "2026-12-05")

    @Test fun smallMonthlyUpdate() {
        assertEquals("Looks like mostly fixes: new security patch, 12 system apps updated, no new features spotted.", words(old, new, patch, build, *apps(12)))
        assertEquals("Looks like mostly fixes: new security patch, no new features spotted.", words(old, new, patch, build))
        // The same number as the headline, which leaves out rebuilt apps and store updates.
        val changes = arrayOf(patch, app("a"), app("b", after = "Same version, changed inside"), app("c", MAYBE_STORE), app("d", minor = true))
        assertEquals("Looks like mostly fixes: new security patch, 2 system apps changed, no new features spotted.", words(old, new, *changes))
        assertEquals("Security update, 2 system apps", headline(Report(old, new, Comparison(emptyList(), changes.toList()), false)))
    }

    @Test fun cluesAndNewApps() {
        assertEquals("Looks like more than just fixes: new security patch, 1 system app updated, clues to new features spotted.", words(old, new, patch, app("a"), clue(60)))
        assertEquals("Looks like mostly fixes: new security patch, only small clues to new features.", words(old, new, patch, clue(0)))
        assertEquals("Looks like more than just fixes: 2 system apps changed (1 new), 1 system app removed.", words(old, facts("ZL1"), app("a"), app("n", before = null), app("r", null, after = null)))
        assertEquals("Looks like more than just fixes: 1 system app added.", words(old, facts("ZL1"), app("n", before = null)))
    }

    @Test fun newVersions() {
        assertEquals(
            "Looks like a bigger update: a new One UI version, a new Android version, new security patch, 40 system apps updated, clues to new features spotted.",
            words(old, facts("ZL1", "2026-12-05", "One UI 9.5", "18"), patch, *apps(40), clue(60)),
        )
        assertEquals("Looks like a bigger update: a new One UI version, no new features spotted.", words(facts("1", skin = "One UI 9.5"), facts("2", skin = "One UI 10"), build))
        assertEquals("Looks like a step back to an older version: no new features spotted.", words(facts("1", skin = "One UI 9.5"), facts("2"), build))
    }

    /** The One UI and Android numbers stay the same from beta to beta. Only the build name tells. */
    @Test fun oneUiBetas() {
        val (two, three) = listOf("S000BXXU7ZZLC", "S000BXXU7ZZLF").map { facts(it, skin = "One UI 9.5") }
        val finished = facts("S000BXXU7CZLG", skin = "One UI 9.5")
        assertEquals(listOf(true, false, false), listOf(two, finished, facts("S000BXXU7ZZLC", model = "Google X")).map(::oneUiBeta))
        val rebuilt = Array(401) { app("r$it", minor = true) }
        assertEquals("Looks like another step of the One UI beta: 1 system app updated, small changes inside 401 other apps, no new features spotted.", words(two, three, build, app("a"), *rebuilt))
        assertEquals("One UI beta update, 1 system app", headline(Report(two, three, Comparison(emptyList(), listOf(app("a"))), false)))
        assertTrue(words(finished, two, build)!!.startsWith("Looks like a move to the One UI beta"))
        assertTrue(words(three, finished, build)!!.startsWith("Looks like the step from the beta to the finished One UI"))
        // The version number counts more than the kind of build.
        assertTrue(words(old, facts("S000BXXU7ZZLC", skin = "One UI 9.5"), build)!!.startsWith("Looks like a bigger update: a new One UI version"))
    }

    @Test fun androidBetas() {
        fun pixel(build: String, android: String) = facts(build, skin = null, android = android, model = "Google Pixel")
        assertEquals("Looks like another step of the Android beta: 1 system app updated, no new features spotted.", words(pixel("1", "DEV"), pixel("2", "DEV"), app("a")))
        assertTrue(words(pixel("1", "17"), pixel("2", "DEV"), app("a"))!!.startsWith("Looks like a move to the Android beta: 1"))
        assertTrue(words(pixel("1", "DEV"), pixel("2", "18"), app("a"))!!.startsWith("Looks like a bigger update: a new Android version, 1"))
    }

    @Test fun storeOnlyAndNothing() {
        assertEquals("Looks like only store updates: 3 apps, and no important changes in the system.", words(old, facts("ZL1"), build, *Array(3) { app("s$it", MAYBE_STORE) }))
        assertEquals("Looks like a very small update, with nothing important that the app can see.", words(old, facts("ZL1"), build))
        assertEquals("Looks like a small update: new kernel, no new features spotted.", words(old, facts("ZL1"), build, system("Kernel", 65)))
        assertEquals("Looks like a small update: no new features spotted.", words(old, facts("ZL1"), system("Kernel", 10, "6", "6")))
        assertEquals("Looks like mostly app updates: 9 system apps updated, no new features spotted.", words(old, facts("ZL1"), *apps(9)))
    }

    @Test fun missingValuesAreNotGuessed() {
        val empty = Facts("samsung SM-X", "", "1", "", null, null, null, "", 0)
        assertEquals("Looks like a small update: 1 system app updated.", words(empty, new, app("a"), checked = false, fromFile = true, missing = listOf("Security patch")))
        assertEquals("Looks like a small update: 1 system app updated.", words(new, empty, app("a"), checked = false))
        assertNull(words(facts("1", model = "other phone"), new, app("a")))
    }

    @Test fun neverSaysNothingNewWithoutSystemUi() {
        val report = Report(old, new, Comparison(emptyList(), listOf(patch, build), noNewTexts = listOf("Settings"), unread = listOf("System UI")), false)
        assertEquals("Looks like mostly fixes: new security patch, no new features spotted, but System UI couldn't be compared.", summary(report))
        assertTrue("The texts of System UI couldn't be compared, so there may be more." in closingLine(report))
        assertEquals(listOf("System UI"), Report.from(report.toJson()).result.unread)
    }
}
