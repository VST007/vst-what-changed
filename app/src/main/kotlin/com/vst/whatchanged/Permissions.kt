package com.vst.whatchanged

private const val ANDROID = "android.permission."

/** The words that Android itself uses when it asks. Everything else counts as technical. */
private val GROUPS = listOf(
    "Camera" to "CAMERA",
    "Microphone" to "RECORD_AUDIO",
    "Location" to "ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION ACCESS_BACKGROUND_LOCATION",
    "Contacts" to "READ_CONTACTS WRITE_CONTACTS GET_ACCOUNTS",
    "Phone" to "CALL_PHONE READ_PHONE_STATE READ_PHONE_NUMBERS ANSWER_PHONE_CALLS ACCEPT_HANDOVER USE_SIP",
    "Call logs" to "READ_CALL_LOG WRITE_CALL_LOG PROCESS_OUTGOING_CALLS",
    "SMS" to "SEND_SMS READ_SMS RECEIVE_SMS RECEIVE_MMS RECEIVE_WAP_PUSH",
    "Calendar" to "READ_CALENDAR WRITE_CALENDAR",
    "Photos and videos" to "READ_MEDIA_IMAGES READ_MEDIA_VIDEO READ_MEDIA_VISUAL_USER_SELECTED",
    "Music and audio" to "READ_MEDIA_AUDIO",
    "Files and media" to OLD_FILES,
    "Nearby devices" to "BLUETOOTH_CONNECT BLUETOOTH_SCAN BLUETOOTH_ADVERTISE NEARBY_WIFI_DEVICES UWB_RANGING",
    "Physical activity" to "ACTIVITY_RECOGNITION",
    "Body sensors" to "BODY_SENSORS BODY_SENSORS_BACKGROUND",
    "Notifications" to "POST_NOTIFICATIONS",
).flatMap { (group, names) -> names.split(' ').map { ANDROID + it to group } }.toMap(LinkedHashMap())

private const val OLD_FILES = "READ_EXTERNAL_STORAGE WRITE_EXTERNAL_STORAGE"

/** What an app may use: the groups that are switched [on], the ones it could ask for, and how many [technical] ones it has. */
class Permissions(val on: List<String> = emptyList(), val off: List<String> = emptyList(), val technical: Int = 0)

fun permissions(asked: List<String>, switchedOn: List<String>): Permissions {
    // Apps for newer phones keep asking for the old one, which does nothing there and is never switched on.
    val old = OLD_FILES.split(' ').map { ANDROID + it }.toSet()
    val on = switchedOn.mapNotNullTo(HashSet()) { GROUPS[it] }
    val known = asked.filter { it in GROUPS && !(it in old && "Files and media" !in on && asked.any { name -> name.startsWith("${ANDROID}READ_MEDIA_") }) }
    val groups = GROUPS.values.distinct().filter { group -> group in on || known.any { GROUPS[it] == group } }
    val (yes, no) = groups.partition { it in on }
    return Permissions(yes, no, asked.count { it !in GROUPS })
}
