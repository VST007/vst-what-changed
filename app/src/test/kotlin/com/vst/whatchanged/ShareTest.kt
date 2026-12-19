package com.vst.whatchanged

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** All data here is made up. */
class ShareTest {
    private fun facts(build: String, patch: String) = Facts("samsung SM-X", "AB1A.$build", build, "17", "9.0", patch, "6.6.1", "2026-12-16T22:05:00+02:00", 2)
    private fun app(title: String, a: String? = "1.0.2", b: String? = "1.0.3", score: Int = 12, label: String? = FROM_UPDATE) =
        Change(Group.APPS, title, a, b, label = label, score = score, pkg = "pkg.$title")
    private val patch = Change(Group.SYSTEM, "Security patch", "2026-11-05", "2026-12-05", score = 70)
    private val kernel = Change(Group.SYSTEM, "Kernel", "6.6.1", "6.6.1", score = 10)
    private val secret = Change(Group.UNINVITED, "Secret app is back", what = "Secret", seen = listOf("Secret"), score = 100, personal = true, pkg = "my.secret")

    private fun report(vararg changes: Change, fromFile: Boolean = false, missing: List<String> = emptyList()) =
        Report(facts("X1ZK4", "2026-11-05"), facts("X1ZL1", "2026-12-05"), Comparison(emptyList(), changes.toList(), missing = missing), fromFile)
    private fun ShareRow.text() = "$title|${tag.orEmpty()}|${before.orEmpty()}|" + after.joinToString("") { (text, new) -> if (new) "[$text]" else text }
    private fun phone(vararg apps: PhoneApp) = PhoneNow(facts("X1ZL1", "2026-12-05"), listOf(Detail("Modem", "M1")), apps.toList())

    @Test fun smallUpdateShowsEveryApp() = assertEquals(
        listOf("Security patch||5 Nov 2026|5 [Dec ]2026", "Kernel||6.6.1|6.6.1, [rebuilt]", "a||1.0.2|1.0.[3]", "b||1.0.2|1.0.[3]", "c||1.0.2|1.0.[3]", "d||1.0.2|1.0.[3]"),
        shareRows(report(app("a"), app("b"), app("c"), app("d"), app("shop", score = 0, label = MAYBE_STORE), kernel, patch)).map { it.text() },
    )

    @Test fun bigUpdatePutsAppsTogether() {
        val clue = Change(Group.CLUES, "Settings: Gamepad", seen = listOf("Swap sticks"), label = CLUE, score = 80, pkg = "com.android.settings")
        val rows = shareRows(report(*Array(30) { app("app$it") }, clue, patch, app("new", null, "2.0", 62), app("old", "2.0", null, 60), secret)).map { it.text() }
        assertEquals(
            listOf(
                "Settings: Gamepad|Clue, not confirmed||“Swap sticks”", "Security patch||5 Nov 2026|5 [Dec ]2026", "new|New system app||[2.0]", "old|Removed||2.0",
                "30 more system apps changed|||app0, app1 and 28 more",
            ),
            rows,
        )
    }

    /** Like a real beta update: the number on the right has to add up with the amber squares. */
    @Test fun appsThatOnlyChangedInsideAreCounted() {
        val inside = Array(19) { app("in$it", "1.0", "Same version, changed inside", 0) }
        val rebuilt = Change(Group.APPS, "r", "1", "Same version, changed inside", label = FROM_UPDATE, pkg = "r", minor = true)
        val report = report(patch, app("new", null, "2.0", 62), *Array(14) { app("app$it") }, *inside, rebuilt, app("shop", score = 0, label = MAYBE_STORE))
        assertEquals(34, report.changedApps().size)
        assertEquals(listOf("Security patch", "new", "33 more system apps changed"), shareRows(report).map { it.title })
        assertEquals("20 system apps changed", shareRows(report(patch, *inside, app("z", "1.0", "Same version, changed inside", 0))).last().title)
        // With some room, the ones with a new version keep their own line.
        assertEquals(listOf("Security patch", "a", "b", "19 more system apps changed"), shareRows(report(patch, app("a"), app("b"), *inside)).map { it.title })
        assertEquals("in0|||1.0, [changed inside]", shareRows(report(patch, inside[0])).last().text())
        assertEquals(SHARE_ROWS, shareRows(report(patch, *Array(9) { app("new$it", null, "2.0", 62) })).size)
        assertEquals("4 more system apps changed", shareRows(report(patch, *Array(8) { app("new$it", null, "2.0", 62) })).last().title)
    }

    @Test fun thePhoneAsItIs() {
        val phone = PhoneNow(facts("X1ZL1", "2026-12-05"), listOf(Detail("Android", "17"), Detail("Security patch", "2026-12-05"), Detail("Kernel", "6.6.1-a")), emptyList())
        assertEquals(listOf("Build|||X1ZL1", "Security patch|||5 December 2026", "Kernel|||6.6.1"), phoneRows(phone).map { it.text() })
        assertEquals("my-phone-Galaxy-S25-Plus-ZL1", shareName(phone, "Galaxy S25+"))
    }

    @Test fun nothingPersonalIsShared() {
        val report = report(secret, patch, app("a"))
        assertFalse(shareRows(report).any { "ecret" in it.text() })
        val html = reportBody(phone(PhoneApp("pkg.a", "a", "1.0.3")), report, "Galaxy X")
        assertFalse(html, "ecret" in html)
        assertTrue("href=\"#c1\"" in html && "id=\"c1\"" in html)
    }

    /** The app, the squares and the report all have to say the same number. */
    @Test fun theNumbersInTheReportMatchTheList() {
        val boot = Change(Group.SYSTEM, "Bootloader", "B1", "B2")
        val build = Change(Group.SYSTEM, "Build", "ZK4", "ZL1")
        val report = report(patch, kernel, build, boot, app("a"), app("shop", score = 0, label = MAYBE_STORE))
        assertEquals("4 changed" to true, sideLine(Section.HOOD, phone(), report))
        assertEquals(4, report.of(Section.HOOD).size)
        val html = reportBody(phone(PhoneApp("pkg.a", "a", "1.0.3"), PhoneApp("pkg.shop", "shop", "1.0.3")), report, "Galaxy X")
        assertTrue(html, "<h2>System <span>4</span>" in html && "<h2>Apps <span>1</span>" in html && "May be from a store <span>1</span>" in html)
        assertTrue("1 of 2 system apps changed, in amber." in html)
        assertTrue(summary(report)!! in html)
    }

    /** For showing a new phone: everything about the system, nothing about the person, and no word about changes. */
    @Test fun theReportWithoutAnUpdate() {
        val bad = "<script>alert('1')</script>\"&"
        val app = PhoneApp("com.sec.android.app.camera", "Camera", "15.1", 5_000_000, Permissions(listOf("Microphone"), listOf("Location"), 3))
        val details = listOf(Detail("Security patch", "2026-12-05"), Detail("Kernel", "6.6.1-a"), Detail("Build", "AB1A.X1ZL1"), Detail("Modem", bad))
        val html = phoneBody(PhoneNow(facts("X1ZL1", "2026-12-05"), details, listOf(app, PhoneApp(bad, bad, bad))), "Galaxy $bad")
        assertTrue(html, "<h1 class=\"name\">Galaxy &lt;" in html && "2 system apps. One square each." in html && "com.sec.android.app.camera" in html)
        assertTrue(html, "<dt>Security patch</dt><dd>5 December 2026</dd>" in html && "<dt>Kernel</dt><dd>6.6.1</dd>" in html && "<dt>Build</dt><dd>X1ZL1</dd>" in html)
        assertTrue("saved on 16 December 2026" in html && "4 parts" in html)
        assertFalse(html, "<script" in html || "alert('" in html)
        for (word in listOf("Microphone", "Location", "hanged: ", "update", "Update", "amber", "Clue", "Uninvited")) assertFalse(word, word in html)
        assertEquals(Regex("<(section|details|table|div|dl|footer)[ >]").findAll(html).count(), Regex("</(section|details|table|div|dl|footer)>").findAll(html).count())
    }

    @Test fun longNamesBreakAtTheirSeparators() {
        val sep = "\u200B"
        assertEquals("V@${sep}0842.6 (GIT@${sep}abc, Ia1)", breakable("V@0842.6 (GIT@abc, Ia1)"))
        assertEquals(breakable("a_b/c"), breakable(breakable("a_b/c")))
        assertEquals("8.2.28", breakable("8.2.28"))
        assertTrue("G_<wbr>1" in reportBody(phone(PhoneApp("p", "p", "G_1")), report(), "X"))
    }

    @Test fun textsFromAppsCantChangeThePage() {
        val bad = "<script>alert('1')</script>\"&"
        val change = Change(Group.CLUES, bad, bad, bad, bad, listOf(bad), bad, 5, pkg = bad, names = listOf(bad))
        val html = reportBody(phone(PhoneApp(bad, bad, bad)), report(change, app(bad, bad, bad)), bad)
        assertFalse(html, "<script" in html || "alert('" in html)
        assertEquals("&lt;a b=&quot;&#39;&amp;", safe("<a b=\"'&"))
    }

    @Test fun theUpdateIsNotBlamedWhenNobodyKnows() {
        val on = Change(Group.UNINVITED, "Maps: permissions switched on", seen = listOf("Microphone", "By the update, or by you since then"), score = 55, pkg = "maps")
        val back = Change(Group.UNINVITED, "Maps is back", seen = listOf("It was removed before the update"), score = 100, pkg = "maps")
        assertEquals(
            listOf("Maps is back|Uninvited||It was removed before the update", "Maps: permissions switched on|By the update or by hand||Microphone"),
            shareRows(report(on, back)).map { it.text() },
        )
    }

    @Test fun names() {
        assertEquals("what-changed-Galaxy-S25-Plus-ZL1", shareName(report(), "Galaxy S25+"))
        assertEquals("SM-X", modelCode(facts("1", "2"), "Galaxy X"))
        assertNull(modelCode(Facts("Google Pixel 10 Pro", "", "", "", null, null, null, "", 1), "Pixel 10 Pro"))
    }

    @Test fun aValueTheOldFileDoesntHaveIsNeverUnchanged() {
        fun snap(vararg probes: Pair<String, String>) = JSONObject().put("createdAt", "2026-12-18T10:00:00+02:00").put("apps", JSONArray())
            .put("probes", JSONObject().apply { probes.forEach { (k, v) -> put(k, JSONObject().put("ok", true).put("value", v)) } })
        val old = snap("model" to "samsung X", "securityPatch" to "2026-12-01", "kernel" to "6.6.1")
        val new = snap("model" to "samsung X", "securityPatch" to "2026-12-01", "kernel" to "6.6.1", "modem" to "M2", "gpuDriver" to "a, b")
        val result = Comparer(old, new, samePhone = false).compare()
        assertEquals(listOf("GPU driver", "Modem"), result.missing)
        assertTrue(result.changes.isEmpty())
        val report = Report(Facts.ofSnapshot(old), Facts.ofSnapshot(new), result, true)
        val row = keyRows(Section.NETWORK, PhoneNow.ofSnapshot(new), Report.from(JSONObject(report.toJson().toString()))).single()
        assertEquals(listOf("Modem", "not in the file", "M2", false), listOf(row.name, row.before, row.value, row.hot))
        assertEquals("not saved before", missingWords(Report(report.from, report.to, result, false)))
    }
}
