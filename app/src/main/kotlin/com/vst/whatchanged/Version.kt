package com.vst.whatchanged

import java.time.LocalDate

/** One of this app's own version names: "1.0", "1.0-beta2" or "1.0-beta2-test1". Anything else is not a version. */
class Version private constructor(private val parts: List<Int>, val isTest: Boolean) : Comparable<Version> {
    override fun compareTo(other: Version) = parts.zip(other.parts).firstOrNull { (a, b) -> a != b }?.let { (a, b) -> a.compareTo(b) } ?: 0

    companion object {
        private val PATTERN = Regex("(\\d{1,3})\\.(\\d{1,3})(?:\\.(\\d{1,3}))?(?:-beta(\\d{1,3}))?(?:-test(\\d{1,3}))?")

        fun of(name: String): Version? {
            val found = PATTERN.matchEntire(name)?.groupValues ?: return null
            // Without a beta or test number it is the finished one, which comes after all of those.
            fun number(i: Int, none: Int) = found[i].ifEmpty { null }?.toInt() ?: none
            return Version(listOf(number(1, 0), number(2, 0), number(3, 0), number(4, 1000), number(5, 1000)), found[5].isNotEmpty())
        }
    }
}

/**
 * A snapshot file can say that it was made by a newer released version. The file can come from anyone,
 * so only the pattern of our own versions counts, and nothing of it is shown.
 */
fun madeByNewer(createdBy: String, own: String): Boolean {
    val file = Version.of(createdBy)?.takeIf { !it.isTest } ?: return false
    return file > (Version.of(own) ?: return false)
}

/** Our own page about new versions. Browsers don't send the part after the # to any server. */
fun updatePage(own: String) = "https://vst007.github.io/vst-what-changed/" + if (Version.of(own) == null) "" else "#v=$own"

const val PLANNED = "A new version was planned for about now. Take a look."
const val AFTER_SYSTEM_UPDATE = "A new system is a good moment to check for a newer version of this app."

/**
 * When to say that a new version was planned. The app can't look, so it never says that there is one.
 * One notification for each installed version, and then at most one quiet line in the app every 30 days.
 */
class Reminder(planned: String, private val today: LocalDate, private val notified: LocalDate?, private val shown: LocalDate?) {
    private val date = runCatching { LocalDate.parse(planned) }.getOrNull()
    private val due = date != null && today >= date

    fun notifyNow() = due && notified == null && shown == null

    /** [canNotify] is false when the person switched the notification off: then the line is all there is. */
    fun lineNow(canNotify: Boolean): Boolean {
        if (!due) return false
        // It stays for the day on which it was first seen.
        if (shown == today) return true
        val last = listOfNotNull(notified, shown).maxOrNull()
        if (last != null) return today >= last.plusDays(30)
        // The notification comes with the weekly work, which needs a phone that charges. After two weeks don't wait for it.
        return !canNotify || today >= date!!.plusDays(14)
    }
}
