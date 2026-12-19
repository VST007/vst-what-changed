package com.vst.whatchanged

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** All data here is made up. */
class PhoneNowTest {
    private fun app(pkg: String, version: String = "1.0", edit: JSONObject.() -> Unit = {}) = JSONObject().put("package", pkg).put("label", pkg.substringAfterLast('.'))
        .put("versionCode", version.hashCode()).put("versionName", version).put("system", true).put("installed", true).put("updatedOutsideSystem", false)
        .put("code", "c$version").put("resources", "r").apply(edit)

    private fun snap(apps: List<JSONObject>, vararg probes: Pair<String, String>) = JSONObject().put("createdAt", "2026-12-18T10:00:00+02:00").put("apps", JSONArray(apps))
        .put("probes", JSONObject().apply { probes.forEach { (k, v) -> put(k, JSONObject().put("ok", true).put("value", v)) } })

    private val before = snap(
        listOf(app("com.android.launcher", "17.2.41"), app("com.android.systemui", "17"), app("com.oplus.camera", "7.1"), app("com.coloros.gallery3d", "17.3"), app("odd.one")),
        "model" to "OPPO ABC1", "android" to "17 (API 37)", "build" to "ABC1_17.0.2.301(EX01)", "incremental" to "a", "ro.build.version.oplusrom" to "V17.0.0",
        "securityPatch" to "2026-12-01", "kernel" to "6.18.21-android17-x", "gpuDriver" to "Mali-G1, OpenGL ES 3.2 v1.r54p1-00eac0.abc", "modem" to "M.V12.P31,M.V12.P31",
    )
    private val after = snap(
        listOf(app("com.android.launcher", "17.3.2"), app("com.android.systemui", "17"), app("com.oplus.camera", "7.2") { put("updatedOutsideSystem", true) }, app("com.coloros.gallery3d", "17.3"), app("odd.one"), app("odd.two")),
        "model" to "OPPO ABC1", "android" to "17 (API 37)", "build" to "ABC1_17.0.2.405(EX01)", "incremental" to "b", "ro.build.version.oplusrom" to "V17.1.0",
        "securityPatch" to "2027-01-01", "kernel" to "6.18.21-android17-y", "gpuDriver" to "Mali-G1, OpenGL ES 3.2 v1.r54p1-00eac0.abc", "modem" to "M.V12.P36",
    )
    private fun report() = Report(Facts.ofSnapshot(before), Facts.ofSnapshot(after), Comparer(before, after).compare(), false)
    private fun KeyRow.text() = "$name: ${before?.let { "$it > " }.orEmpty()}$value${if (hot) " *" else ""}"

    @Test fun firstPage() {
        val phone = PhoneNow.ofSnapshot(before)
        assertEquals("ColorOS 17", phone.facts.skin)
        assertEquals(listOf("Home screen: 17.2.41", "Status bar and panel: 17"), keyRows(Section.HOME, phone, null).map { it.text() })
        assertEquals(listOf("Camera: 7.1", "Gallery: 17.3"), keyRows(Section.MEDIA, phone, null).map { it.text() })
        assertEquals(listOf("Modem: M.V12.P31"), keyRows(Section.NETWORK, phone, null).map { it.text() })
        assertEquals(listOf("Security patch: 1 December 2026", "Kernel: 6.18.21", "GPU driver: r54p1"), keyRows(Section.HOOD, phone, null).map { it.text() })
        assertEquals("1 app" to false, sideLine(Section.OTHER, phone, null))
        assertEquals("" to false, sideLine(Section.HOOD, phone, null))
        assertEquals("5 system apps, saved today. One square each.", savedLine(phone, LocalDate.of(2026, 12, 18)))
        assertEquals("5 system apps, saved 18 December 2026. One square each.", savedLine(phone, LocalDate.of(2026, 12, 25)))
    }

    @Test fun samePageAfterAnUpdate() {
        val phone = PhoneNow.ofSnapshot(after)
        val report = report()
        assertEquals("17.0.2.301" to "17.0.2.405", buildNames(report.from, report.to))
        assertEquals(listOf("Home screen: 17.2.41 > 17.3.2 *", "Status bar and panel: 17"), keyRows(Section.HOME, phone, report).map { it.text() })
        // From a store, so it is shown but never amber.
        assertEquals("Camera: 7.1 > 7.2", keyRows(Section.MEDIA, phone, report)[0].text())
        assertEquals("Store updates" to false, sideLine(Section.MEDIA, phone, report))
        assertEquals(listOf("Modem: M.V12.P31 > M.V12.P36 *"), keyRows(Section.NETWORK, phone, report).map { it.text() })
        assertEquals(
            listOf("ColorOS: 17 > 17.1 *", "Security patch: 1 Dec 2026 > 1 Jan 2027 *", "Kernel: 6.18.21, rebuilt *", "GPU driver: r54p1"),
            keyRows(Section.HOOD, phone, report).map { it.text() },
        )
        // ColorOS, patch, build and kernel: the number is always what the opened group lists.
        assertEquals(4, report.of(Section.HOOD).size)
        assertEquals("4 changed" to true, sideLine(Section.HOOD, phone, report))
        assertEquals("1 changed" to true, sideLine(Section.OTHER, phone, report))
        assertEquals("2 of 6 system apps changed, in amber.", squaresLine(phone, report))
        assertEquals(listOf("two"), report.surprises().map { it.title })
        assertEquals("ColorOS 17 to 17.1, 2 system apps", headline(report))
    }

    @Test fun everyChangeHasAPlace() {
        val report = report()
        assertEquals(report.result.changes.count { it.group in setOf(Group.SYSTEM, Group.APPS) }, Section.entries.sumOf { report.of(it).size })
    }

    @Test fun survivesSaving() {
        val phone = PhoneNow.ofSnapshot(after)
        val text = phone.toJson().toString()
        assertEquals(text, PhoneNow.from(JSONObject(text))?.toJson().toString())
        assertNull(PhoneNow.from(JSONObject().put("systemApps", 3)))
    }

    @Test fun sortedByHand() {
        assertEquals(Section.NETWORK, sectionOf("com.sec.imsservice"))
        assertEquals(Section.NETWORK, sectionOf("com.google.android.modem.pms"))
        assertEquals(Section.NETWORK, sectionOf("com.google.android.wfcactivation"))
        assertEquals(Section.OTHER, sectionOf("com.example.camera"))
        assertEquals("Samsung's camera app", about("com.sec.android.app.camera"))
        for (pkg in HOME_SCREENS) assertEquals(pkg, Section.HOME, sectionOf(pkg))
        for (pkg in CAMERAS + GALLERIES) assertEquals(pkg, Section.MEDIA, sectionOf(pkg))
        for (pkg in WIFI + BLUETOOTH) assertEquals(pkg, Section.NETWORK, sectionOf(pkg))
        for (pkg in HOME_SCREENS + CAMERAS + GALLERIES + WIFI + BLUETOOTH + CLUE_APPS) assertFalse(pkg, about(pkg).isNullOrEmpty())
        val apps = listOf("z.unknown", "com.android.theme.overlay", "com.android.documentsui", "com.android.settings").map { PhoneApp(it, it.substringAfterLast('.'), "1") }
        assertEquals(listOf("settings", "documentsui", "unknown", "overlay"), sorted(apps).map { it.label })
    }

    @Test fun skinsOfOtherBrands() {
        fun of(model: String, key: String, value: String) = skin(snap(emptyList(), "model" to model, key to value))
        assertEquals("One UI" to "9.0", of("samsung X", "oneUiProperty", "9.0 (raw 90000)"))
        assertEquals("HyperOS" to "3", of("Xiaomi X", "ro.mi.os.version.name", "OS3.0"))
        assertEquals("OxygenOS" to "16", of("OnePlus X", "ro.build.version.oplusrom", "V16.0.0"))
        assertEquals("OriginOS" to "6", of("vivo X", "ro.vivo.os.build.display.id", "OriginOS 6"))
        assertNull(of("Google X", "android", "17"))
    }

    @Test fun betaVersions() {
        assertEquals("DEV (380300320)", namedVersion("DEV", 380300320))
        assertEquals("DEV", namedVersion("DEV", 37))
        assertEquals("1.2", namedVersion("1.2", 5000))
        assertEquals("Android beta", androidName(Facts.ofSnapshot(snap(emptyList(), "android" to "DEV (API 37)"))))
        assertEquals("Android 17", androidName(Facts.ofSnapshot(before)))
        assertEquals("Nearby devices", permissionName("BLUETOOTH_CONNECT"))
        assertEquals("Read contacts", permissionName("READ_CONTACTS"))
        val clue = Change(Group.CLUES, "Settings: Forgot", seen = listOf("Use previous screen lock"), label = CLUE)
        assertEquals("Clue, not confirmed: “Use previous screen lock”", topLine(clue).second)
    }

    @Test fun shortDrivers() {
        assertEquals("V@0842.6", shortDriver("OpenGL ES 3.2 V@0842.6 (GIT@abc, Ia1, 17) (Date:01/02/26)"))
        assertEquals("24.2@6603887", shortDriver("OpenGL ES 3.2 build 24.2@6603887"))
        assertEquals("something else", shortDriver("something else"))
        assertTrue(shortValue("Kernel", "6.6.1-a") == "6.6.1")
    }
}
