package com.vst.whatchanged

/** Samsung stores One UI 8.5 as 80500. */
fun oneUiName(code: Int): String {
    val major = code / 10000
    val minor = code / 100 % 100
    val patch = code % 100
    return if (patch == 0) "$major.$minor" else "$major.$minor.$patch"
}

/** The older SEM_PLATFORM_INT is the One UI number plus 90000. */
fun oneUiFromSemPlatform(sem: Int): String = oneUiName(sem - 90000)
