package com.vst.whatchanged

import org.junit.Assert.assertEquals
import org.junit.Test

class OneUiTest {
    @Test fun names() {
        assertEquals("8.5", oneUiName(80500))
        assertEquals("6.1.1", oneUiName(60101))
        assertEquals("9.0", oneUiName(90000))
        assertEquals("4.1", oneUiFromSemPlatform(130100))
    }
}
