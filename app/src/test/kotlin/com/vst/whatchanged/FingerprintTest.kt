package com.vst.whatchanged

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FingerprintTest {
    @get:Rule val folder = TemporaryFolder()

    private fun apk(vararg parts: Pair<String, String>): File = folder.newFile().also { file ->
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((name, content) in parts) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
    }

    private val base = arrayOf("classes.dex" to "a", "res/x.xml" to "b", "AndroidManifest.xml" to "c", "META-INF/S.RSA" to "d")

    @Test fun orderAndSignatureDoNotMatter() {
        val one = fingerprint(listOf(apk(*base)))
        val two = fingerprint(listOf(apk("META-INF/S.RSA" to "other", base[2], base[1], base[0])))
        assertEquals(listOf(one.code, one.resources, one.manifest), listOf(two.code, two.resources, two.manifest))
    }

    @Test fun codeAndResourcesAreSeparate() {
        val one = fingerprint(listOf(apk(*base)))
        val code = fingerprint(listOf(apk("classes.dex" to "A", base[1], base[2])))
        assertNotEquals(one.code, code.code)
        assertEquals(one.resources, code.resources)
        assertEquals(one.manifest, code.manifest)
        val resources = fingerprint(listOf(apk(base[0], "res/x.xml" to "B", base[2])))
        assertEquals(one.code, resources.code)
        assertNotEquals(one.resources, resources.resources)
    }

    @Test fun textHashes() {
        val texts = listOf("title" to "Camera", "ok" to "Готово")
        assertEquals(hashTexts(texts), hashTexts(texts.reversed()))
        assertNotEquals(hashTexts(texts), hashTexts(listOf("title" to "Camera", "ok" to "Done")))
        assertEquals(16, Base64.getDecoder().decode(hashTexts(texts)).size)
        assertEquals("", hashTexts(emptyList()))
    }
}
