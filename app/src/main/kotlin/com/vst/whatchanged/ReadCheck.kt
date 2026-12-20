package com.vst.whatchanged

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import java.io.File
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** Only in test builds: says why the texts of some system apps can't be read. Holds nothing about the person's own apps. */
fun readCheck(context: Context): String = buildString {
    val pm = context.packageManager
    val scanner = Scanner(context) {}
    fun info(pkg: String) = pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
    fun files(app: ApplicationInfo) = (listOf(app.publicSourceDir) + app.splitPublicSourceDirs.orEmpty()).map(::File)
    fun hex(number: Int) = "0x%08x".format(number)
    /** What a step gave, or the kind of error. A test must never stop the others. */
    fun line(name: String, read: () -> Any?) {
        appendLine("$name: " + try { read() } catch (e: Throwable) { "${e.javaClass.simpleName} ${e.message?.take(90).orEmpty()}" })
    }
    fun count(res: Resources, types: List<TableType>): String {
        var names = 0
        var texts = 0
        var example = ""
        var error = ""
        for (type in types) if (type.name == "string") for (entry in 0 until type.entries) {
            try {
                val name = res.getResourceEntryName(type.id(entry))
                names++
                val text = res.getText(type.id(entry)).toString()
                if (text.isNotBlank()) texts++
                if (example.isEmpty() && ' ' in text) example = "$name = ${text.take(40)}"
            } catch (e: Throwable) {
                if (error.isEmpty()) error = e.javaClass.simpleName
            }
        }
        return "$names names, $texts texts" + (if (example.isEmpty()) "" else ", like $example") + if (error.isEmpty()) "" else ", some $error"
    }

    appendLine("${Build.MODEL} ${Build.VERSION.INCREMENTAL}, ${BuildConfig.VERSION_NAME}")
    for (pkg in listOf("com.android.systemui", "com.samsung.android.app.aodservice", "com.samsung.android.dynamiclock")) {
        val app = runCatching { info(pkg) }.getOrNull() ?: continue
        appendLine("\n$pkg")
        line("Parts") { files(app).joinToString { "${it.name} ${it.length() / 1_000_000} MB" } }
        line("Table") {
            files(app).joinToString { file ->
                ZipFile(file).use { zip -> zip.getEntry("resources.arsc")?.let { "${it.size / 1000} kB ${if (it.method == ZipEntry.STORED) "stored" else "packed"}" } ?: "none" }
            }
        }
        var types = emptyList<TableType>()
        line("Numbers") {
            types = tableTypes(files(app))
            types.groupBy { it.app to it.appName }.map { (key, list) ->
                "${"0x%02x".format(key.first)} ${key.second}, ${list.size} types, texts ${list.filter { it.name == "string" }.joinToString { "${"0x%02x".format(it.type)} (${it.entries})" }.ifEmpty { "none" }}"
            }.joinToString("; ")
        }
        line("Name of the app") { "${hex(app.labelRes)} ${app.nonLocalizedLabel ?: ""} " + pm.getResourcesForApplication(app).run { "${getResourceName(app.labelRes)} = ${getText(app.labelRes)}" } }
        line("As before") { "${scanner.readStrings(pkg).size} texts" }
        line("With the file's numbers") {
            val english = Configuration(context.resources.configuration).apply { setLocale(Locale.US) }
            count(context.createPackageContext(pkg, 0).createConfigurationContext(english).resources, types)
        }
        line("Second way") { count(pm.getResourcesForApplication(app), types) }
    }
    line("\nOther numbers") {
        pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0)).filter { it.flags and ApplicationInfo.FLAG_SYSTEM != 0 }.mapNotNull { app ->
            val numbers = runCatching { tableTypes(files(app)).map { it.app }.distinct() }.getOrDefault(emptyList())
            if (numbers.isEmpty() || numbers == listOf(0x7f)) null else "${app.packageName} ${numbers.joinToString("+") { "0x%02x".format(it) }}"
        }.sorted().joinToString().ifEmpty { "none" }
    }
}.trim()
