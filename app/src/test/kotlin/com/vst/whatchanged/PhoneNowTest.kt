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

    @Test fun longVersionsAreShortOnTheFirstPage() {
        val long = "RELEASE-7.02.05.123-260101-01021234-R"
        assertEquals("7.02.05.123", shortVersion(long))
        for (text in listOf("17.01.260101.r", "6.1.000123.4", "DEV (380300320)", "R-initial", "v2101010101(Some-Viewer-App)", "")) assertEquals(text, shortVersion(text))
        assertEquals("7.02.05.123" to "7.02.06.4", shortVersions(long, "RELEASE-7.02.06.4-260202-02031234-R"))
        // Only the part behind it changed, so nothing may be cut off.
        val rebuilt = "RELEASE-7.02.05.123-260202-02031234-R"
        assertEquals(long to rebuilt, shortVersions(long, rebuilt))
        val phone = PhoneNow.ofSnapshot(snap(listOf(app("com.miui.home", long)), "model" to "Xiaomi X"))
        assertEquals(listOf("Home screen: 7.02.05.123"), keyRows(Section.HOME, phone, null).map { it.text() })
        assertEquals(long, phone.apps.single().version)
    }

    @Test fun xiaomiBuildsHaveTheirOwnName() {
        fun facts(incremental: String) = Facts.ofSnapshot(snap(emptyList(), "model" to "Xiaomi X", "build" to "AB1A.260101.001", "incremental" to incremental))
        val (old, new) = facts("OS4.0.1.0.ABCCNXM") to facts("OS4.0.2.0.ABCCNXM")
        assertEquals("OS4.0.1.0.ABCCNXM", buildName(old))
        assertEquals("OS4.0.1.0.ABCCNXM" to "OS4.0.2.0.ABCCNXM", buildNames(old, new))
        assertEquals("AB1A.260101.001", buildName(facts("12345678")))
    }

    @Test fun everyBrandOpensItsOwnUpdatePage() {
        val google = "com.google.android.gms"
        fun steps(maker: String, vararg answering: String) = updateSteps(maker, answering.toList()).map { (if (it.link) "link " else "app ") + it.pkg }
        assertEquals(listOf("app com.android.updater"), steps("Xiaomi", google))
        assertEquals(listOf("link com.oplus.ota", "app com.oplus.ota"), steps("OPPO", google, "com.oplus.ota"))
        assertEquals(listOf("app com.wssyncmldm", "link com.android.settings"), steps("samsung", "com.android.settings", google))
        assertEquals(listOf("link $google"), steps("Google", google))
        // Not a brand we know: its own page if it has one, and never Google's.
        assertEquals(emptyList<String>(), steps("vivo", google))
        assertEquals(listOf("link com.example.ota"), steps("HONOR", google, "com.example.ota"))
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

    @Test fun versionsThatSayNothingAreLeftOut() {
        val odd = snap(
            listOf(app("com.android.wifi.resources", "R-initial") { put("versionCode", 1) }, app("com.android.bluetooth", "17.0.2"), app("com.android.settings", "DEV") { put("versionCode", 380300320) }),
            "model" to "OPPO X", "modem" to "M1",
        )
        assertEquals(listOf("Modem: M1", "Bluetooth: 17.0.2"), keyRows(Section.NETWORK, PhoneNow.ofSnapshot(odd), null).map { it.text() })
        assertEquals(listOf("Settings: DEV (380300320)"), keyRows(Section.HOME, PhoneNow.ofSnapshot(odd), null).map { it.text() })
    }

    @Test fun oneApp() {
        val camera = app("com.oplus.camera") {
            put("size", 214_300_000L)
            put("permissionsAsked", JSONArray(listOf("android.permission.CAMERA", "android.permission.ACCESS_FINE_LOCATION", "android.permission.INTERNET", "com.oplus.X")))
            put("permissionsOn", JSONArray(listOf("android.permission.CAMERA")))
        }
        val app = PhoneNow.from(PhoneNow.ofSnapshot(snap(listOf(camera))).toJson())!!.apps.single()
        assertEquals("214 MB", sizeWords(app.size))
        assertEquals(listOf(listOf("Camera"), listOf("Location"), 2), listOf(app.permissions.on, app.permissions.off, app.permissions.technical))
        assertEquals(listOf(null, "1 kB", "0.4 MB", "1.2 MB", "1.00 GB"), listOf(0L, 10L, 400_000L, 1_230_000L, 1_000_000_000L).map(::sizeWords))
        val facts = Facts.ofSnapshot(before)
        assertEquals(listOf("17, same as Android", "17.1"), listOf("17", "17.1").map { versionWords(it, facts) })
    }

    @Test fun permissionsInTheWordsOfAndroid() {
        fun of(asked: String, on: String = "") = permissions(asked.split(' ').map { "android.permission.$it" }, on.split(' ').filter { it.isNotEmpty() }.map { "android.permission.$it" })
            .let { "${it.on} ${it.off} ${it.technical}" }
        assertEquals("[Location] [Microphone] 0", of("ACCESS_COARSE_LOCATION ACCESS_FINE_LOCATION RECORD_AUDIO", "ACCESS_COARSE_LOCATION"))
        // The old permission for files does nothing for apps that ask for photos.
        assertEquals("[Photos and videos] [] 0", of("READ_EXTERNAL_STORAGE READ_MEDIA_IMAGES", "READ_MEDIA_IMAGES"))
        assertEquals("[] [Files and media] 1", of("READ_EXTERNAL_STORAGE INTERNET"))
        assertEquals("[] [] 0", permissions(emptyList(), emptyList()).let { "${it.on} ${it.off} ${it.technical}" })
    }

    @Test fun explanations() {
        for (pkg in EXPLAINED) {
            assertFalse("$pkg has no short text", about(pkg).isNullOrEmpty())
            val text = explain(pkg)!!
            assertTrue("$pkg: ${text.length}", text.length in 40..330 && text.endsWith(".") && '|' !in text)
        }
        assertTrue(EXPLAINED.size > 100)
        val kinds = mapOf(
            "com.android.theme.font.notoserifsource" to "A font", "com.monotype.android.font.foundation" to "A font", "com.android.theme.icon.pebble" to "An icon style",
            "com.samsung.SMT.lang_de_de_l03" to "A spoken voice", "com.example.auto_generated_rro_product__" to "Settings or colors for another part of the system",
            "com.android.cts.ctsshim" to "For tests", "com.example.camera.test" to "For tests", "com.example.stub" to "A small stand-in for another app",
            "com.android.providers.example" to "Keeps data for other apps", "com.example.resources" to "Texts and settings for another part of the system",
        )
        for ((pkg, line) in kinds) assertEquals(pkg, line, whatIs(pkg))
        // Nothing is guessed from a word that is only a part of another one.
        for (pkg in listOf("com.example.camera", "com.example.latest", "com.example.contest.app", "com.example.fontana")) assertNull(pkg, whatIs(pkg))
        assertEquals("Samsung's camera app", whatIs("com.sec.android.app.camera"))
        // A text written for one app is never mixed with the one for its kind.
        assertNull(explain("com.android.providers.calendar"))
    }

    @Test fun anOlderUpdateShowsNothingFromToday() {
        val report = Report.from(JSONObject(report().toJson().toString()))
        val then = phoneThen(report)
        assertEquals(setOf("com.android.launcher", "com.oplus.camera", "odd.two"), then.apps.map { it.pkg }.toSet())
        assertEquals(listOf("Home screen: 17.2.41 > 17.3.2 *"), keyRows(Section.HOME, then, report).map { it.text() })
        assertEquals(listOf("Modem: M.V12.P31 > M.V12.P36 *"), keyRows(Section.NETWORK, then, report).map { it.text() })
        // The GPU driver stayed the same, and nothing here says what it was.
        assertEquals(listOf("ColorOS: 17 > 17.1 *", "Security patch: 1 Dec 2026 > 1 Jan 2027 *", "Kernel: 6.18.21, rebuilt *"), keyRows(Section.HOOD, then, report).map { it.text() })
        assertEquals("2 of 6 system apps changed.", thenLine(report))
        for (section in Section.entries) assertEquals(sideLine(section, PhoneNow.ofSnapshot(after), report), sideLine(section, then, report))
    }

    @Test fun shortDrivers() {
        assertEquals("V@0842.6", shortDriver("OpenGL ES 3.2 V@0842.6 (GIT@abc, Ia1, 17) (Date:01/02/26)"))
        assertEquals("24.2@6603887", shortDriver("OpenGL ES 3.2 build 24.2@6603887"))
        assertEquals("something else", shortDriver("something else"))
        assertTrue(shortValue("Kernel", "6.6.1-a") == "6.6.1")
    }
}
