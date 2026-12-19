package com.vst.whatchanged

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** All data here is made up. */
class ReportTest {
    private fun facts(build: String, patch: String = "2026-11-05", oneUi: String? = "9.0", android: String = "17", model: String = "samsung SM-X") =
        Facts(model, "AB1A.$build", build, android, oneUi, patch, "6.6.1", "2026-12-16T22:05:00+02:00", 505)

    private fun app(title: String, label: String? = FROM_UPDATE, minor: Boolean = false) =
        Change(Group.APPS, title, "1", "2", label = label, score = 12, pkg = title, minor = minor)

    private fun report(from: Facts, to: Facts, vararg changes: Change, fromFile: Boolean = false) =
        Report(from, to, Comparison(emptyList(), changes.toList(), noNewTexts = listOf("Camera", "Settings")), fromFile)

    @Test fun smallUpdateInWords() {
        val r = report(facts("S1XXU1ZK4"), facts("S1XXU1ZL1", "2026-12-05"), app("a"), app("b"), app("c", MAYBE_STORE), app("d", minor = true))
        assertEquals("ZK4" to "ZL1", buildNames(r.from, r.to))
        assertEquals("Security update, 2 system apps", headline(r))
        assertEquals("Still One UI 9.0 and Android 17", stillLine(r))
        assertTrue(closingLine(r).startsWith("No app was added, removed or switched back on. No new texts in the 2 key apps checked."))
    }

    @Test fun bigUpdateInWords() {
        val r = report(facts("ZK4"), facts("ZL1", oneUi = "9.5", android = "18"), app("a"))
        assertEquals("One UI 9.0 to 9.5, 1 system app", headline(r))
        assertNull(stillLine(r))
    }

    @Test fun betasInWords() {
        fun pixel(build: String, android: String, patch: String) = facts(build, patch, null, android, "Google Pixel")
        assertEquals("Android beta update, 1 system app", headline(report(pixel("1", "DEV", "2026-11-05"), pixel("2", "DEV", "2026-12-05"), app("a"))))
        assertEquals("Android beta update", headline(report(pixel("1", "17", "2026-11-05"), pixel("2", "DEV", "2026-11-05"))))
        assertEquals("Android beta to 18", headline(report(pixel("1", "DEV", "2026-11-05"), pixel("2", "18", "2026-11-05"))))
    }

    @Test fun otherPhonesShowTheirFullBuild() {
        val (a, b) = listOf("1", "2").map { facts(it, oneUi = null, model = "Google Pixel") }
        assertEquals("AE3A.240806.043", buildName(Facts("Google x", "x-userdebug 15 AE3A.240806.043 12960925 dev-keys", "1", "15", null, null, null, "", 1)))
        assertEquals("AB1A.1" to "AB1A.2", buildNames(a, b))
        assertEquals("No important changes found", headline(report(a, b)))
    }

    @Test fun aFileNeverSaysAnythingAboutSwitchedOffApps() {
        assertTrue(closingLine(report(facts("ZK4"), facts("ZL1"), fromFile = true)).startsWith("No system app was added or removed."))
    }

    @Test fun datesAndVersions() {
        assertEquals("5 November 2026", niceDate("2026-11-05"))
        assertEquals("16 Dec 2026", niceDate("2026-12-16T22:05:00.123+02:00", short = true))
        assertEquals("no date", niceDate("no date"))
        assertEquals("November to December 2026", patchSpan("2026-11-05", "2026-12-05"))
        assertEquals("December 2026 to January 2027", patchSpan("2026-12-05", "2027-01-05"))
        assertEquals("1 Dec to 5 Dec 2026", patchSpan("2026-12-01", "2026-12-05"))
        assertEquals("23", "8.2.28.23".drop(differsFrom("8.2.28.21", "8.2.28.23")))
        assertEquals("12.0", "2.9.12.0".drop(differsFrom("2.9.10.14", "2.9.12.0")))
        assertEquals("18", "18".drop(differsFrom("17", "18")))
    }

    @Test fun kernel() {
        assertEquals("ab123" to "3 Nov 2026", kernelDetails("6.6.1-android15-8-gabc-ab123-4k #1 SMP PREEMPT Tue Nov  3 10:00:00 UTC 2026"))
        assertEquals(null to null, kernelDetails("6.6.1"))
        val change = Change(Group.SYSTEM, "Kernel", "6.6.1", "6.6.1", score = 10)
        assertEquals("Kernel rebuilt" to "Same version, 6.6.1", topLine(change))
    }

    @Test fun resultSurvivesSaving() {
        val change = Change(Group.CLUES, "t", null, "b", "w", listOf("x", "y"), CLUE, 7, true, "p", true, listOf("n"))
        val r = Report(facts("ZK4", oneUi = null), facts("ZL1"), Comparison(listOf("careful"), listOf(change), listOf("s"), listOf("q")), true)
        val back = Report.from(JSONObject(r.toJson().toString()))
        assertEquals(r.toJson().toString(), back.toJson().toString())
        assertNull(back.from.oneUi)
        assertNull(back.result.changes.single().before)
    }

    @Test fun savedFileHoldsNothingPersonal() {
        fun app(pkg: String, system: Boolean) = JSONObject().put("package", pkg).put("system", system).put("versionCode", 3)
            .put("installer", "shop.secret").put("enabledSetting", 3).put("enabled", false).put("permissionsOn", JSONArray().put("CAMERA.secret"))
        fun ok(value: String) = JSONObject().put("ok", true).put("value", value)
        val full = JSONObject().put("format", "f").put("formatVersion", 3).put("phoneLanguage", "secret")
            .put("apps", JSONArray().put(app("my.secret.app", false)).put(app("sys", true)))
            .put("probes", JSONObject().put("model", ok("X")).put("default.browser", ok("my.secret.browser")).put("disabledApps", ok("1: secret")))
        val shared = withoutPersonal(full)
        assertFalse(shared.toString(), "secret" in shared.toString())
        assertEquals(1, shared.getJSONArray("apps").length())
        assertEquals(3, shared.getJSONArray("apps").getJSONObject(0).getInt("versionCode"))
        assertEquals("X", Facts.ofSnapshot(shared).model)
        assertEquals(2, full.getJSONArray("apps").length())
    }

    @Test fun twoSnapshotsOnOneDayShowTheTime() {
        assertEquals("16 Dec 2026 22:05" to "16 Dec 2026 22:05", snapshotDates(report(facts("A"), facts("B"))))
        val later = Facts("samsung X", "", "B", "17", null, null, null, "2026-12-19T10:00:00+02:00", 1)
        assertEquals("16 Dec 2026" to "19 Dec 2026", snapshotDates(report(facts("A"), later)))
        assertEquals("Camera, Phone, com.a.b", smallNames(listOf("Camera", "com.a.b", "Phone", "Camera").map { app(it) }))
    }
}
