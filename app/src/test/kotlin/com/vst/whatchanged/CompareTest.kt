package com.vst.whatchanged

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** All data here is made up. */
class CompareTest {
    private fun app(pkg: String, version: Int = 1, system: Boolean = true, code: String? = "c1", edit: JSONObject.() -> Unit = {}) =
        JSONObject().put("package", pkg).put("label", pkg.substringAfterLast('.')).put("versionCode", version).put("versionName", "1.$version")
            .put("system", system).put("updatedOutsideSystem", false).put("installed", true).put("enabled", true).put("enabledSetting", 0)
            .put("permissionsOn", JSONArray()).apply { if (code != null) put("code", code).put("resources", "r1") }.apply(edit)

    private fun snap(
        vararg apps: JSONObject, probes: Map<String, String> = emptyMap(),
        texts: Map<String, List<Pair<String, String>>> = emptyMap(), flags: Map<String, Boolean>? = null,
    ): JSONObject {
        val json = JSONObject().put("apps", JSONArray(apps.toList()))
        json.put("probes", JSONObject().apply { probes.forEach { (k, v) -> put(k, JSONObject().put("ok", true).put("value", v)) } })
        json.put("texts", JSONObject().apply {
            texts.forEach { (p, l) -> put(p, JSONObject().put("strings", JSONArray(l.map { JSONArray().put(it.first).put(it.second) }))) }
        })
        flags?.let { all -> json.put("flags", JSONObject().apply { all.forEach { (k, v) -> put(k, JSONObject().put("on", v).put("about", "About $k")) } }) }
        return json
    }

    private fun compare(a: JSONObject, b: JSONObject, same: Boolean = true, now: (String) -> List<Pair<String, String>> = { emptyList() }) =
        Comparer(a, b, same, now).compare()

    private val settings = "com.android.settings"

    @Test fun sameSnapshotShowsNothing() {
        val s = snap(app(settings), probes = mapOf("kernel" to "6.6.1-x", "build" to "A"), texts = mapOf(settings to listOf("a" to "Hello there")), flags = mapOf("x" to true))
        assertTrue(compare(s, JSONObject(s.toString())).changes.isEmpty())
    }

    @Test fun smallUpdateStaysCalm() {
        val view = "com.samsung.android.smartmirroring"
        val a = snap(app(view), app("a.b"), probes = mapOf("securityPatch" to "2026-11-05", "kernel" to "6.6.127-a", "kernelUname" to "6.6.127-a #1 Nov", "build" to "ZK4"))
        val b = snap(app(view, 2, code = "c2"), app("a.b"), probes = mapOf("securityPatch" to "2026-12-05", "kernel" to "6.6.127-b", "kernelUname" to "6.6.127-b #1 Dec", "build" to "ZL1"))
        val result = compare(a, b)
        assertEquals(listOf("Security patch", "smartmirroring", "Kernel"), result.top.map { it.title })
        val kernel = result.changes.first { it.title == "Kernel" }
        assertEquals("Same kernel version, rebuilt for this update", kernel.seen[0])
        assertEquals("Smart View: mirrors your screen to a TV", result.top[1].what)
        assertEquals(FROM_UPDATE, result.top[1].label)
    }

    @Test fun storeUpdatesNeverLead() {
        val camera = "com.google.android.GoogleCamera"
        val change = compare(snap(app(camera)), snap(app(camera, 2) { put("updatedOutsideSystem", true) })).changes.single()
        assertEquals(MAYBE_STORE, change.label)
        assertEquals(0, change.score)
    }

    @Test fun changeWithoutNewVersionIsFound() {
        val result = compare(snap(app(settings, 37)), snap(app(settings, 37, code = "c2")))
        assertEquals("Same version, changed inside", result.changes.single().after)
        assertTrue(result.top.isEmpty())
    }

    @Test fun oldFormatWithoutFingerprints() {
        val change = compare(snap(app("a.b", 1, code = null)), snap(app("a.b", 2))).changes.single()
        assertEquals("1.2", change.after)
        assertTrue(change.seen.isEmpty())
    }

    @Test fun uninvited() {
        val a = snap(
            app("x.off") { put("enabledSetting", 3).put("enabled", false) }, app("x.sleep") { put("enabledSetting", 4) },
            app("x.gone") { put("installed", false) }, app("me.personal", system = false), app("com.google.android.documentsui"),
        )
        val camera = JSONArray().put("android.permission.CAMERA")
        val b = snap(
            app("x.off"), app("x.sleep"), app("x.gone"), app("me.personal", system = false) { put("permissionsOn", camera) },
            app("com.google.android.documentsui") { put("permissionsOn", camera) },
        )
        val found = compare(a, b)
        assertEquals(setOf("off is switched on again", "gone is back", "personal: permissions switched on"), found.changes.map { it.title }.toSet())
        assertEquals(listOf("personal: permissions switched on"), found.changes.filter { it.personal }.map { it.title })
        assertFalse(found.top.any { it.personal })
        assertTrue(compare(a, b, same = false).of(Group.UNINVITED).isEmpty())
    }

    private val hotspot = listOf(
        "wifi_hotspot_devices_title" to "Connected devices", "wifi_hotspot_devices_blocked" to "Blocked devices",
        "wifi_hotspot_devices_note" to "palm_detection",
    )

    @Test fun newTextsAreGroupedByTopic() {
        val old = listOf("title" to "Settings", "old_name" to "Same words", "label" to "Old wording")
        val new = listOf("title" to "Settings", "new_name" to "Same words", "label" to "New wording") + hotspot
        val result = compare(snap(app(settings), texts = mapOf(settings to old)), snap(app(settings), texts = mapOf(settings to new)))
        assertEquals(listOf("settings: Wifi hotspot devices", "settings: reworded texts"), result.changes.map { it.title })
        assertEquals(listOf("Connected devices", "Blocked devices"), result.changes[0].seen)
        assertEquals(CLUE, result.changes[0].label)
    }

    @Test fun checksumsAreEnough() {
        val old = listOf("title" to "Settings")
        val a = snap(app(settings) { put("textHashes", hashTexts(old)) })
        val b = snap(app(settings) { put("textHashes", hashTexts(old + hotspot)) })
        assertEquals(listOf("Connected devices", "Blocked devices"), compare(a, b) { old + hotspot }.changes.single().seen)
    }

    @Test fun hiddenNamesCompareByTextOnly() {
        val old = List(9) { "hidden" to "Text number $it" }
        val result = compare(snap(app("g.app"), texts = mapOf("g.app" to old)), snap(app("g.app"), texts = mapOf("g.app" to old.reversed() + ("hidden" to "Brand new text"))))
        assertEquals(listOf("Brand new text"), result.changes.single().seen)
        assertEquals("app: new texts", result.changes.single().title)
    }

    @Test fun tilesAndSwitches() {
        val ui = "com.android.systemui"
        fun tiles(list: String) = mapOf(ui to listOf("quick_settings_tiles_stock" to list))
        val a = snap(app(ui), texts = tiles("wifi,bt"), flags = mapOf("f.one" to false, "f.two" to true))
        val b = snap(app(ui), texts = tiles("wifi,bt,proactive_assistance"), flags = mapOf("f.one" to true, "f.two" to true, "f.three" to false))
        val titles = compare(a, b).changes.map { it.title }
        assertEquals("New Quick Settings tile: Proactive assistance", titles[0])
        assertTrue("New feature switches: 1" in titles && "Feature switches turned on: 1" in titles)
        // A "before" without switches must not make all of them look new.
        assertFalse(compare(snap(app(ui)), b).changes.any { "switches" in it.title })
    }

    @Test fun neverMoreThanFiveAndWarnsAboutOtherModel() {
        val a = snap(probes = mapOf("model" to "A"))
        val b = snap(*(1..9).map { app("n.app$it") }.toTypedArray(), probes = mapOf("model" to "B"))
        val result = compare(a, b)
        assertEquals(5, result.top.size)
        assertEquals(9, result.of(Group.APPS).size)
        assertEquals(1, result.warnings.size)
        assertNull(result.top[0].before)
    }

    @Test fun bigUpdateStillShowsTheSecurityPatch() {
        val texts = listOf("cat_food", "dog_walk", "bird_song", "fish_tank").flatMap { t -> (1..9).map { "${t}_$it" to "Some words about $t $it".replace('_', ' ') } }
        val a = snap(app(settings), probes = mapOf("securityPatch" to "2026-11-05"), texts = mapOf(settings to listOf("x" to "Settings")))
        val b = snap(app(settings), app("n.one"), app("n.two"), probes = mapOf("securityPatch" to "2026-12-05"), texts = mapOf(settings to texts))
        val top = compare(a, b).top
        assertEquals(5, top.size)
        assertEquals(mapOf(Group.CLUES to 3, Group.SYSTEM to 1, Group.APPS to 1), top.groupingBy { it.group }.eachCount())
    }

    @Test fun rebuiltAppsAreMinor() {
        val all = compare(snap(app("a.b"), app(settings)), snap(app("a.b", code = "c2"), app(settings, 2))).changes
        assertEquals(listOf(settings), all.filter { !it.minor }.map { it.pkg })
    }

    @Test fun plainTexts() {
        assertEquals("… blocked", plain("{count, plural, =1 {# blocked} other {# blocked} }"))
        assertEquals("Can't use previous lock", plain("{type, select, pin {Can't use PIN} other {Can't use previous lock} }"))
        assertEquals("After … tries, done", plain("{type, select, pin {a} other {{count, plural, =1 {After # try, done} other {After # tries, done} }} }"))
        assertEquals("Allow … to use Glow?", plain("Allow <b>%1\$s</b> to use <b>Glow</b>?"))
        assertEquals("Broken {count, plural, =1 {x", plain("Broken {count, plural, =1 {x"))
    }

    @Test fun internalTextsAreLeftOut() {
        assertTrue(listOf("keywords_glow", "wifi_set_precondition", "dns_hostname_purpose", "abc_search", "mtrl_chip").all(::isInternal))
        assertFalse(isInternal("wifi_hotspot_blocked_devices_title"))
    }

    @Test fun manySimilarTopicsBecomeOne() {
        val found = topics(listOf("pad_left_a", "pad_left_b", "pad_right_a", "pad_right_b", "pad_top_a", "pad_top_b", "wifi_x_a", "wifi_x_b", "solo").map { it to it }, false)
        assertEquals(mapOf("Pad" to 6, "Wifi x" to 2, null to 1), found.mapValues { it.value.size })
    }

    @Test fun topicsAreNamedByAllTheyShare() {
        val found = topics(listOf("gesture_double_tap_sleep_summary", "gesture_double_tap_sleep_title").map { it to it }, false)
        assertEquals(mapOf("Gesture double tap sleep" to listOf("gesture_double_tap_sleep_title", "gesture_double_tap_sleep_summary")), found.mapValues { (_, list) -> list.map { it.first } })
    }

    @Test fun anAlmostEmptyAppListIsNotUsed() {
        fun list(count: Int, system: Boolean = true) = JSONArray(List(count) { JSONObject().put("package", "a$it").put("system", system).put("installed", true) })
        assertFalse(hasAppList(null))
        assertFalse(hasAppList(list(0)))
        assertFalse(hasAppList(list(3)))
        // Only the person's own apps is not a system list either.
        assertFalse(hasAppList(list(200, system = false)))
        assertTrue(hasAppList(list(150)))
    }

    @Test fun ordinaryUpdatesShareOneLine() {
        val camera = "com.sec.android.app.camera"
        val apps = listOf("a.one", "a.two", "a.three", camera)
        val probes = mapOf("kernel" to "6.6.1-a", "kernelUname" to "x")
        val result = compare(snap(*apps.map { app(it) }.toTypedArray(), probes = probes), snap(*apps.map { app(it, 2, code = "c2") }.toTypedArray(), probes = probes + ("kernelUname" to "y")))
        assertEquals(listOf("camera", "3 system apps updated", "Kernel"), result.top.map { it.title })
        assertEquals("one, three and 1 more", result.top[1].seen.single())
        assertEquals(4, result.of(Group.APPS).size)
    }

    @Test fun tellsWhatStayedTheSame() {
        val probes = mapOf("android" to "17 (API 37)", "oneUiProperty" to "9.0 (raw 90000)", "securityPatch" to "2026-11-05")
        val texts = mapOf(settings to listOf("a" to "Hello there"))
        val result = compare(snap(app(settings), probes = probes, texts = texts), snap(app(settings), probes = probes + ("securityPatch" to "2026-12-05"), texts = texts))
        assertEquals(listOf("One UI 9.0", "Android 17"), result.same)
        assertEquals(listOf("settings"), result.noNewTexts)
    }

    @Test fun appRemovedByTheOwnerOfAFileIsNotNew() {
        val a = snap(app("x.gone") { put("installed", false) })
        assertTrue(compare(a, snap(app("x.gone")), same = false).changes.isEmpty())
    }

    @Test fun textNamesStayNextToTheirTexts() {
        val result = compare(snap(app(settings), texts = mapOf(settings to listOf("t" to "Settings"))), snap(app(settings), texts = mapOf(settings to listOf("t" to "Settings") + hotspot)))
        assertEquals(listOf("wifi_hotspot_devices_title", "wifi_hotspot_devices_blocked"), result.changes[0].names)
    }

    /** Seen on a real phone: Google updated its own parts in the same days, and Samsung got the blame. */
    @Test fun googlesOwnPartsAreNotTheUpdate() {
        fun phone(model: String, module: Int, flags: Map<String, Boolean>, vararg apps: JSONObject) = snap(*apps, probes = mapOf("model" to model, "playSystem" to "2026-11-01"), flags = flags).also { json ->
            json.put("modules", JSONObject().put("com.google.android.tethering", module).put("com.google.android.wifi", 1).put("com.samsung.android.shell", module))
            val all = json.getJSONObject("flags")
            for (key in all.keys()) all.getJSONObject(key).put("from", if ("net" in key) "/apex/com.android.tethering" else "/system")
        }
        fun both(model: String): Comparison {
            val inside = app("g.pac") { put("path", "/apex/com.android.tethering/priv-app/Pac@1/Pac.apk") }
            return compare(phone(model, 1, mapOf("net.a" to false, "ui.a" to false), app("a.b"), inside), phone(model, 2, mapOf("net.a" to true, "net.b" to false, "ui.a" to false, "ui.b" to false), app("a.b")))
        }
        val samsung = both("samsung X")
        val scores = samsung.changes.associate { it.title to it.score }
        assertEquals(
            mapOf("New feature switches: 1" to 35, "New feature switches in Google's own parts: 1" to 0, "Feature switches turned on in Google's own parts: 1" to 0, "pac" to 0, "Google Play system update" to 0), scores,
        )
        assertEquals("Same date, 1 part updated", samsung.changes.first { it.title == "Google Play system update" }.after)
        assertEquals(MAYBE_STORE, samsung.changes.first { it.title == "pac" }.label)
        // On a Pixel they come from the same place as the rest.
        val pixel = both("Google Pixel").changes.associate { it.title to it.score }
        assertEquals(listOf(35, 36, 60), listOf("New feature switches: 2", "Feature switches turned on: 1", "pac").map(pixel::get))
    }

    private val bars = "com.android.systemui"
    private fun read(vararg texts: Pair<String, String>): JSONObject.() -> Unit = { put("textCount", texts.size).put("textHashes", hashTexts(texts.toList())) }

    /** Version 1.0-beta2 couldn't read System UI on Samsung. The first snapshot that can must not make all of it look new. */
    @Test fun textsThatCouldNotBeReadBeforeAreNotNew() {
        val now = arrayOf("a_title" to "Brightness bar", "b_title" to "Volume bar")
        val result = compare(snap(app(bars, edit = read())), snap(app(bars, 2, code = "c2", edit = read(*now)), texts = mapOf(bars to now.toList())))
        assertTrue(result.of(Group.CLUES).isEmpty())
        assertEquals(listOf("systemui"), result.unread)
        assertTrue(result.noNewTexts.isEmpty())
        assertFalse(result.changes.single().seen.any { "new text" in it })
    }

    @Test fun keyAppThatCanNeverBeReadIsNamed() {
        val result = compare(snap(app(bars, edit = read())), snap(app(bars, 2, code = "c2", edit = read())))
        assertEquals(listOf("systemui"), result.unread)
        assertFalse(result.changes.single().seen.any { "No new texts" in it })
        // An ordinary app without any text is just that.
        assertTrue(compare(snap(app("a.b", edit = read())), snap(app("a.b", 2, code = "c2", edit = read()))).unread.isEmpty())
    }

    private val agents = "config_DefaultRonAgentAllowPackages"
    private fun system(vararg texts: Pair<String, String>, agent: Boolean = true) = snap(
        app("android"), app("com.example.agent") { put("label", "Example Agent") }, app("com.example.mine", system = false) { put("label", "My secret app") },
        probes = mapOf("model" to "samsung SM-X1"), texts = mapOf("android" to texts.toList() + ("a_title" to "Hello there") + ("b_title" to "Good day")),
    )

    @Test fun listOfAppsShowsWhatWasAddedAndRemoved() {
        val a = system(agents to "com.openai.chatgpt:com.example.agent:com.example.old:com.example.mine")
        val b = system(agents to "com.openai.chatgpt:com.example.agent:com.anthropic.claude:com.example.mine")
        val result = compare(a, b)
        val change = result.changes.single()
        assertEquals("Samsung's list of AI agent apps", change.title)
        assertEquals(listOf("Added: Claude", "Removed: com.example.old"), change.seen)
        assertEquals(listOf("Claude/NEW", "null/REMOVED", "ChatGPT/STILL", "Example Agent/STILL", "null/STILL"), change.list.map { "${it.name}/${it.state}" })
        assertEquals(listOf(change), result.top)
        // The same list in another order is no change, and a shared result never says that a person has an app.
        assertTrue(compare(a, system(agents to "com.example.mine:com.example.old:com.openai.chatgpt:com.example.agent")).changes.isEmpty())
        val report = Report(Facts.ofSnapshot(a), Facts.ofSnapshot(b), result, false)
        assertFalse("secret" in report.toJson().toString())
        val back = Report.from(report.toJson()).result.changes.single()
        assertEquals(change.list.map { "${it.pkg}${it.name}${it.state}" }, back.list.map { "${it.pkg}${it.name}${it.state}" })
        assertEquals("Clue, not confirmed: Added: Claude", topLine(back).second)
    }

    @Test fun newListIsNamedAsNew() {
        val change = compare(system(), system(agents to "com.openai.chatgpt:com.example.agent:com.example.x")).changes.single()
        assertEquals(listOf("New list with 3 apps: ChatGPT, Example Agent, com.example.x"), change.seen)
        val gone = compare(system(agents to "com.openai.chatgpt:com.example.agent:com.example.x"), system()).changes.single()
        assertTrue(gone.seen.single().startsWith("List removed"))
        // Without the older texts nobody can tell.
        assertTrue(compare(snap(app("android")), system(agents to "com.a.b:com.c.d:com.e.f")).of(Group.CLUES).isEmpty())
    }

    @Test fun onlyRealListsAreLists() {
        assertNull(appList("Open Settings. Then tap Wi-Fi, and wait."))
        assertNull(appList("com.example.one"))
        assertNull(appList("1.2.3:4.5.6:7.8.9"))
        assertEquals(3, appList("com.a.b;com.c.d;\ncom.e.f;com.a.b")?.size)
        assertEquals("OPPO's list of apps in search", listTitle("global_search_pkgs", "OPPO PMX110"))
        assertEquals("Google's list of apps: Magic helper", listTitle("config_magicHelperPackages", "Google Pixel"))
    }
}
