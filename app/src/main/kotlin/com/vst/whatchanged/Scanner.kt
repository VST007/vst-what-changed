package com.vst.whatchanged

import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.content.res.Configuration
import android.content.res.Resources
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.Build
import android.os.storage.StorageManager
import android.provider.Settings
import android.provider.Telephony
import android.system.Os
import android.telecom.TelecomManager
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.OffsetDateTime
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

const val FORMAT_VERSION = 3

/** Raise it when a scan finds more than before, so an older snapshot of the same build is made again. 2: apps with numbers of their own, such as Samsung's System UI. */
const val SCAN = 2

/** One line on the screen. [ok] is false when the phone refused or gave nothing back. */
class Probe(val group: String, val key: String, val label: String, val ok: Boolean, val value: String)

/**
 * Some phones keep the app list back until the person allows it, and give an almost empty one before that.
 * Compared with a real one, every app would look removed or new. Real phones have hundreds of system apps.
 */
internal fun hasAppList(apps: JSONArray?) =
    apps != null && (0 until apps.length()).count { apps.optJSONObject(it)?.let { app -> app.optBoolean("system") && app.optBoolean("installed", true) } == true } >= 20

class ScanResult(val probes: List<Probe>, val json: JSONObject)

class Scanner(private val context: Context, private val progress: (String) -> Unit) {
    private val pm = context.packageManager
    private val probes = mutableListOf<Probe>()
    private val resources = JSONObject()

    fun scan(): ScanResult {
        progress("Reading the system…")
        system()
        progress("Reading the apps…")
        val apps = apps()
        if (!hasAppList(apps)) throw Notice("Your phone didn't show this app the list of system apps, so there is nothing to save or compare. If your phone asks to allow it, say yes and try again.")
        val texts = JSONObject()
        inside(apps, texts)
        progress("Finishing…")
        extras()

        val modules = modules()
        val flags = flags(modules)
        val files = systemFiles()

        val json = JSONObject()
            .put("format", "vst-what-changed-snapshot")
            .put("formatVersion", FORMAT_VERSION)
            .put("scan", SCAN)
            .put("createdAt", OffsetDateTime.now().toString())
            .put("createdBy", context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0)).versionName)
            .put("phoneLanguage", Locale.getDefault().toLanguageTag())
            .put("probes", JSONObject().also { all ->
                probes.forEach { all.put(it.key, JSONObject().put("ok", it.ok).put("value", it.value)) }
            })
            .put("apps", apps)
            .put("texts", texts)
            .put("modules", modules)
            .put("flags", flags)
            .put("files", files)
            .put("resources", resources)
            .put("features", JSONArray(pm.systemAvailableFeatures.mapNotNull { f -> f.name?.let { "$it ${f.version}" } }.sorted()))
        return ScanResult(probes, json)
    }

    /** Runs one test. A refusal or a crash becomes a "blocked" line and never stops the scan. */
    private fun probe(group: String, key: String, label: String, read: () -> Any?) {
        val result = runCatching { read()?.toString().orEmpty() }
        val error = result.exceptionOrNull()
        val value = when {
            error != null -> "blocked (${error.javaClass.simpleName}: ${error.message?.take(120)})"
            result.getOrThrow().isBlank() -> "blocked or not on this phone (empty answer)"
            else -> result.getOrThrow()
        }
        probes += Probe(group, key, label, error == null && result.getOrThrow().isNotBlank(), value)
    }

    // ---- System ----

    private fun system() {
        val g = "System"
        probe(g, "model", "Phone") { "${Build.MANUFACTURER} ${Build.MODEL}" }
        probe(g, "android", "Android") { "${Build.VERSION.RELEASE_OR_PREVIEW_DISPLAY} (API ${Build.VERSION.SDK_INT})" }
        probe(g, "build", "Build") { Build.DISPLAY }
        probe(g, "incremental", "Build number, short") { Build.VERSION.INCREMENTAL }
        probe(g, "fingerprint", "Fingerprint") { Build.FINGERPRINT }
        probe(g, "securityPatch", "Security patch") { Build.VERSION.SECURITY_PATCH }
        probe(g, "kernel", "Kernel") { System.getProperty("os.version") }
        probe(g, "kernelUname", "Kernel, second method") { Os.uname().run { "$release $version" } }
        probe(g, "gpuDriver", "GPU driver") { gpu() }
        probe(g, "modem", "Modem") { Build.getRadioVersion() }
        probe(g, "bootloader", "Bootloader") { Build.BOOTLOADER }
        probe(g, "playSystem", "Google Play system update") { version("com.google.android.modulemetadata") }
        probe(g, "webView", "WebView") { WebView.getCurrentWebViewPackage()?.run { "$packageName $versionName" } }
        probe(g, "storageTotal", "Storage, total") {
            gb(storageStats().getTotalBytes(StorageManager.UUID_DEFAULT))
        }
        probe(g, "storageFree", "Storage, free (approximate)") {
            gb(storageStats().getFreeBytes(StorageManager.UUID_DEFAULT))
        }

        val s = "One UI and other skins"
        if (Build.MANUFACTURER.equals("samsung", ignoreCase = true)) {
            probe(s, "oneUiSem", "One UI from SEM_PLATFORM_INT") {
                val sem = Build.VERSION::class.java.getField("SEM_PLATFORM_INT").getInt(null)
                "${oneUiFromSemPlatform(sem)} (raw $sem)"
            }
            probe(s, "oneUiProperty", "One UI from ro.build.version.oneui") {
                property("ro.build.version.oneui").let { raw ->
                    raw.toIntOrNull()?.let { "${oneUiName(it)} (raw $raw)" } ?: raw
                }
            }
            probe(s, "oneUiGetprop", "One UI from the getprop command") { getprop("ro.build.version.oneui") }
            probe(s, "region", "Region code (CSC)") { property("ro.csc.sales_code") }
        }
        // Other brands: only show the ones this phone has.
        for (name in SKIN_PROPERTIES) {
            val value = runCatching { property(name) }.getOrDefault("").ifBlank { runCatching { getprop(name) }.getOrDefault("") }
            if (value.isNotBlank()) probe(s, name, name) { value }
        }
    }

    private fun version(pkg: String) = pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0)).versionName

    /** An update that resets one of these belongs in "Uninvited". */
    private fun extras() {
        val g = "Default apps"
        fun opener(intent: Intent) =
            pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))?.activityInfo?.packageName
        probe(g, "default.home", "Home screen") { opener(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)) }
        probe(g, "default.browser", "Browser") {
            opener(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE))
        }
        probe(g, "default.phone", "Phone") { context.getSystemService(TelecomManager::class.java).defaultDialerPackage }
        probe(g, "default.messages", "Messages") { Telephony.Sms.getDefaultSmsPackage(context) }
        probe(g, "default.keyboard", "Keyboard") {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        }
    }

    /** Parts of Android that Google updates on their own. Not every phone shows them to normal apps. */
    private fun modules() = JSONObject().also { out ->
        probe("System", "modules", "Android modules") {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.MATCH_APEX.toLong()))
                .filter { it.isApex }
                .onEach { out.put(it.packageName, it.longVersionCode) }
                .size.takeIf { it > 0 }
        }
    }

    /** Android's built-in feature switches. New ones often belong to features that are not live yet. */
    private fun flags(modules: JSONObject): JSONObject {
        val out = JSONObject()
        val folders = LinkedHashSet(listOf("/system", "/system_ext", "/product", "/vendor"))
        File("/apex").list().orEmpty().filter { '@' !in it }.forEach { folders += "/apex/$it" }
        modules.keys().forEach { folders += "/apex/" + it.replace("com.google.android.", "com.android.") }
        val read = mutableListOf<String>()
        val blocked = mutableListOf<String>()
        for (folder in folders) {
            val file = File("$folder/etc/aconfig_flags.pb")
            try {
                for (flag in readFlags(file.readBytes())) {
                    out.put(
                        flag.name,
                        JSONObject().put("on", flag.on).put("fixed", flag.fixed).put("about", flag.description).put("from", folder),
                    )
                }
                read += folder
            } catch (e: Exception) {
                if (folder.count { it == '/' } == 1) blocked += "$folder (${e.message?.take(80)})"
            }
        }
        probe("System", "flags", "Feature switches") {
            check(out.length() > 0) { "none readable: ${blocked.joinToString()}" }
            val on = out.keys().asSequence().count { out.getJSONObject(it).getBoolean("on") }
            "${out.length()} found, $on on, in ${read.size} places" + if (blocked.isEmpty()) "" else ", not in ${blocked.joinToString()}"
        }
        return out
    }

    /** Names and sizes of fonts, sounds, boot animation and the like. */
    private fun systemFiles(): JSONObject {
        val out = JSONObject()
        for (root in listOf("/system", "/system_ext", "/product")) for (folder in listOf("fonts", "media", "etc/permissions", "etc/sysconfig")) {
            runCatching { File("$root/$folder").walk().maxDepth(5).filter { it.isFile }.forEach { out.put(it.path, it.length()) } }
        }
        probe("System", "files", "Fonts, sounds and settings files") { out.length().takeIf { it > 0 } }
        return out
    }

    private fun storageStats() = context.getSystemService(StorageStatsManager::class.java)

    private fun gb(bytes: Long) = String.format(Locale.US, "%.1f GB", bytes / 1e9)

    private fun property(name: String): String =
        Class.forName("android.os.SystemProperties").getMethod("get", String::class.java).invoke(null, name) as String

    private fun getprop(name: String): String {
        val process = ProcessBuilder("getprop", name).redirectErrorStream(true).start()
        return process.inputStream.bufferedReader().use { it.readText().trim() }
    }

    /** The driver version is only available from a running OpenGL context, so make a 1x1 invisible one. */
    private fun gpu(): String {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(EGL14.eglInitialize(display, IntArray(2), 0, IntArray(2), 1)) { "no display" }
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        EGL14.eglChooseConfig(
            display,
            intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE,
            ),
            0, configs, 0, 1, count, 0,
        )
        check(count[0] > 0) { "no OpenGL config" }
        val gl = EGL14.eglCreateContext(
            display, configs[0], EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0,
        )
        val surface = EGL14.eglCreatePbufferSurface(
            display, configs[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0,
        )
        try {
            check(EGL14.eglMakeCurrent(display, surface, surface, gl)) { "no OpenGL context" }
            return "${GLES20.glGetString(GLES20.GL_RENDERER)}, ${GLES20.glGetString(GLES20.GL_VERSION)}"
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(display, surface)
            EGL14.eglDestroyContext(display, gl)
        }
    }

    // ---- Apps ----

    private fun apps(): JSONArray {
        val g = "Apps"
        val out = JSONArray()
        var packages = emptyList<PackageInfo>()
        probe(g, "appCount", "App list") {
            val flags = PackageManager.GET_PERMISSIONS or PackageManager.MATCH_UNINSTALLED_PACKAGES
            packages = pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
                .filter { it.applicationInfo != null }
                .sortedBy { it.packageName }
            val system = packages.count { it.has(ApplicationInfo.FLAG_SYSTEM) }
            "${packages.size} found: $system system, ${packages.size - system} other"
        }

        val disabled = mutableListOf<String>()
        val removed = mutableListOf<String>()
        var updated = 0
        var withPermissions = 0
        var granted = 0
        var enabledFailures = 0
        var installerFailures = 0

        for (info in packages) {
            val app = info.applicationInfo!!
            val label = runCatching { app.loadLabel(pm).toString() }.getOrDefault(info.packageName)
            val installed = info.has(ApplicationInfo.FLAG_INSTALLED)
            val state = runCatching { pm.getApplicationEnabledSetting(info.packageName) }
                .onFailure { enabledFailures++ }.getOrNull()
            val installer = runCatching { pm.getInstallSourceInfo(info.packageName).installingPackageName }
                .onFailure { installerFailures++ }.getOrNull()
            val switchedOn = grantedPersonalPermissions(info)

            if (!installed) removed += label else if (!app.enabled) disabled += label
            if (info.has(ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) updated++
            if (switchedOn.isNotEmpty()) withPermissions++
            granted += switchedOn.size

            out.put(
                JSONObject()
                    .put("package", info.packageName)
                    .put("label", label)
                    .put("versionCode", info.longVersionCode)
                    .put("versionName", info.versionName)
                    .put("system", info.has(ApplicationInfo.FLAG_SYSTEM))
                    .put("updatedOutsideSystem", info.has(ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))
                    .put("installed", installed)
                    .put("enabled", app.enabled)
                    .put("enabledSetting", state)
                    .put("installer", installer)
                    .put("path", app.sourceDir)
                    .put("permissionsOn", JSONArray(switchedOn))
                    .put("permissionsAsked", JSONArray(info.requestedPermissions.orEmpty().sorted()))
                    .put("targetSdk", app.targetSdkVersion),
            )
        }

        fun names(list: List<String>) = if (list.isEmpty()) "0" else "${list.size}: ${list.joinToString()}"
        fun needApps() = check(packages.isNotEmpty()) { "no app list" }
        probe(g, "disabledApps", "Disabled apps") {
            needApps()
            names(disabled) + if (enabledFailures > 0) " ($enabledFailures could not be read)" else ""
        }
        probe(g, "removedApps", "Removed system apps, still known to the phone") { needApps(); names(removed) }
        probe(g, "updatedSystemApps", "System apps updated from a store") {
            needApps()
            "$updated" + if (installerFailures > 0) " (installer unknown for $installerFailures apps)" else ""
        }
        probe(g, "permissions", "Permissions switched on") {
            needApps()
            check(granted > 0) { "none visible" }
            "$granted in $withPermissions apps"
        }
        return out
    }

    private fun PackageInfo.has(flag: Int) = applicationInfo!!.flags and flag != 0

    private val personal = HashMap<String, Boolean>()

    /** Only permissions the user decides about, such as camera or location. */
    private fun grantedPersonalPermissions(info: PackageInfo): List<String> {
        val names = info.requestedPermissions ?: return emptyList()
        val flags = info.requestedPermissionsFlags ?: return emptyList()
        return names.filterIndexed { i, name ->
            flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0 && personal.getOrPut(name) {
                runCatching { pm.getPermissionInfo(name, 0).protection == PermissionInfo.PROTECTION_DANGEROUS }.getOrDefault(false)
            }
        }.sorted()
    }

    // ---- Text inside apps ----

    /** Opens every system app: a fingerprint of its parts, and short checksums of its English texts. */
    private fun inside(apps: JSONArray, full: JSONObject) {
        val started = System.nanoTime()
        val system = (0 until apps.length()).map { apps.getJSONObject(it) }
            .filter { it.getBoolean("system") && it.getBoolean("installed") }
        val keep = KEY_APPS.toMap()
        val found = ConcurrentHashMap<String, List<Pair<String, String>>>()
        val closed = ConcurrentLinkedQueue<String>()
        val unread = ConcurrentLinkedQueue<String>()
        val done = AtomicInteger()
        val total = AtomicInteger()
        val pool = Executors.newFixedThreadPool(4)
        for (app in system) pool.execute {
            // Each app belongs to one thread only, so adding to its JSON here is safe.
            val pkg = app.getString("package")
            try {
                val info = pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
                val print = fingerprint((listOf(info.publicSourceDir) + info.splitPublicSourceDirs.orEmpty()).map(::File))
                app.put("size", print.size).put("code", print.code).put("resources", print.resources).put("manifest", print.manifest)
            } catch (e: Throwable) {
                closed += "$pkg (${e.javaClass.simpleName})"
            }
            try {
                val strings = readStrings(pkg)
                app.put("textCount", strings.size).put("textHashes", hashTexts(strings))
                total.addAndGet(strings.size)
                if (pkg in keep) found[pkg] = strings
            } catch (e: Throwable) {
                unread += "$pkg (${e.javaClass.simpleName})"
            }
            runCatching { components(pkg, app) }
            if (pkg in keep) runCatching { readResources(pkg) }.onSuccess { found -> synchronized(resources) { resources.put(pkg, found) } }
            progress("Looking inside system apps: ${done.incrementAndGet()} of ${system.size}")
        }
        pool.shutdown()
        val finished = pool.awaitTermination(15, TimeUnit.MINUTES)

        val g = "Inside system apps"
        fun failures(list: Collection<String>) = if (list.isEmpty()) "" else ", not ${list.size}: ${list.take(8).joinToString()}"
        probe(g, "opened", "App files opened") {
            check(finished) { "took too long" }
            "${system.size - closed.size} of ${system.size}${failures(closed)}"
        }
        probe(g, "textsRead", "Texts read") { "$total in ${system.size - unread.size} apps${failures(unread)}" }
        probe(g, "insideSeconds", "Time needed") { "${(System.nanoTime() - started) / 1_000_000_000} seconds" }

        for ((pkg, label) in KEY_APPS) {
            if (system.none { it.getString("package") == pkg }) continue
            val strings = found[pkg].orEmpty()
            probe("Text inside key apps", "text.$pkg", label) {
                check(strings.isNotEmpty()) { "no text found" }
                "${strings.size} texts"
            }
            if (strings.isNotEmpty()) full.put(
                pkg,
                JSONObject().put("language", "en-US")
                    .put("strings", JSONArray().also { all -> strings.forEach { (name, text) -> all.put(JSONArray().put(name).put(text)) } }),
            )
        }
    }

    /** The screens, background parts and Quick Settings tiles an app declares, and permissions it creates. */
    private fun components(pkg: String, app: JSONObject) {
        fun info(flag: Int) = runCatching {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of((flag or PackageManager.MATCH_DISABLED_COMPONENTS).toLong()))
        }.getOrNull()
        info(PackageManager.GET_ACTIVITIES)?.let { app.put("screens", JSONArray(it.activities.orEmpty().map { a -> a.name }.sorted())) }
        info(PackageManager.GET_SERVICES)?.let { found ->
            val services = found.services.orEmpty()
            app.put("services", JSONArray(services.map { it.name }.sorted()))
            app.put("tiles", JSONArray(services.filter { it.permission == "android.permission.BIND_QUICK_SETTINGS_TILE" }.map { it.name }.sorted()))
        }
        info(PackageManager.GET_PERMISSIONS)?.let { app.put("permissionsCreated", JSONArray(it.permissions.orEmpty().map { p -> p.name }.sorted())) }
    }

    /** Names of layouts, icons and so on, plus the values of simple settings. Shows visual changes that have no text. */
    private fun readResources(pkg: String): JSONObject {
        val res = context.createPackageContext(pkg, 0).resources
        fun line(kind: String, id: Int, name: String) = when (kind) {
            "bool" -> "$name=${runCatching { res.getBoolean(id) }.getOrNull()}"
            "integer" -> "$name=${runCatching { res.getInteger(id) }.getOrNull()}"
            else -> name
        }
        ownTypes(pkg)?.let { own ->
            val found = JSONObject()
            for (type in own) if (type.name != "string" && type.name != "id") {
                val names = (0 until type.entries).mapNotNull { entry ->
                    try { line(type.name, type.id(entry), res.getResourceEntryName(type.id(entry))) } catch (e: Resources.NotFoundException) { null }
                }
                if (names.isNotEmpty()) (found.optJSONArray(type.name) ?: JSONArray().also { found.put(type.name, it) }).let { all -> names.sorted().forEach(all::put) }
            }
            return found
        }
        val base = if (pkg == "android") 0x01 shl 24 else 0x7f shl 24
        val out = JSONObject()
        var missingTypes = 0
        for (type in 1..0xff) {
            var kind: String? = null
            val names = ArrayList<String>()
            var missing = 0
            for (entry in 0..0xffff) {
                val id = base or (type shl 16) or entry
                try {
                    val name = res.getResourceEntryName(id)
                    missing = 0
                    if (kind == null) kind = res.getResourceTypeName(id)
                    if (kind == "string" || kind == "id") break
                    names += line(kind.orEmpty(), id, name)
                } catch (e: Resources.NotFoundException) {
                    if (++missing == if (kind == null) 60 else 2000) break
                }
            }
            missingTypes = if (kind == null) missingTypes + 1 else 0
            if (missingTypes == 12) break
            if (names.isNotEmpty()) kind?.let { k -> val all = out.optJSONArray(k) ?: JSONArray().also { out.put(k, it) }; names.sorted().forEach(all::put) }
        }
        return out
    }

    /** The makers of phones give some of their own apps other numbers, such as 0x7e for System UI on Samsung. */
    private fun ownTypes(pkg: String): List<TableType>? = runCatching {
        val info = pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
        ownNumbers(tableTypes((listOf(info.publicSourceDir) + info.splitPublicSourceDirs.orEmpty()).map(::File)))
    }.getOrNull()

    /** Always reads English, so changing the phone's language doesn't look like hundreds of new texts. */
    fun readStrings(pkg: String): List<Pair<String, String>> {
        val english = Configuration(context.resources.configuration).apply { setLocale(Locale.US) }
        val res = context.createPackageContext(pkg, 0).createConfigurationContext(english).resources
        ownTypes(pkg)?.let { own ->
            return own.filter { it.name == "string" }.flatMap { type ->
                (0 until type.entries).mapNotNull { entry ->
                    try {
                        (res.getResourceEntryName(type.id(entry)) to res.getText(type.id(entry)).toString()).takeIf { it.second.isNotBlank() }
                    } catch (e: Resources.NotFoundException) { null }
                }
            }
        }
        // A resource id is the package (0x7f, or 0x01 for Android itself), a type, and an entry number.
        val base = if (pkg == "android") 0x01 shl 24 else 0x7f shl 24
        fun id(type: Int, entry: Int) = base or (type shl 16) or entry
        // Asking for a number that doesn't exist is slow, so stop after a long gap instead of trying them all.
        val stringTypes = ArrayList<Int>()
        var missing = 0
        for (type in 1..0xff) {
            val name = (0..60).firstNotNullOfOrNull { entry ->
                try { res.getResourceTypeName(id(type, entry)) } catch (e: Resources.NotFoundException) { null }
            }
            if (name == "string") stringTypes += type
            missing = if (name == null) missing + 1 else 0
            if (missing == 12) break
        }
        val out = ArrayList<Pair<String, String>>()
        for (type in stringTypes) {
            missing = 0
            for (entry in 0..0xffff) {
                try {
                    val name = res.getResourceEntryName(id(type, entry))
                    missing = 0
                    val text = res.getText(id(type, entry)).toString()
                    if (text.isNotBlank()) out += name to text
                } catch (e: Resources.NotFoundException) {
                    if (++missing == 3000) break
                }
            }
        }
        return out
    }

    companion object {
        /** The texts of these are kept in full. All other system apps only get checksums. */
        val KEY_APPS = listOf(
            "android" to "Android itself",
            "com.android.systemui" to "System UI",
            "com.android.settings" to "Settings",
            // Samsung
            "com.sec.android.app.camera" to "Camera",
            "com.sec.android.app.launcher" to "One UI Home",
            "com.sec.android.gallery3d" to "Gallery",
            "com.samsung.android.dialer" to "Phone",
            // Pixel
            "com.google.android.apps.nexuslauncher" to "Pixel Launcher",
            "com.google.android.GoogleCamera" to "Pixel Camera",
            "com.google.android.settings.intelligence" to "Settings Services",
            "com.google.android.as" to "Android System Intelligence",
            "com.google.android.apps.wallpaper" to "Wallpaper & style",
            "com.google.android.permissioncontroller" to "Permissions",
            "com.google.android.documentsui" to "Files",
            "com.google.android.dialer" to "Phone by Google",
        )
        val SKIN_PROPERTIES = listOf(
            "ro.mi.os.version.name", "ro.miui.ui.version.name",
            "ro.build.version.opporom", "ro.build.version.oplusrom", "ro.build.version.oplusrom.display",
            "ro.vivo.os.name", "ro.vivo.os.version", "ro.vivo.os.build.display.id",
            "ro.build.version.magic", "ro.build.version.emui",
        )
    }
}
