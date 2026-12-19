package com.vst.whatchanged

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** All data here is made up. */
class SearchTest {
    private val facts = Facts("samsung SM-X", "AB1A.1", "X1ZL1", "17", "9.0", "2026-12-05", "6.6.1", "2026-12-16T22:05:00+02:00", 5)
    private val phone = PhoneNow(
        facts, listOf(Detail("Security patch", "2026-12-05"), Detail("Kernel", "6.6.1-a"), Detail("GPU driver", "x V@0842.6 (GIT)")),
        listOf(
            PhoneApp("com.sec.android.app.camera", "Camera", "15.1"), PhoneApp("com.samsung.android.app.vex.scanner", "Document scan", "2.1"),
            PhoneApp("com.android.cameraextensions", "Camera Extensions", "1.0"), PhoneApp("com.sec.android.gallery3d", "Gallery", "9.9"), PhoneApp("odd.one", "odd.one", "3"),
        ),
    )
    private val report = Report(
        facts, facts,
        Comparison(
            emptyList(),
            listOf(
                Change(Group.SYSTEM, "Security patch", "2026-11-05", "2026-12-05", score = 70),
                Change(Group.APPS, "Camera", "15.0", "15.1", label = FROM_UPDATE, score = 50, pkg = "com.sec.android.app.camera"),
                Change(Group.APPS, "Gallery", "9.8", "9.9", label = MAYBE_STORE, pkg = "com.sec.android.gallery3d"),
                Change(Group.APPS, "Old camera", "1.0", null, label = FROM_UPDATE, pkg = "old.camera"),
                Change(Group.CLUES, "Settings: Tips", seen = listOf("First", "Hold the camera still"), names = listOf("a", "b"), label = CLUE, score = 9, pkg = "com.android.settings"),
                Change(Group.UNINVITED, "Maps is back", seen = listOf("It was removed"), personal = true, pkg = "maps"),
            ),
        ),
        false,
    )

    private fun lines(query: String, report: Report? = this.report) = search(query, phone, report).map { group -> "${group.title}: " + group.list.joinToString { "${it.title} ${it.side}${if (it.hot) "*" else ""}".trim() } }

    @Test fun groupsAndOrder() {
        assertEquals(
            listOf("Changed in the last update: Camera 15.1*, Old camera Removed*", "Clues: Settings: Tips", "System apps: Camera Extensions 1.0, Document scan 2.1"),
            lines("camera"),
        )
        // The text that was found is shown, not just the first one.
        assertEquals("Clue, not confirmed: “Hold the camera still”", search("camera", phone, report)[1].list[0].line)
        assertEquals(listOf("System apps: Camera 15.1, Camera Extensions 1.0, Document scan 2.1"), lines(" CAMERA ", null))
    }

    @Test fun everyWordAndEveryKindOfText() {
        assertEquals(listOf("System apps: Document scan 2.1"), lines("scan camera", null))
        assertEquals(listOf("The system: GPU driver V@0842.6"), lines("0842"))
        assertEquals(listOf("Changed in the last update: Security patch 5 Dec 2026*"), lines("security"))
        // From a store, so it isn't called a part of the update.
        assertEquals(listOf("System apps: Gallery 9.9"), lines("gallery3d"))
        assertEquals(listOf("Uninvited: Maps is back"), lines("maps"))
        assertEquals(emptyList<String>(), lines("zzz"))
        assertEquals(emptyList<String>(), lines("  "))
    }

    @Test fun whereTheyLead() {
        val (changed, _, _) = search("camera", phone, report)
        assertEquals("com.sec.android.app.camera", (changed.list[0].found as Found.App).pkg)
        // An app that is gone has no page of its own.
        assertEquals("old.camera", (changed.list[1].found as Found.Changed).change.pkg)
        assertEquals("Kernel", (search("kernel", phone, null).single().list.single().found as Found.Part).title)
        assertTrue(search("a", phone, report).sumOf { it.list.size } > 5)
    }
}
