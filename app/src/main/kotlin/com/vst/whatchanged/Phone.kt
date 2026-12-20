package com.vst.whatchanged

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

private val GALAXY = mapOf(
    "SM-S948" to "Galaxy S26 Ultra", "SM-S947" to "Galaxy S26+", "SM-S942" to "Galaxy S26",
    "SM-F966" to "Galaxy Z Fold7", "SM-F766" to "Galaxy Z Flip7", "SM-F956" to "Galaxy Z Fold6", "SM-F741" to "Galaxy Z Flip6",
    "SM-F946" to "Galaxy Z Fold5", "SM-F731" to "Galaxy Z Flip5", "SM-S731" to "Galaxy S25 FE", "SM-S721" to "Galaxy S24 FE",
    "SM-S938" to "Galaxy S25 Ultra", "SM-S937" to "Galaxy S25 Edge", "SM-S936" to "Galaxy S25+", "SM-S931" to "Galaxy S25",
    "SM-S928" to "Galaxy S24 Ultra", "SM-S926" to "Galaxy S24+", "SM-S921" to "Galaxy S24",
    "SM-S918" to "Galaxy S23 Ultra", "SM-S916" to "Galaxy S23+", "SM-S911" to "Galaxy S23",
)

/** The name people know. Never the name they gave the phone, since that is often their own. */
fun phoneName(): String = GALAXY[Build.MODEL.take(7)] ?: marketName
    ?: if (Build.MODEL.startsWith(Build.MANUFACTURER, ignoreCase = true) || Build.MANUFACTURER == "Google") Build.MODEL
    else "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

/** OPPO and others call the phone "PLX110" or so, and keep the name from the box in a place of their own. */
private val marketName: String? by lazy {
    val places = listOf(
        "ro.vendor.oplus.market.enname", "ro.vendor.oplus.market.name", "ro.oppo.market.enname", "ro.oppo.market.name",
        "ro.product.marketname", "ro.vivo.market.name", "ro.config.marketing_name",
    )
    places.firstNotNullOfOrNull { name ->
        runCatching { Class.forName("android.os.SystemProperties").getMethod("get", String::class.java).invoke(null, name) as String }.getOrNull()?.trim()?.ifEmpty { null }
    }?.let { if (Build.MANUFACTURER.equals("OPPO", ignoreCase = true)) it.removePrefix("OPPO ") else it }
}

private const val GOOGLE = "com.google.android.gms"

/** The maker's own app for system updates. Only confirmed names: a wrong one is worse than About phone. */
private fun updateApp(maker: String) = when (maker.lowercase()) {
    "google" -> GOOGLE
    "samsung" -> "com.wssyncmldm"
    "xiaomi", "redmi", "poco" -> "com.android.updater"
    "oppo", "oneplus", "realme" -> "com.oplus.ota"
    else -> null
}

/** For apps without an icon: the name of their first screen. */
private val UPDATE_SCREENS = mapOf("com.android.updater" to "com.android.updater.MainActivity")

/** One way to the update page: Android's own link, answered by [pkg], or with [link] false the app [pkg] itself. */
internal data class UpdateStep(val pkg: String, val link: Boolean)

/**
 * Where to look for system updates, best first. [answering] are the system apps that answer Android's link to the update page.
 * Google's page is left out on other brands: it says "up to date" there while the maker's own update is waiting.
 */
internal fun updateSteps(maker: String, answering: List<String>): List<UpdateStep> {
    val own = updateApp(maker)
    val others = answering.filter { it != own && it != GOOGLE }.map { UpdateStep(it, true) }
    if (own == null) return others
    // Google's app is much more than updates, so it is never opened as an app.
    return listOfNotNull(UpdateStep(own, true).takeIf { own in answering }, UpdateStep(own, false).takeIf { own != GOOGLE }) + others
}

/** Each brand has its own update page. When it can't be found, About phone is where people look for it. */
fun openSoftwareUpdate(context: Context) {
    val link = Intent("android.settings.SYSTEM_UPDATE_SETTINGS")
    val answering = runCatching { context.packageManager.queryIntentActivities(link, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())) }
        .getOrDefault(emptyList()).map { it.activityInfo }.filter { it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 }.map { it.packageName }.distinct()
    val intents = updateSteps(Build.MANUFACTURER, answering).flatMap { step ->
        if (step.link) listOf(Intent(link).setPackage(step.pkg))
        else listOfNotNull(context.packageManager.getLaunchIntentForPackage(step.pkg), UPDATE_SCREENS[step.pkg]?.let { Intent().setClassName(step.pkg, it) })
    }
    context.openFirst(*intents.toTypedArray(), Intent(Settings.ACTION_DEVICE_INFO_SETTINGS), Intent(Settings.ACTION_SETTINGS))
}

fun openAppSettings(context: Context, pkg: String) =
    context.openFirst(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)), Intent(Settings.ACTION_SETTINGS))

/** Can a person open this app? [words] say why not. */
class Opening(val words: String, private val intent: Intent?) {
    val possible get() = intent != null

    fun open(context: Context) {
        if (intent != null) context.openFirst(intent)
    }
}

/** Asks the phone itself, because an app can be switched off at any time. Null when the app is gone. */
fun opening(context: Context, pkg: String): Opening? {
    val info = runCatching { context.packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0)) }.getOrNull() ?: return null
    if (!info.enabled) return Opening("No, it is switched off", null)
    val intent = context.packageManager.getLaunchIntentForPackage(pkg)
    // A home screen app is always open behind everything else, so it needs no icon.
    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val current = context.packageManager.resolveActivity(home, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))?.activityInfo?.packageName
    if (intent == null && pkg == current) return Opening("It's your home screen", null)
    return Opening(if (intent != null) "Yes" else "No, it has no icon", intent)
}

fun openNotificationSettings(context: Context) =
    context.openFirst(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))

/** The official list of fixes, opened in the browser. The app itself never goes online. */
fun openBulletin(context: Context) = context.openFirst(Intent(Intent.ACTION_VIEW, Uri.parse(bulletin().second)))

fun bulletin(): Pair<String, String> = when (Build.MANUFACTURER.lowercase()) {
    "samsung" -> "Samsung's official bulletin" to "https://security.samsungmobile.com/securityUpdate.smsb"
    "google" -> "Google's Pixel bulletin" to "https://source.android.com/docs/security/bulletin/pixel"
    else -> "Google's Android bulletin" to "https://source.android.com/docs/security/bulletin"
}

/** Our page that knows the newest version. Opened in the browser, because the app itself can't look. */
fun openUpdatePage(context: Context) = context.openFirst(Intent(Intent.ACTION_VIEW, Uri.parse(updatePage(BuildConfig.VERSION_NAME))))

private fun Context.openFirst(vararg intents: Intent) {
    for (intent in intents) {
        try {
            return startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            continue
        } catch (e: SecurityException) {
            continue
        }
    }
}
