package com.vst.whatchanged

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class VersionTest {
    @Test fun order() {
        val names = listOf("0.9", "1.0-beta1", "1.0-beta2-test1", "1.0-beta2-test2", "1.0-beta2", "1.0-beta10", "1.0", "1.0.1", "1.1-beta1", "1.1", "10.0")
        for (i in 1 until names.size) assertTrue(names[i], Version.of(names[i])!! > Version.of(names[i - 1])!!)
        assertEquals(0, Version.of("1.0")!!.compareTo(Version.of("1.0.0")!!))
    }

    @Test fun onlyOurOwnPattern() {
        for (bad in listOf("", "1", "v1.0", "1.0-beta", "1.0 beta2", "1.0-beta2<b>", "1.0\n", "99999999999.0", "1.0-rc1", "1.0.0.0")) assertNull(bad, Version.of(bad))
        // The real name has to fit, or the page can't tell anything.
        assertTrue(Version.of(BuildConfig.VERSION_NAME) != null)
        assertEquals("https://vst007.github.io/vst-what-changed/#v=1.0-beta2", updatePage("1.0-beta2"))
        assertEquals("https://vst007.github.io/vst-what-changed/", updatePage("<b>"))
    }

    @Test fun filesOfNewerVersions() {
        assertTrue(madeByNewer("1.0-beta3", "1.0-beta2"))
        // A test version was never published, so it proves nothing.
        for (other in listOf("1.0-beta2", "1.0-beta1", "1.0-beta3-test1", "9.9 get it at evil.example", "")) assertFalse(other, madeByNewer(other, "1.0-beta2"))
    }

    private val planned = LocalDate.of(2027, 1, 31)
    private fun reminder(day: Long, notified: Long? = null, shown: Long? = null, date: String = "2027-01-31") =
        Reminder(date, planned.plusDays(day), notified?.let(planned::plusDays), shown?.let(planned::plusDays))

    @Test fun oneNotification() {
        assertFalse(reminder(-1).notifyNow())
        assertTrue(reminder(0).notifyNow())
        assertFalse(reminder(7, notified = 0).notifyNow())
        assertFalse(reminder(7, shown = 0).notifyNow())
        assertFalse(reminder(400, date = "").notifyNow())
    }

    @Test fun atMostOneLineInThirtyDays() {
        assertFalse(reminder(-1).lineNow(false))
        assertTrue(reminder(0).lineNow(false))
        // With notifications on, the notification goes first, unless it never comes.
        assertFalse(reminder(3).lineNow(true))
        assertTrue(reminder(14).lineNow(true))
        assertFalse(reminder(29, notified = 0).lineNow(true))
        assertTrue(reminder(30, notified = 0).lineNow(true))
        assertTrue(reminder(30, notified = 0, shown = 30).lineNow(true))
        assertFalse(reminder(31, notified = 0, shown = 30).lineNow(true))
        assertFalse(reminder(400, date = "soon").lineNow(false))
    }
}
