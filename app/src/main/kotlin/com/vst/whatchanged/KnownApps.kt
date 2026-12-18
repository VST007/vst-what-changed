package com.vst.whatchanged

/** What the best-known system apps do, in one line each. Written by us, so it works offline. */
val KNOWN_APPS = mapOf(
    "android" to "The base of the system, shared by all apps",
    "com.android.systemui" to "Status bar, notifications, Quick Settings and lock screen",
    "com.android.settings" to "The Settings app",
    "com.android.phone" to "Mobile network and call settings",
    "com.android.bluetooth" to "Bluetooth connections",
    "com.android.nfc" to "Tap to pay and NFC tags",
    "com.android.vending" to "Google's app store",
    "com.android.chrome" to "Google's web browser",
    // Google and Pixel
    "com.google.android.apps.nexuslauncher" to "The Pixel home screen and app list",
    "com.google.android.GoogleCamera" to "The Pixel camera app",
    "com.google.android.apps.photos" to "Google's photo gallery",
    "com.google.android.apps.wallpaper" to "Wallpapers, colors and icon styles",
    "com.google.android.as" to "Smart suggestions, such as Live Caption and Now Playing",
    "com.google.android.settings.intelligence" to "Search and suggestions in Settings",
    "com.google.android.permissioncontroller" to "Permission questions and the privacy screens",
    "com.google.android.documentsui" to "The file picker",
    "com.google.android.dialer" to "Google's phone app",
    "com.google.android.apps.messaging" to "Google's SMS and RCS app",
    "com.google.android.contacts" to "Google's contacts app",
    "com.google.android.gms" to "Google services used by most apps",
    "com.google.android.googlequicksearchbox" to "Google Search and Discover",
    "com.google.android.inputmethod.latin" to "Google's keyboard",
    "com.google.android.webview" to "Shows web pages inside apps",
    "com.google.android.bluetooth" to "Bluetooth connections",
    "com.google.android.packageinstaller" to "Installs and removes apps",
    "com.google.android.apps.restore" to "Backup and moving to a new phone",
    "com.google.android.apps.wellbeing" to "Screen time and focus modes",
    // Samsung
    "com.sec.android.app.camera" to "Samsung's camera app",
    "com.sec.android.app.launcher" to "The Samsung home screen and app list",
    "com.sec.android.gallery3d" to "Samsung's photo gallery",
    "com.samsung.android.dialer" to "Samsung's phone app",
    "com.samsung.android.incallui" to "The screen you see during a call",
    "com.samsung.android.messaging" to "Samsung's messages app",
    "com.samsung.android.app.contacts" to "Samsung's contacts app",
    "com.samsung.android.smartmirroring" to "Smart View: mirrors your screen to a TV",
    "com.samsung.android.honeyboard" to "Samsung's keyboard",
    "com.samsung.android.bixby.agent" to "Samsung's voice assistant",
    "com.samsung.android.app.routines" to "Modes and Routines: automates settings",
    "com.samsung.android.lool" to "Device care: battery, storage and memory",
    "com.samsung.android.app.smartcapture" to "Screenshots and screen recording",
    "com.samsung.android.app.aodservice" to "Always On Display",
    "com.samsung.android.dynamiclock" to "Changing lock screen wallpapers",
    "com.samsung.android.game.gos" to "Manages performance and heat in games",
    "com.sec.android.app.myfiles" to "Samsung's file manager",
    "com.sec.android.app.samsungapps" to "Samsung's app store",
    "com.sec.imsservice" to "Calls over 4G, 5G and Wi-Fi",
    "com.samsung.android.aircommandmanager" to "The S Pen menu",
    "com.samsung.android.wifi.resources" to "Wi-Fi settings and texts",
)

/** Launcher and camera always stand out when they get a new version. */
val STARS = setOf(
    "com.google.android.apps.nexuslauncher", "com.google.android.GoogleCamera",
    "com.sec.android.app.launcher", "com.sec.android.app.camera",
)

/** New texts in these may reach the top 5. They belong to the system, not to a store app. */
val CLUE_APPS = STARS + setOf(
    "android", "com.android.systemui", "com.android.settings", "com.google.android.apps.wallpaper",
    "com.google.android.settings.intelligence", "com.google.android.permissioncontroller",
    "com.sec.android.gallery3d", "com.samsung.android.dialer",
)
