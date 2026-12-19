package com.vst.whatchanged

/** A kind of small system app that comes in dozens. Found by its name only, and the longer text says so. */
internal class Kind(val line: String, val more: String, private val name: Regex) {
    fun fits(pkg: String) = name.containsMatchIn(pkg)
}

/** The first one that fits counts. */
internal val KINDS = listOf(
    Kind(
        "Settings or colors for another part of the system",
        "Its name says that it is an overlay. Those hold no program, only values such as colors, sizes or switches that take the place of another app's own ones. Phone makers use them to fit one system to many models.",
        Regex("overlay|auto_generated|\\.rro"),
    ),
    Kind("A font", "Some fonts are small apps of their own. They only hold the letters, and do nothing by themselves.", Regex("(^|\\.)fonts?\\.|\\.font$")),
    Kind("An icon style", "Holds shapes or drawings for icons. It is only used when you pick this style.", Regex("\\.theme\\.icon")),
    Kind("An accent color", "Holds a color for buttons and switches. It is only used when you pick this color.", Regex("\\.theme\\.color")),
    Kind("A spoken voice", "One language of Samsung's spoken voice, for example for reading the screen aloud.", Regex("(?i)\\.smt\\.lang")),
    Kind("A lock screen clock", "One of the clock styles for the lock screen. It is only used when you pick it.", Regex("^com\\.android\\.systemui\\.clocks\\.")),
    Kind("Pretends that the screen has a cutout", "For app developers, to try how an app looks around a camera hole or notch. Switched off on normal phones.", Regex("^com\\.android\\.internal\\.display\\.cutout")),
    Kind("A way to move around the phone", "Settings for gestures or buttons at the bottom of the screen. Only the one you picked is used.", Regex("\\.systemui\\.navbar\\.")),
    Kind("For tests", "Its name says that it is for testing. Such apps are left in the system for developers, repair shops or the factory.", Regex("(^|\\.)(cts|factory|tests?|testapp|testmode)(\\.|$)")),
    Kind("A small stand-in for another app", "Its name says that it is a stub: a tiny version that keeps the place until the full app is installed.", Regex("(^|[._])stub$|\\.stub\\.")),
    Kind("Keeps data for other apps", "Its name says that it is a provider: it stores something, such as a list or settings, and hands it to the apps that may read it.", Regex("\\.providers?\\.[a-z0-9_.]+$")),
    Kind("Texts and settings for another part of the system", "Its name says that it holds resources: texts, pictures and values, but no program.", Regex("\\.resources(\\.|$)")),
)

internal fun kindOf(pkg: String): Kind? = KINDS.firstOrNull { it.fits(pkg) }

/** One line for the lists: written for this app, or else for its kind. Null when all we have is the name. */
fun whatIs(pkg: String): String? = about(pkg) ?: kindOf(pkg)?.line

/** The longer text on the page about one app, where there is one. */
fun explain(pkg: String): String? = explanations[pkg] ?: if (about(pkg) == null) kindOf(pkg)?.more else null

/**
 * Only what is known about these apps for sure, and nothing that one phone has and another doesn't without saying so.
 * One or more full names, then the text.
 */
private const val LONG = """
android|Holds the base that every app uses: common texts, icons, windows and settings. A system update almost always changes it, also when nothing looks different.
com.android.systemui|Draws what is always around your apps: the status bar, notifications, Quick Settings, the lock screen and the volume and power menus. New looks and gestures after an update are often in here.
com.android.settings|The Settings app itself. New menus and switches appear here first, so new texts in it are good clues to new features.
com.google.android.settings.intelligence com.android.settings.intelligence|Finds things when you search in Settings, and shows suggestions at the top of it.
com.sec.android.app.launcher com.google.android.apps.nexuslauncher com.oppo.launcher com.android.launcher com.android.launcher3 com.miui.home com.hihonor.android.launcher com.bbk.launcher2|Shows your icons, folders, widgets and the list of all apps. On most phones it also shows the recent apps, so it has a part in how opening and closing apps looks.
com.sec.android.app.camera com.google.android.GoogleCamera com.oplus.camera com.oppo.camera com.android.camera com.android.camera2 com.hihonor.camera|The app you see when you take photos and videos. A part of the processing that gives photos their look is in other parts of the system, so the look can change without a new version here.
com.sec.android.gallery3d com.coloros.gallery3d com.miui.gallery com.vivo.gallery com.hihonor.photos com.android.gallery3d|Shows the photos and videos on the phone, sorts them into albums, and opens the editor.
com.google.android.apps.photos|Shows photos and videos, and can back them up to your Google account if you switch that on. It gets its updates from Google Play.
com.google.android.gms|Many apps rely on it for signing in, notifications, location and maps. Google updates it all the time, also without a system update. It has a lot of permissions because it does these jobs for other apps.
com.android.vending|Installs and updates apps, and checks them for harmful ones. It updates itself.
com.google.android.webview|When an app shows a web page without opening a browser, this is what draws it. Google updates it through Google Play, mostly for security.
com.android.chrome|The web browser from Google. On some phones it also shows the web pages inside other apps.
com.google.android.googlequicksearchbox|The search box, Discover and the voice search from Google.
com.google.android.as|Works out things such as Live Caption, Now Playing and smart replies on the phone itself. Which of them you have depends on the phone.
com.google.android.as.oss|A bridge for the phone's AI features. They have no internet access of their own, and this part fetches what they need. Its code is public.
com.google.android.aicore|Keeps Google's small AI models on the phone and runs them for other apps, so that the work doesn't need the internet.
com.samsung.android.aicore|Runs AI work for Samsung's apps on the phone itself.
com.google.android.permissioncontroller com.android.permissioncontroller|Asks if an app may use the camera, microphone or location, and shows which app used them. It also takes back permissions of apps that you don't use any more.
com.google.android.packageinstaller com.android.packageinstaller|The window that asks if you really want to install or remove an app.
com.google.android.documentsui com.android.documentsui|The window where you choose a file or a folder for another app. It is often also there as a simple app called Files.
com.google.android.ext.services com.android.ext.services|A helper that Google can update without a system update. It has a part in sorting notifications and in smart suggestions in them.
com.google.android.modulemetadata com.android.modulemetadata|Holds no program that you would notice. Its version is the date that Settings shows as "Google Play system update".
com.google.mainline.telemetry|Reports to Google which versions of the updatable Android parts are on phones, so that Google can see if an update goes well.
com.google.android.odad|Looks for harmful apps on the phone itself. It is a part of Google Play Protect.
com.google.android.apps.turbo com.google.android.turboadapter|Predicts how long the battery lasts, and helps Adaptive Battery learn which apps you use.
com.google.android.apps.safetyhub|Emergency contacts, medical details, and on some phones the detection of a car crash.
com.google.android.apps.pixel.agent|Pixel Screenshots: saves what is on your screenshots, so you can search in them later.
com.google.android.apps.pixel.nowplaying|Recognizes songs that play around you. The list of songs is on the phone, so it works without the internet.
com.google.android.apps.betterbug com.google.android.apps.internal.betterbug|The Feedback app of the Android beta. It sends a report to Google when you fill one in.
com.google.android.apps.recorder|Records sound and writes down what is said, on the phone itself.
com.google.android.apps.wallpaper com.android.wallpaper|Chooses wallpapers, colors, clocks and icon styles. The system then takes its colors from the wallpaper.
com.google.android.inputmethod.latin|The keyboard from Google, with suggestions, voice typing and a clipboard. It gets its updates from Google Play.
com.samsung.android.honeyboard|The keyboard of Galaxy phones, with suggestions, a clipboard and the writing tools of Galaxy AI on phones that have them.
com.samsung.android.lool|The part of Settings about battery, storage, memory and protection. It also decides which unused apps may sleep.
com.samsung.android.app.routines|Changes settings by itself when something happens, for example at a time, a place or when you open an app.
com.samsung.android.game.gos|Can lower the performance in games to keep the phone cooler. It caused a discussion in 2022, and since then Samsung lets people switch a part of that off.
com.samsung.android.game.gametools|The panel in games, for example to block notifications or record the screen.
com.sec.android.sdhms|Watches the temperature and what uses the battery, and slows things down when the phone gets hot.
com.samsung.android.app.smartcapture|Takes screenshots, also long ones, and has the tools to crop and draw on them.
com.samsung.android.app.aodservice|Shows the time and notifications while the screen is off.
com.samsung.android.dynamiclock|Shows another picture on the lock screen each time you wake the phone, if you switched that on.
com.samsung.android.bixby.agent|Samsung's voice assistant. It can change settings and open apps when you ask.
com.samsung.android.bixby.wakeup|Waits for the words "Hi Bixby". That is why it needs the microphone, and you can switch it off in Bixby's settings.
com.samsung.android.rubin.app|Customization Service: learns from how you use the phone to make suggestions. You can switch it off in Settings.
com.samsung.android.smartsuggestions|The widget and suggestions that offer an app or an action at the right time.
com.samsung.android.app.omcagent|Offers apps during the setup of the phone, and on some phones installs apps that your provider or region asked for.
com.samsung.android.app.updatecenter|Updates Samsung's own apps without opening the Galaxy Store.
com.sec.android.app.samsungapps|Samsung's own store. It updates many Samsung apps between system updates, which is why some changes may not come from the update.
com.samsung.android.themestore com.samsung.android.themecenter|Themes change icons, wallpapers and colors together. One of these two is the shop and the other uses the theme you picked.
com.samsung.knox.securefolder|A second, locked place on the phone for apps and files, with its own password.
com.samsung.android.fmm|Find My Mobile: finds, locks or erases a lost phone through your Samsung account.
com.samsung.android.kgclient|Knox Guard: lets a shop or provider lock a phone that isn't paid off. On a phone that you own it normally does nothing.
com.samsung.android.scloud|Samsung Cloud: backs up and syncs settings and data with your Samsung account.
com.osp.app.signin|Signs in to your Samsung account for all other Samsung apps.
com.samsung.android.oneconnect|SmartThings: finds and controls devices at home, and helps with finding lost Galaxy devices.
com.samsung.android.app.sharelive com.samsung.android.aware.service|Quick Share: sends files to phones and computers nearby over Bluetooth and Wi-Fi.
com.samsung.android.smartmirroring|Smart View: shows the phone's screen on a TV, over Wi-Fi.
com.samsung.android.incallui|The call screen, with the buttons for speaker, mute and keypad.
com.samsung.android.dialer com.google.android.dialer com.android.dialer|The keypad, your recent calls and contacts to call.
com.samsung.android.messaging com.google.android.apps.messaging com.android.messaging com.android.mms|Text messages. With RCS, messages also go over the internet, with larger pictures and a sign that the other person is typing.
com.samsung.android.smartcallprovider com.hiya.star|Looks up unknown numbers and warns about spam calls, if you switched that on.
com.sec.imsservice com.shannon.imsservice com.android.service.ims|Makes calls over 4G, 5G and Wi-Fi possible. Providers have their own rules for that, so it changes often and mostly without anything to see.
com.android.phone|Talks to the mobile network: SIM cards, network type, roaming and call settings.
com.android.server.telecom|Connects a call with the right app, speaker or headset.
com.google.android.bluetooth com.android.bluetooth|Everything about Bluetooth: pairing, sound, and sending files. On most newer phones Google can update a part of it without a system update.
com.google.android.wifi.resources com.android.wifi.resources com.samsung.android.wifi.resources|Texts and settings for Wi-Fi. The firmware of the Wi-Fi chip is something else, and apps can't see its version.
com.google.android.networkstack com.android.networkstack com.samsung.android.networkstack|Gets an address in a network, and checks if the internet really works or if a sign-in page is in the way.
com.google.android.cellbroadcastreceiver com.android.cellbroadcastreceiver com.android.cellbroadcastreceiver.module|Shows warnings from the authorities, for example about storms. They reach every phone in an area, without an app or an account.
com.google.android.euicc com.samsung.euicc|Adds, removes and switches eSIMs, the SIM cards that are built into the phone.
com.google.android.carrier com.google.android.carriersetup com.google.android.carrierconfig com.android.carrierconfig|Sets the phone up for your mobile provider, for example for calls over Wi-Fi.
com.google.android.marvin.talkback com.samsung.android.accessibility.talkback|Reads aloud what is on the screen, for people who are blind or have low vision. It only works when it is switched on.
com.wssyncmldm com.sec.android.soagent|Looks for Samsung's system updates and downloads them. These are the updates that this app is about.
com.facebook.appmanager com.facebook.system com.facebook.services|Came with the phone, and can update Facebook, Instagram and other apps from Meta outside the store. You can normally switch it off.
com.google.android.healthconnect.controller|One place where fitness and health apps share data, with your permission for each kind.
com.google.android.adservices.api|Lets apps show ads by topics that are worked out on the phone. The switches are in Settings, under ads privacy.
com.android.egg|Opens when you tap the Android version in Settings several times. Every Android version has a new one.
com.android.traceur|System Tracing: records what the system does, so developers can find out why something is slow. It only works when you start it.
com.google.android.repairmode|Puts the phone into a state without your data, so a repair shop can test it.
com.coloros.phonemanager com.oplus.phonemanager|Cleans up storage, looks for harmful apps, and has the battery settings.
"""

private val explanations: Map<String, String> by lazy {
    val out = HashMap<String, String>()
    for (line in LONG.lines()) if ('|' in line) line.substringBefore('|').split(' ').forEach { out[it] = line.substringAfter('|').trim() }
    out
}

internal val EXPLAINED get() = explanations.keys
