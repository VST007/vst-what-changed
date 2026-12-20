package com.vst.whatchanged

/** The groups of "your phone now". Apps that are not in the list below go under [OTHER] instead of being guessed. */
enum class Section(val title: String) {
    HOME("Home and system"), MEDIA("Camera and media"), NETWORK("Network and calls"), HOOD("Under the hood"), OTHER("Other system apps")
}

/**
 * Sorted by hand for Samsung, Pixel, OPPO and Xiaomi. The text is what the app does, and empty when KNOWN_APPS already says it.
 * Unlike KNOWN_APPS, this list has no influence on which changes come first.
 */
private const val SORTED = """
# OTHER
com.miui.voiceassist|Xiaomi's voice assistant
com.miui.voicetrigger|Listens for the words that wake the voice assistant
com.xiaomi.aicr|Xiaomi's AI engine
com.xiaomi.aireco|Suggestions from Xiaomi's voice assistant
com.xiaomi.aiasst.vision|Translates
com.android.browser|Xiaomi's web browser
com.xiaomi.market|Xiaomi's app store
com.xiaomi.account|Your Xiaomi account
com.miui.cloudservice|Backup and sync with Xiaomi
com.miui.cloudbackup|Backs up the phone to Xiaomi's cloud
com.miui.micloudsync|Syncs with Xiaomi's cloud
com.miui.backup|Backs up the phone
com.miui.bugreport|Help and feedback
com.miui.cit|Tests the hardware
com.bsp.catchlog|Records what the system does, for developers
com.miui.analytics|Collects usage data for Xiaomi
com.miui.systemAdSolution|Ads in Xiaomi's own apps
com.miui.misightservice|Watches the quality of the system
com.miui.tsmclient|Cards on the phone, for example for paying
com.miui.nextpay|Part of the cards on the phone
com.unionpay.tsmservice.mi|Payments with UnionPay
com.xiaomi.payment|Mi Coins, Xiaomi's own money for its apps
com.miui.passwords|Keeps your passwords
com.fido.asm|Signs in with your fingerprint or face
org.ifaa.aidl.manager|Fingerprint and face for payments
com.tencent.soter.soterserver|Fingerprint for payments
com.xiaomi.digitalkey|Car keys on the phone
com.xiaomi.finddevice|Finds a lost phone
com.miui.guardprovider|Looks for harmful apps
com.miui.securityadd|Tools while you play, and earthquake warnings
com.miui.hybrid|Runs small apps that need no installation
com.xiaomi.minigame|Small games that need no installation
com.xiaomi.gamecenter.sdk.service|Services for games
com.xiaomi.migameservice|AI for games
com.xiaomi.healthkit|Health and sports data for Xiaomi's apps
com.xiaomi.xmsf|Messages for Xiaomi's apps
com.xiaomi.xmsfkeeper|Keeps the messages for Xiaomi's apps running
com.miui.core|Base of Xiaomi's apps
com.miui.system|Base of Xiaomi's apps
com.xiaomi.micloud.sdk|Helps apps to use Xiaomi's cloud
com.xiaomi.ugd|Updates the graphics driver
com.qualcomm.qti.gpudrivers.canoe.api36|Graphics driver
com.qualcomm.qti.poweroffalarm|Lets alarms ring while the phone is off
com.qualcomm.timeservice|Keeps the clock right
com.android.provision|The first steps on a new phone
com.android.devicediagnostics|Tests the hardware
com.android.backupconfirm|Asks before a full backup
com.android.sharedstoragebackup|Backs up your files
com.android.appsearch.apk|Search inside apps
com.android.rkpdapp|Gets security keys for the phone
com.android.sdksandbox|Keeps ads apart from the apps that show them
com.google.android.gms.location.history|Google's location history
com.android.vending|
com.google.android.gms|
com.google.android.webview|
android.ext.services|Helps sort notifications
com.android.adservices.api|Ads and privacy settings
com.android.healthconnect.controller|Shares health data between apps
com.android.devicelockcontroller|Can lock a phone that isn't paid off
com.android.certinstaller|Installs certificates
com.android.keychain|Keeps certificates for apps
com.android.htmlviewer|Opens simple web files
com.android.externalstorage|Shows the phone's storage in the file picker
com.android.mtp|Shares files with a computer over USB
com.android.shell|Runs commands from a connected computer
com.android.localtransport|For testing backups
com.android.providers.userdictionary|Words you added to the dictionary
com.google.android.printservice.recommendation|Finds apps for your printer
com.google.android.gsf|Base of the Google services
com.google.android.configupdater|Updates small system lists from Google
com.coloros.activation|The electronic warranty card
com.coloros.assistantscreen|The page with cards next to the home screen
com.coloros.accessibilityassistant|Writes down what people say
com.coloros.bootreg|The first steps on a new phone
com.coloros.childrenspace|Kids mode
com.coloros.colordirectservice|Breeno Touch: actions for what is on the screen
com.heytap.speechassist|OPPO's voice assistant
com.coloros.findmyphone|Finds a lost phone
com.coloros.gamesettings|Settings for games
com.oplus.games|Tools while you play
com.coloros.operationManual|Help and feedback
com.coloros.securepay|Protection while you pay
com.coloros.systemclone|A second, separate space on the phone
com.oplus.multiapp|A second copy of an app
com.coloros.weather.service|The weather
com.heytap.browser|OPPO's web browser
com.heytap.cloud|Backup and sync with OPPO
com.heytap.market|OPPO's app store
com.heytap.quicksearchbox|Search on the whole phone
com.oplus.account|Your OPPO account
com.oplus.aiwriter|Writes texts with AI
com.oplus.battery|Battery settings
com.oplus.encryption|A locked place for private files
com.oplus.credential|Passkeys
com.oplus.cardigitalkey|Car keys on the phone
com.oplus.apprecover|Brings back system apps that were removed
com.oplus.appdetail|Checks apps before they are installed
com.oplus.ota|Downloads and installs system updates
com.oplus.upgradeguide|Shows what is new after an update
com.oplus.pay|Secure payments
com.oplus.postmanservice|Finds and fixes problems
com.oplus.thirdkit|Looks for problems in apps
com.oplus.powermonitor|Watches the power use
com.oplus.safecenter|Protects the phone and your data
com.oplus.sos|Calls for help in an emergency
com.mediatek.mt6993.gamedriver|Graphics driver for games
com.oplus.engineermode|Hidden test menus
com.oplus.logtrial|Tests of the system
com.oplus.aiwidgets|AI widgets
com.debug.loggerui|Records what the system does, for developers
com.google.android.modulemetadata|Holds the date of the Google Play system update
com.android.modulemetadata|Holds the date of the Google Play system update
com.google.mainline.telemetry|Tells Google which parts of Android are installed
com.google.android.ext.services|Helps sort notifications
com.android.ext.services|Helps sort notifications
com.google.android.setupwizard|The first steps on a new phone
com.google.android.pixel.setupwizard|The first steps on a new Pixel
com.google.android.apps.dreamliner|Wireless charging on the Pixel Stand
com.google.android.odad|Looks for harmful apps on the phone itself
com.sec.android.daemonapp|The weather
com.samsung.android.app.updatecenter|Updates Samsung's own apps
com.samsung.android.app.omcagent|Suggests apps, and can install them
com.samsung.android.mapsagent|Suggests apps
com.facebook.appmanager|Installs and updates Meta apps
com.facebook.system|Installs and updates Meta apps
com.facebook.services|Services for Meta apps
com.microsoft.appmanager|Connects the phone with a Windows computer
com.samsung.android.mdx|Connects the phone with a Windows computer
com.microsoft.skydrive|Microsoft's cloud storage
com.osp.app.signin|Your Samsung account
com.samsung.android.scloud|Backup and sync with Samsung
com.samsung.android.samsungpass|Keeps your passwords
com.samsung.android.samsungpassautofill|Fills in your passwords
com.samsung.android.spayfw|Payments with Samsung Wallet
com.samsung.android.dkey|Car and door keys in Samsung Wallet
com.samsung.android.carkey|Car keys on the phone
com.samsung.android.coldwalletservice|Keeps cryptocurrency keys
com.samsung.knox.securefolder|A locked place for apps and files
com.samsung.android.fmm|Finds a lost phone
com.samsung.android.emergency|Calls for help in an emergency
com.samsung.safetyinformation|Safety and legal texts
com.samsung.android.bixby.wakeup|Listens for "Hi Bixby"
com.samsung.android.intellivoiceservice|Speech recognition and translation
com.samsung.SMT|Samsung's spoken voice
com.samsung.android.aicore|Runs AI on the phone
com.google.android.aicore|Runs Google's AI on the phone
com.samsung.android.offline.languagemodel|A language model on the phone
com.samsung.android.smartsuggestions|Suggestions from what you do on the phone
com.samsung.android.rubin.app|Learns your habits for suggestions
com.google.android.apps.bard|Google's AI assistant
com.samsung.android.game.gametools|Tools while you play
com.samsung.gamedriver.sm8750|Graphics driver for games
com.qualcomm.qti.gpudrivers.sun.api35|Graphics driver
com.samsung.gpuwatchapp|Shows how hard the graphics chip works
com.sec.android.sdhms|Watches heat and battery
com.google.android.apps.turbo|Battery health and predictions
com.samsung.android.warrantycare|Warranty and repairs
com.sec.android.easyMover|Moves everything to a new phone
com.sec.android.easyMover.Agent|Helps Smart Switch
com.sec.android.app.SecSetupWizard|The first steps on a new Galaxy
com.android.managedprovisioning|Sets up a work phone
com.samsung.android.kidsinstaller|Installs Samsung Kids
com.sec.spp.push|Messages for Samsung's apps
com.samsung.android.kgclient|Knox Guard: can lock a phone that isn't paid off
com.sec.android.app.samsungapps|
com.google.android.apps.maps|Google's maps
com.google.android.gm|Google's mail app
com.google.android.tts|Google's spoken voice and speech recognition
com.google.android.healthconnect.controller|Shares health data between apps
com.google.ar.core|AR for apps
com.google.android.verifier|Checks who made an app
com.google.android.as.oss|Keeps the phone's AI features private
com.google.android.adservices.api|Ads and privacy settings
com.google.android.gms.supervision|Parental controls from Google
com.google.android.apps.accessibility.voiceaccess|Controls the phone by voice
com.google.audio.hearing.visualization.accessibility.scribe|Writes down what people say
com.android.printspooler|Printing
com.android.bips|Printing
com.android.traceur|Records what the system does, for developers
com.android.virtualization.terminal|A Linux terminal
com.android.egg|The surprise behind the Android version
com.android.providers.downloads|Downloads files
com.android.providers.downloads.ui|Your downloads
com.android.providers.calendar|Keeps your calendar
com.android.location.fused|Finds where you are
com.samsung.android.location|Finds where you are
com.samsung.android.providers.trash|Keeps deleted files for a while
com.sec.usbsettings|Hidden USB menus
com.sec.android.app.hwmoduletest|Tests the hardware
com.sec.android.app.parser|Hidden code menus
com.sec.android.app.factorykeystring|Hidden code menus
com.samsung.android.providers.factory|Used in the factory
com.sem.factoryapp|Used in the factory
com.sec.facatfunction|Used in the factory
com.samsung.sec.android.application.csc|Settings for your country and provider
com.samsung.android.cidmanager|Settings for your country and provider
com.android.yadayada|The Android beta notice
com.google.android.apps.betterbug|Sends feedback about Android betas
com.google.android.apps.internal.betterbug|Sends feedback about Android betas
com.google.android.apps.adm|Finds lost phones and things
com.google.android.apps.credentialmanager|Google's password manager
com.google.android.apps.docs|Google's cloud storage
com.google.android.apps.pixel.health|Measures temperature with the sensor on the back
com.google.android.apps.pixel.psi|Suggestions made on the phone, such as Magic Cue
com.google.android.apps.pixel.relationships|Favorite contacts on Pixel phones
com.google.android.apps.pixel.support|Finds and fixes problems
com.google.android.apps.diagnosticstool|Tests the hardware
com.google.android.apps.safetyhub|Emergency help and car crash detection
com.google.android.apps.tips|Tips and help for your Pixel
com.google.android.apps.weather|The weather
com.google.android.apps.work.clouddpc|Rules for work phones
com.google.android.apps.work.oobconfig|Sets up a work phone
com.google.android.calculator|The calculator
com.google.android.calendar|Google's calendar
com.google.android.deskclock|Alarms, timers and world clock
com.google.android.devicelockcontroller|Can lock a phone that isn't paid off
com.google.android.dreamlinerupdater|Updates the Pixel Stand
com.google.android.repairmode|Hides your data while the phone is repaired
com.google.android.retaildemo|The demo mode in shops
com.google.android.turboadapter|Battery health and predictions
com.google.android.scheduling.ui|Asks before a planned restart
com.android.safetyregulatoryinfo|Safety and legal texts
com.android.angle|Runs games on a newer graphics system
com.google.pixel.digitalkey.timesync|Keeps the time right for car keys
# HOME
com.android.updater|Downloads and installs system updates
com.android.thememanager|Themes, wallpapers and icons
com.android.quicksearchbox|Search on the whole phone
com.android.fileexplorer|Xiaomi's file manager
com.miui.aod|Always On Display and lock screen styles
com.miui.miwallpaper|Wallpapers
com.android.wallpapercropper|Crops wallpapers
com.android.wallpaperbackup|Backs up your wallpaper
miui.systemui.plugin|Parts of the status bar and panel
com.android.wm.shell|Split screen and floating windows
com.miui.notification|Notification settings
com.xiaomi.barrage|Notifications that move across the screen
com.miui.personalassistant|The page with cards next to the home screen
com.miui.touchassistant|A floating button for common actions
com.miui.contentextension|Actions for text and pictures you hold your finger on
com.miui.phrase|The clipboard and phrases you use often
com.miui.securityinputmethod|The keyboard for passwords
com.sohu.inputmethod.sogou.xiaomi|The Sogou keyboard
com.xiaomi.type|Xiaomi's AI keyboard
com.android.inputdevices|Layouts for connected keyboards
com.miui.securitycenter|Cleaning, battery and safety
com.miui.powerkeeper|Battery and performance
com.lbe.security.miui|The permission settings
com.miui.packageinstaller|Installs and removes apps
com.xiaomi.misettings|More settings from Xiaomi
com.miui.accessibility|Helps people who can't hear well
com.miui.greenguard|Limits for a child's phone
com.goodix.fingerprint.producttest|Tests the fingerprint sensor
com.qti.service.colorservice|Screen colors
com.qualcomm.qti.qcolor|Screen colors
com.android.avatarpicker|Profile pictures
com.android.dreams.basic|Screen savers
com.android.privatespace|A hidden place for private apps
com.coloros.digitalwellbeing|Screen time and limits for the family
com.coloros.floatassistant|A floating button for common actions
com.coloros.scenemode|A simple mode with big icons
com.coloros.smartsidebar|The panel at the edge of the screen
com.heytap.pictorial|Changing lock screen pictures
com.oplus.eyeprotect|Warmer screen colors for the eyes
com.oplus.gesture|Gestures and motions
com.oplus.keyboard|OPPO's keyboard
com.oplus.keyguard.clock.base|Lock screen clocks
com.oplus.keyguard.personality.clocks|Lock screen clocks
com.oplus.keyguard.style.widgets|Widgets on the lock screen
com.oplus.notificationmanager|Notification settings
com.oplus.pscanvas|Several apps on one screen
com.oplus.securitypermission|The permission settings
com.oplus.systemui.plugins|Parts of the status bar and panel
com.oplus.uxdesign|Wallpapers and style
android|
com.android.systemui|
com.android.settings|
com.sec.android.app.launcher|
com.google.android.apps.nexuslauncher|
com.android.launcher|The home screen and app list
com.android.launcher3|The home screen and app list
com.oppo.launcher|The home screen and app list
com.miui.home|The home screen and app list
com.hihonor.android.launcher|The home screen and app list
com.bbk.launcher2|The home screen and app list
com.sec.android.app.easylauncher|The simple home screen with big icons
com.sec.android.app.desktoplauncher|The home screen of DeX
com.sec.android.dexsystemui|Status bar and panel in DeX
com.sec.android.emergencylauncher|The home screen in power saving
com.google.android.settings.intelligence|
com.android.settings.intelligence|Search and suggestions in Settings
com.sec.providers.settingsearch|Search in Settings
com.android.providers.settings|Keeps the phone's settings
com.google.android.permissioncontroller|
com.android.permissioncontroller|Permission questions and the privacy screens
com.google.android.packageinstaller|
com.android.packageinstaller|Installs and removes apps
com.google.android.documentsui|
com.android.documentsui|The file picker
com.sec.android.app.myfiles|
com.coloros.filemanager|OPPO's file manager
com.google.android.apps.wallpaper|
com.google.android.apps.wallpaper.pixel|Wallpapers and colors on Pixel phones
com.google.android.apps.aiwallpapers|Wallpapers made by AI
com.google.pixel.livewallpaper|Moving wallpapers
com.android.wallpaper.livepicker|Chooses moving wallpapers
com.android.wallpaper|Wallpapers, colors and icon styles
com.samsung.android.wallpaper.live|Moving wallpapers
com.samsung.android.wallpaper.res|The wallpapers that come with the phone
com.samsung.android.app.aodservice|
com.samsung.android.dynamiclock|
com.samsung.android.themecenter|Uses the theme you picked
com.samsung.android.themestore|Themes, wallpapers and icons
com.samsung.android.honeyboard|
com.google.android.inputmethod.latin|
com.samsung.android.lool|
com.samsung.android.app.routines|
com.google.android.apps.wellbeing|
com.sec.android.easysettings|Settings for easy mode
com.oplus.wallpapers|Wallpapers
com.coloros.wallpapers|Wallpapers
com.oplus.aod|Always On Display
com.heytap.themestore|Themes, wallpapers and icons
com.oplus.themestore|Themes, wallpapers and icons
com.nearme.themestore|Themes, wallpapers and icons
com.coloros.lockassistant|Helps the lock screen
com.coloros.smartlock|Unlocks with a trusted device
com.coloros.phonemanager|Cleaning, battery and safety
com.oplus.phonemanager|Cleaning, battery and safety
com.oplus.securitykeyboard|The keyboard for passwords
com.coloros.securitykeyboard|The keyboard for passwords
com.samsung.android.app.dressroom|Wallpapers, colors and icon styles
com.samsung.android.app.clipboardedge|The clipboard in the edge panel
com.samsung.android.app.taskedge|Shortcuts in the edge panel
com.samsung.android.service.peoplestripe|Favorite contacts in the edge panel
com.sec.android.app.quicktool|Compass, ruler and more in the edge panel
com.samsung.android.biometrics.app.setting|Fingerprint and face settings
com.samsung.faceservice|Unlocks the phone with your face
com.samsung.android.bluelightfilter|Warmer screen colors for the evening
com.samsung.android.sead|Adapts the screen colors to the light around you
com.samsung.android.forest|Screen time and focus modes
com.samsung.android.app.parentalcare|Limits for a child's phone
com.samsung.android.sm.devicesecurity|Looks for harmful apps
com.samsung.android.rampart|Blocks apps and commands from unsafe places
com.samsung.android.privacydashboard|Shows which apps used your permissions
com.samsung.android.da.daagent|A second copy of a messaging app
com.samsung.android.accessibility.talkback|Reads the screen aloud
com.google.android.marvin.talkback|Reads the screen aloud
com.samsung.accessibility|The Accessibility settings
com.sec.android.app.magnifier|Magnifies what is in front of the camera
com.samsung.android.app.readingglass|Magnifies a part of the screen
com.sec.android.easyonehand|One-handed mode
com.samsung.android.service.aircommand|The S Pen menu
com.samsung.android.aircommandmanager|
com.samsung.android.service.airviewdictionary|Translates words with the S Pen
com.samsung.android.sdk.handwriting|Reads handwriting
com.samsung.android.widget.pictureframe|The Gallery widget
com.sec.android.widgetapp.easymodecontactswidget|Contacts on the simple home screen
com.sec.android.provider.badge|The numbers on app icons
com.android.internal.systemui.navbar.gestural|Swipe gestures at the bottom of the screen
com.android.internal.systemui.navbar.threebutton|The three buttons at the bottom of the screen
com.samsung.internal.systemui.navbar.gestural_no_hint|Swipe gestures without the line
com.samsung.internal.systemui.navbar.sec_gestural|Samsung's swipe gestures
com.samsung.internal.systemui.navbar.sec_gestural_no_hint|Samsung's swipe gestures without the line
com.android.intentresolver|The window that opens when you share
com.android.credentialmanager|Passwords and passkeys when you sign in
com.android.storagemanager|Frees up storage
com.wssyncmldm|Downloads and installs system updates
com.sec.android.soagent|Looks for system updates
com.android.dynsystem|Tries out another system version
com.android.emergency|Medical details and contacts for an emergency
com.android.multiuser|Several people on one phone
com.android.pixeldisplayservice|Screen settings on Pixel phones
com.android.settings.blazer|Settings for this Pixel model
com.android.systemui.accessibility.accessibilitymenu|A big menu for common actions
com.android.systemui.clocks.bignum|A lock screen clock
com.android.systemui.clocks.calligraphy|A lock screen clock
com.android.systemui.clocks.growth|A lock screen clock
com.android.systemui.clocks.inflate|A lock screen clock
com.android.systemui.clocks.metro|A lock screen clock
com.android.systemui.clocks.numoverlap|A lock screen clock
com.android.systemui.clocks.weather|A lock screen clock with the weather
com.android.systemui.plugin.globalactions.wallet|Cards in the power menu
com.google.android.accessibility.switchaccess|Controls the phone with a switch
com.google.android.apps.ai.icons|App icons made to your taste
com.google.android.apps.customization.pixel|Themes for Pixel phones
com.google.android.apps.pixel.customizationbundle|Packs of wallpapers, icons and sounds
com.google.android.apps.emojiwallpaper|Wallpapers made of emoji
com.google.android.apps.magicportrait|Wallpapers with live effects
com.google.android.wallpaper.effects|Wallpapers with depth and motion
com.google.android.apps.pixel.launcherconnector|Search on the Pixel home screen
com.google.android.apps.nbu.files|Google's file manager
com.google.android.avatarpicker|Profile pictures
com.google.android.pixel.avatarpicker|Profile pictures on Pixel phones
com.google.android.flipendo|Extreme Battery Saver
com.google.android.settings.future.biometrics.faceenroll|Sets up Face Unlock
com.google.android.storagemanager|Frees up storage
com.google.assistant.hubui|Screen savers
com.google.android.nas|Sorts and summarizes notifications
com.google.android.factoryota|Updates the system before first use
# MEDIA
com.miui.mediaviewer|Shows photos, and plays videos and music
com.miui.extraphoto|Blurs the background in photos
com.xiaomi.cameramind|Improves pictures from the camera
com.xiaomi.cameratools|Tools for the camera
com.miui.screenshot|Takes and crops screenshots
com.miui.misound|Sound and earphone settings
com.qualcomm.wfd.service|Shows the screen on a TV
com.android.oemextensions|Camera effects for other apps
com.android.photopicker|Lets an app see only the photos you pick
com.coloros.karaoke|Lets you hear your own voice in the earphones
com.coloros.sharescreen|Shares your screen with others
com.oplus.cast|Shows the screen on a TV
com.oplus.engineercamera|Tests the camera
com.mediatek.miravision.ui|Picture settings of the screen
com.sec.android.app.camera|
com.google.android.GoogleCamera|
com.oplus.camera|Takes photos and videos
com.oppo.camera|Takes photos and videos
com.android.camera|Takes photos and videos
com.android.camera2|Takes photos and videos
com.hihonor.camera|Takes photos and videos
com.sec.android.gallery3d|
com.coloros.gallery3d|Shows your photos and videos
com.miui.gallery|Shows your photos and videos
com.vivo.gallery|Shows your photos and videos
com.hihonor.photos|Shows your photos and videos
com.android.gallery3d|Shows your photos and videos
com.google.android.apps.photos|
com.android.cameraextensions|Camera effects for other apps
com.google.android.apps.camera.services|Camera effects for other apps
com.google.pixel.camera.services|Camera effects for other apps
com.samsung.android.cameraxservice|Camera effects for other apps
com.samsung.android.camerasdkservice|Camera effects for other apps
com.sec.android.app.camera.sticker|Stickers in the camera
com.samsung.android.motionphoto.app|Short videos inside photos
com.samsung.android.motionphoto.viewer|Short videos inside photos
com.samsung.android.photoremasterservice|Improves old or blurry photos
com.sec.android.mimage.photoretouching|Edits photos
com.samsung.android.video|Plays videos on the phone
com.samsung.android.videolist|The list of your videos
com.coloros.video|Plays videos on the phone
com.sec.android.app.music|Plays songs on the phone
com.heytap.music|Plays songs on the phone
com.google.android.apps.youtube.music|Music from YouTube
com.google.android.youtube|Google's video app
com.google.android.videos|Films and series from Google
com.samsung.android.app.smartcapture|
com.oplus.screenshot|Takes and crops screenshots
com.coloros.screenshot|Takes and crops screenshots
com.oplus.screenrecorder|Records what is on the screen
com.coloros.screenrecorder|Records what is on the screen
com.sec.android.app.voicenote|Records your voice
com.coloros.soundrecorder|Records your voice
com.google.android.apps.recorder|Records and writes down speech
com.sec.android.app.soundalive|Equalizer and audio settings
com.android.musicfx|Equalizer and audio settings
com.oplus.audio.effectcenter|Equalizer and audio settings
com.oppo.multimedia.dolby|Dolby sound
com.samsung.android.setting.multisound|Plays one app on another speaker
com.sec.android.splitsound|Plays one app on another speaker
com.samsung.android.mediacontroller|Controls what is playing
com.oplus.mediacontroller|Controls what is playing
com.android.soundpicker|Chooses ringtones
com.google.android.soundpicker|Chooses ringtones
com.samsung.android.app.soundpicker|Chooses ringtones
com.samsung.android.secsoundpicker|Chooses ringtones
com.android.providers.media|Keeps the list of photos, videos and songs
com.android.providers.media.module|Keeps the list of photos, videos and songs
com.google.android.providers.media.module|Keeps the list of photos, videos and songs
com.samsung.android.providers.media|Keeps the list of photos, videos and songs
com.google.android.photopicker|Lets an app see only the photos you pick
com.samsung.android.smartmirroring|
com.samsung.android.singletake.service|Photos and videos from one shot
com.samsung.android.app.camera.sticker.facearavatar.preload|Stickers in the camera
com.samsung.android.stickercenter|Stickers for the camera and keyboard
com.samsung.android.aremoji|Your own avatar
com.samsung.android.app.sketchbook|Makes pictures with AI
com.samsung.android.app.vex.scanner|Scans documents with the camera
com.samsung.android.bixbyvision.framework|Recognizes what the camera sees
com.samsung.android.visionintelligence|Recognizes what the camera sees
com.samsung.android.vtcamerasettings|Effects in video calls
com.samsung.android.hwresourceshare|Uses the camera of another Galaxy device
com.samsung.android.globalpostprocmgr|Edits photos and videos
com.samsung.storyservice|Makes stories from your photos
com.samsung.android.agent.storage|Keeps the gallery in the cloud
com.samsung.app.newtrim|Cuts videos
com.sec.android.app.vepreload|Edits videos
com.sec.android.app.ve.vebgm|Music for the video editor
com.sec.hearingadjust|Fits the sound to your hearing
com.samsung.accessory.budsunitemgr|Galaxy Buds
com.samsung.android.app.earphonetypec|Samsung's USB-C headset
com.samsung.android.audiomirroring|Plays the phone's sound somewhere else
com.samsung.android.allshare.service.mediashare|Plays media on devices nearby
com.samsung.mediasearch|Finds photos and videos by what is in them
com.sec.factory.camera|Tests the camera in the factory
com.android.eyedropper|Picks a color from the screen
com.android.DeviceAsWebcam|Uses the phone as a webcam
com.android.systemui.screenrecord.markup|Drawing on screen recordings
com.google.android.markup|Crops and draws on screenshots
com.google.android.accessibility.soundamplifier|Makes quiet sounds louder
com.google.android.apps.pixel.agent|Keeps and searches your screenshots
com.google.android.apps.pixel.creativeassistant|Makes pictures with AI
com.google.android.apps.pixel.nowplaying|Recognizes music around you
# NETWORK
com.miui.mishare.connectivity|Sends files to devices nearby
com.milink.service|Connects your devices
com.xiaomi.mi_connect_service|Connects devices nearby
com.xiaomi.mirror|Connects your devices
com.miui.carlink|Connects the phone with your car
com.xiaomi.mis|Connects the phone with a Xiaomi car
com.xiaomi.bluetooth|Bluetooth extras
vendor.qti.bluetooth.xpan|Bluetooth earphones over Wi-Fi
com.xiaomi.aiasst.service|Help during calls, with AI
com.miui.audiomonitor|Records calls
com.miui.yellowpage|Phone numbers of companies
com.xiaomi.simactivate.service|Activates the SIM card for Xiaomi's services
com.xiaomi.registration|Services for mobile providers
com.xiaomi.apn|Internet settings for each mobile provider
com.xiaomi.carrierconfig|Settings for each mobile provider
com.xiaomi.metoknlp|Finds where you are with the networks nearby
com.qualcomm.location|Shares where you are in an emergency
com.wapi.wapicertmanage|Certificates for Chinese Wi-Fi networks
org.codeaurora.ims|Calls over 4G, 5G and Wi-Fi
com.qualcomm.qti.ims|Calls over 4G, 5G and Wi-Fi
vendor.qti.iwlan|Calls over Wi-Fi
com.qualcomm.qti.confdialer|Calls with several people
com.qualcomm.qti.cne|Picks mobile network or Wi-Fi
com.qualcomm.qti.server.qtiwifi|Wi-Fi extras
com.qualcomm.qti.uim|Works with the SIM card
com.qualcomm.qti.uimGbaApp|Works with the SIM card
com.qualcomm.uimremoteclient|Works with the SIM card
com.qualcomm.uimremoteserver|Works with the SIM card
com.qualcomm.qti.remoteSimlockAuth|Works with the SIM card
com.qualcomm.qcrilmsgtunnel|Passes messages to the modem
com.qualcomm.atfwd|Passes commands from the modem to the phone
com.qti.phone|Mobile network
com.qti.ltebc|Broadcasts over 4G
vendor.qti.data.ntnsatapp|Data over satellite
com.xiaomi.mtb|Tests the modem
com.mediatek.ims|Calls over 4G, 5G and Wi-Fi
com.mediatek.telephony|Helps with the mobile network
vendor.mediatek.iwlanservice|Calls over Wi-Fi
com.heytap.opluscarlink|Connects the phone with your car
com.oplus.ocar|Connects the phone with your car
com.heytap.mydevices|Your own devices
com.heytap.accessory|Connects devices nearby
com.oplus.linker|Connects your devices
com.oplus.devicehub|Connects devices of other brands
com.oplus.dfs|Files on your other devices
com.oplus.ohome|Your devices at home
com.oplus.remotecontrol|Controls a computer from the phone
com.oplus.owork|Opens the phone from a web browser
com.oplus.aicall|Help during calls, with AI
com.oplus.blacklistapp|Blocks calls and messages
com.ted.number|Shows where a number is from
com.oplus.beidouservice|Messages over satellite
com.oplus.bttestmode|Tests Bluetooth
com.oplus.nfcengineertest|Tests NFC
com.oplus.engineernetwork|Tests the network
com.oplus.cellularqoe|Watches the quality of the mobile network
com.oplus.tai.wifiqoe|Watches the quality of the Wi-Fi
com.oplus.nhs|Watches the health of the network
com.oplus.networksense|Network service of OPPO
com.oplus.nas|Network service of OPPO
com.oplus.nas.acc|Network service of OPPO
com.oplus.nas.data|Network service of OPPO
com.oplus.nas.dds|Network service of OPPO
com.oplus.nas.network|Network service of OPPO
com.oplus.nas.recovery|Network service of OPPO
com.oplus.nas.voice|Network service of OPPO
com.oplus.nrMode|5G modes
com.oplus.trafficmonitor|Shows how much data you use
com.oplus.wifibackuprestore|Backs up your Wi-Fi networks
com.oplus.locationproxy|Shares your location with your mobile provider
com.wapi.wapicertmanager|Certificates for Chinese Wi-Fi networks
com.android.phone|
com.android.server.telecom|Connects your calls
com.android.providers.telephony|Keeps messages and network settings
com.google.android.dialer|
com.android.dialer|The phone app
com.samsung.android.dialer|
com.samsung.android.incallui|
com.android.incallui|The screen you see during a call
com.samsung.android.app.telephonyui|SIM and network screens
com.samsung.android.app.telephonyui.esimclient|Sets up an eSIM
com.samsung.android.app.contacts|
com.google.android.contacts|
com.android.contacts|Your contacts
com.android.providers.contacts|Keeps your contacts
com.android.providers.blockednumber|Keeps the numbers you blocked
com.samsung.android.messaging|
com.google.android.apps.messaging|
com.android.messaging|SMS messages
com.android.mms|SMS messages
com.android.mms.service|Sends and receives MMS
com.sec.imsservice|
com.google.android.ims|Chat messages and calls over the network
com.android.service.ims|Calls over 4G, 5G and Wi-Fi
com.android.imsserviceentitlement|Turns on Wi-Fi calling
com.android.telephony.imsmedia|Sound and video of calls over 4G and 5G
com.google.android.telephony|Mobile network
com.sec.phone|Mobile network on Samsung phones
com.android.bluetooth|
com.google.android.bluetooth|
com.android.bluetoothmidiservice|Music instruments over Bluetooth
com.sec.android.app.bluetoothagent|Bluetooth extras
com.android.wifi.resources|Wi-Fi settings and texts
com.google.android.wifi.resources|Wi-Fi settings and texts
com.google.android.wifi.resources.pixel|Wi-Fi settings for Pixel phones
com.samsung.android.wifi.resources|
com.samsung.android.wifi.ai|Picks the better Wi-Fi
com.samsung.android.net.wifi.wifiguider|Helps with Wi-Fi problems
com.samsung.android.server.wifi.mobilewips|Warns about unsafe Wi-Fi
com.samsung.android.networkdiagnostic|Looks for network problems
com.android.wifi.dialog|Questions about Wi-Fi
com.google.android.wifi.dialog|Questions about Wi-Fi
com.android.hotspot2.osulogin|Signs in to public Wi-Fi
com.google.android.hotspot2.osulogin|Signs in to public Wi-Fi
com.coloros.wifisecuredetect|Warns about unsafe Wi-Fi
com.oplus.wirelesssettings|Wi-Fi, Bluetooth and mobile network settings
com.coloros.wirelesssettings|Wi-Fi, Bluetooth and mobile network settings
com.coloros.simsettings|SIM card settings
com.sec.android.app.simsettingmgr|SIM card settings
com.coloros.phonenoareainquire|Shows where a number is from
com.oplus.phonenoareainquire|Shows where a number is from
com.android.networkstack|Checks that the internet works
com.google.android.networkstack|Checks that the internet works
com.samsung.android.networkstack|Checks that the internet works
com.android.networkstack.tethering|Shares your internet as a hotspot
com.google.android.networkstack.tethering|Shares your internet as a hotspot
com.android.connectivity.resources|Network settings and texts
com.google.android.connectivity.resources|Network settings and texts
com.sec.mhs.smarttethering|Shares your hotspot with your own devices
com.samsung.android.mcf.autohotspot|Shares your hotspot with your own devices
com.android.captiveportallogin|Signs in to public Wi-Fi
com.google.android.captiveportallogin|Signs in to public Wi-Fi
com.google.android.apps.carrier.carrierwifi|Your mobile provider's Wi-Fi
com.google.android.modem.pms|Looks after the modem on Pixel phones
com.google.android.wfcactivation|Turns on Wi-Fi calling
com.google.android.iwlan|Calls over Wi-Fi
com.google.pixel.iwlan|Calls over Wi-Fi
com.android.qns|Picks mobile network or Wi-Fi for calls
com.google.android.euicc|Manages your eSIMs
com.google.euiccpixel|Keeps the eSIM chip up to date
com.google.android.carrierlocation|Shares your location with your mobile provider
com.android.vpndialogs|Questions about VPN
com.android.nfc|
com.google.android.nfc|Tap to pay and NFC tags
com.samsung.android.nfc|Tap to pay and NFC tags
com.android.uwb.resources|Finds things nearby very precisely
com.google.android.uwb.resources|Finds things nearby very precisely
com.samsung.android.uwb|Finds things nearby very precisely
com.android.stk|Your provider's SIM menu
com.android.simappdialog|Questions from your SIM card
com.android.carrierconfig|Settings for each mobile provider
com.google.android.carrierconfig|Settings for each mobile provider
com.google.android.carrier|Your mobile provider's plan and data
com.google.android.carriersetup|Sets up your mobile provider
com.android.carrierdefaultapp|Signs in to your mobile provider
com.android.cellbroadcastreceiver|Emergency alerts
com.android.cellbroadcastreceiver.module|Emergency alerts
com.google.android.cellbroadcastreceiver|Emergency alerts
com.android.cellbroadcastservice|Receives emergency alerts
com.google.android.cellbroadcastservice|Receives emergency alerts
com.samsung.android.oneconnect|SmartThings: your devices at home
com.samsung.android.app.sharelive|Quick Share: sends files to phones nearby
com.coloros.oshare|Sends files to phones nearby
com.samsung.crane|Phone calls
com.samsung.android.callassistant|Help during calls
com.samsung.android.callbgprovider|Backgrounds for the call screen
com.samsung.android.smartcallprovider|Warns about spam calls
com.hiya.star|Warns about spam calls
com.sec.sve|Sound and video of calls
com.samsung.android.mdecservice|Calls and texts on your other devices
com.samsung.android.providers.contacts|Keeps your contacts
com.android.providers.contactkeys|Keeps security keys of your contacts
com.android.contactspicker|Chooses a contact for an app
com.android.calllogbackup|Backs up the call list
com.android.server.telecomui|Screens about calls
com.samsung.advp.imssettings|Settings for calls over 4G, 5G and Wi-Fi
com.sec.imslogger|Finds problems with calls over 4G and 5G
com.sec.unifiedwfc|Turns on Wi-Fi calling
com.sec.epdg|Calls over Wi-Fi
com.sec.epdgtestapp|Tests calls over Wi-Fi
com.samsung.android.simagent|Looks after your SIM cards
com.samsung.android.app.esimkeystring|Hidden eSIM menus
com.samsung.euicc|Manages your eSIMs
com.samsung.ssu|Unlocks the phone for other networks
com.android.stk2|The SIM menu of the second SIM
com.android.ons|Switches between two SIM cards
com.sec.app.RilErrorNotifier|Reports mobile network problems
com.sec.android.RilServiceModeApp|Hidden mobile network menus
com.sec.android.app.servicemodeapp|Hidden mobile network menus
com.sec.modem.settings|Records what the modem does, for support
com.sec.android.app.wlantest|Tests Wi-Fi
com.sec.android.app.uwbtest|Tests ultra-wideband
com.samsung.android.uwb.resources|Settings for ultra-wideband
com.samsung.android.nfc.resources.default|Settings for NFC
com.samsung.android.ConnectivityOverlay|Network settings
com.samsung.android.ConnectivityUxOverlay|Network settings
com.samsung.android.wcmurlsnetworkstack|Network settings
com.samsung.android.wifi.intelligence|Picks the better Wi-Fi
com.samsung.android.fast|Protects you on public Wi-Fi
com.samsung.android.wifi.h2e.resources|Wi-Fi settings
com.samsung.android.wifi.largetcpbuffer.resources|Wi-Fi settings
com.samsung.android.wifi.p2paware.resources|Wi-Fi settings
com.samsung.android.wifi.resources.lls|Wi-Fi settings
com.samsung.android.wifi.resources.wifilock|Wi-Fi settings
com.samsung.android.wifi.rsno.resources|Wi-Fi settings
com.samsung.android.wifi.saeupgradeoffload.resources|Wi-Fi settings
com.samsung.android.wifi.softap.resources|Hotspot settings
com.samsung.android.wifi.softapqc.resources|Hotspot settings
com.samsung.android.wifi.softapwpathree.resources|Hotspot settings
com.samsung.unifiedtp|Checks if your plan allows a hotspot
com.sec.automation|Tests the hotspot
com.samsung.android.aware.service|Quick Share: finds phones nearby
com.samsung.android.mdx.kit|Quick Share: connects the devices
com.google.android.mosey|Quick Share with other kinds of phones
com.samsung.android.mcfserver|Connects your Galaxy devices
com.samsung.android.mcfds|Continues an app on another Galaxy device
com.samsung.android.inputshare|One mouse and keyboard for several devices
com.samsung.android.hwresourceshare.storage|Shows files of your other Galaxy devices
com.samsung.android.mydevice|Your devices nearby
com.samsung.android.easysetup|Finds new devices nearby
com.samsung.android.beaconmanager|Finds devices nearby
com.samsung.android.service.stplatform|Helps SmartThings
com.android.apps.tag|NFC tags
com.android.se|Keeps cards for tap to pay safe
com.google.ambient.streaming|Connects your Google devices
com.android.companiondevicemanager|Connects watches and other devices
com.google.android.apps.tachyon|Google's video calls
com.google.android.projection.gearhead|Shows apps on your car's screen
com.wsomacp|Network settings sent by your provider
vendor.qti.data.txpwradmin|Limits the radio power
com.android.proxyhandler|Networks that use a proxy
com.android.pacprocessor|Networks that use a proxy
com.google.android.multipacprocessor|Networks that use a proxy
com.shannon.imsservice|Calls over 4G, 5G and Wi-Fi
com.shannon.rcsservice|Chat messages over the network
com.google.imsmedia.legacy|Sound and video of calls over 4G and 5G
com.samsung.slsi.telephony.oemril|Talks to the modem
com.samsung.slsi.telephony.oem.oemrilhookservice|Talks to the modem
com.google.android.grilservice|Talks to the modem
com.google.android.rilextension|Talks to the modem
com.samsung.slsi.telephony.satelliteservice|Messages over satellite
com.google.android.apps.stargate|Messages over satellite
com.google.android.satellite|Messages over satellite
com.google.android.apps.scone|Picks the better network
com.google.android.apps.cbrsnetworkmonitor|Watches private mobile networks
com.google.android.connectivitythermalpowermanager|Slows the network when the phone is hot
com.google.SSRestartDetector|Notices when the modem restarts
com.google.android.telecomresources|Settings for calls
com.google.android.telecomui|Screens about calls
com.google.android.tetheringentitlement|Checks if your plan allows a hotspot
com.google.android.connectivity.resources.muzel|Network settings
com.google.android.pixelnfc|Tap to pay and NFC tags
com.google.android.tag|NFC tags
com.android.uwb.resources.pixel|Settings for ultra-wideband
com.google.android.uwb.resources.pixel|Settings for ultra-wideband
com.google.euiccpixel.permissions|Permissions for eSIMs
com.google.android.apps.privacy.wildlife|Google's VPN
com.google.android.apps.carrier.log|Records network problems for your provider
com.google.android.crossdeviceaccessservice|Connects your phone and watch
com.android.omadm.service|Network settings sent by your provider
com.google.omadm.trigger|Network settings sent by your provider
com.android.sdm.plugins.connmo|Network settings sent by your provider
com.android.sdm.plugins.dcmo|Network settings sent by your provider
com.android.sdm.plugins.diagmon|Network settings sent by your provider
com.verizon.mips.services|Services of the provider Verizon
com.verizon.services|Services of the provider Verizon
com.vzw.apnlib|Services of the provider Verizon
"""

private val places: Map<String, Pair<Section, String>> by lazy {
    val out = HashMap<String, Pair<Section, String>>()
    var section = Section.OTHER
    for (line in SORTED.lines()) when {
        line.startsWith("# ") -> section = Section.valueOf(line.drop(2).trim())
        '|' in line -> out[line.substringBefore('|')] = section to line.substringAfter('|').trim()
    }
    out
}

fun sectionOf(pkg: String?): Section = places[pkg]?.first ?: Section.OTHER

/** What an app does, or null when it is not one of the apps we wrote about. */
fun about(pkg: String): String? = KNOWN_APPS[pkg] ?: places[pkg]?.second?.ifEmpty { null }

/** The apps that get their own line on the first page. Each phone has one of the list, the best one first. */
internal val HOME_SCREENS = listOf(
    "com.sec.android.app.launcher", "com.google.android.apps.nexuslauncher", "com.oppo.launcher", "com.miui.home",
    "com.hihonor.android.launcher", "com.bbk.launcher2", "com.android.launcher", "com.android.launcher3",
)
internal val CAMERAS = listOf(
    "com.sec.android.app.camera", "com.google.android.GoogleCamera", "com.oplus.camera", "com.oppo.camera", "com.hihonor.camera",
    "com.android.camera", "com.android.camera2",
)
internal val GALLERIES = listOf(
    "com.sec.android.gallery3d", "com.coloros.gallery3d", "com.miui.gallery", "com.vivo.gallery", "com.hihonor.photos",
    "com.android.gallery3d", "com.google.android.apps.photos",
)
internal val WIFI = listOf(
    "com.samsung.android.wifi.resources", "com.google.android.wifi.resources", "com.android.wifi.resources",
)
internal val BLUETOOTH = listOf("com.google.android.bluetooth", "com.android.bluetooth")
