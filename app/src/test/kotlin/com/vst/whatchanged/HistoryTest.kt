package com.vst.whatchanged

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** All data here is made up. */
class HistoryTest {
    @get:Rule val folder = TemporaryFolder()

    private fun report(from: String, to: String, day: Int, title: String = "a", fromFile: Boolean = false): Report {
        fun facts(build: String) = Facts("samsung X", build, build, "17", null, "2026-12-05", "6.6.1", "2026-12-${10 + day}T10:00:00+02:00", 1)
        return Report(facts(from), facts(to), Comparison(emptyList(), listOf(Change(Group.APPS, title, "1", "2"))), fromFile)
    }

    private fun History.lines() = all().map { "${it.report.from.incremental}>${it.report.to.incremental} ${it.report.result.changes[0].title} ${it.seenAt.take(10)}" }

    @Test fun oneForEachUpdateNewestFirst() {
        val history = History(File(folder.root, "results"))
        assertTrue(history.all().isEmpty())
        history.keep(report("A", "B", 1))
        history.keep(report("B", "C", 2))
        // Scanned again later: new content, but still the day of the update.
        history.keep(report("A", "B", 9, "b"))
        history.keep(report("X", "C", 5, fromFile = true))
        history.keep(report("C", "C", 5))
        assertEquals(listOf("B>C a 2026-12-12", "A>B b 2026-12-11"), history.lines())
        history.keep(report("A", "B", 9, "c"), replace = false)
        assertEquals("A>B b 2026-12-11", history.lines()[1])
    }

    @Test fun oddNamesAndBrokenFiles() {
        val history = History(folder.root)
        history.keep(report("a/../b", "c", 1))
        history.keep(report("a?..?b", "c", 2))
        File(folder.root, "broken.json").writeText("{")
        assertEquals(2, history.all().size)
        assertEquals(3, folder.root.listFiles()!!.size)
    }

    /** Word for word what 1.0-beta1 wrote. If one of these breaks, people lose something when they update the app. */
    @Test fun filesOfTheFirstBetaStillOpen() {
        val facts = """"build":"AB1A.1","incremental":"%s","android":"17","oneUi":"9.0","patch":"2026-11-05","kernel":"6.6.1","createdAt":"2026-12-18T22:05:00.123+02:00","systemApps":1,"skin":"One UI 9.0""""
        fun facts(build: String) = """{"model":"samsung SM-X",${facts.format(build)}}"""
        val result = """{"from":${facts("X1ZK4")},"to":${facts("X1ZL1")},"fromFile":false,"warnings":[],"same":["One UI 9.0"],"noNewTexts":["Camera"],"missing":["Modem"],""" +
            """"changes":[{"group":"APPS","title":"Camera","before":"1.0","after":"1.1","seen":["New code"],"label":"Came with the update","score":50,"personal":false,"pkg":"cam","minor":false,"names":[]}]}"""
        val report = Report.from(JSONObject(result))
        assertEquals("Looks like a small update: 1 system app updated, no new features spotted.", summary(report))
        val history = History(folder.root)
        history.keep(report, replace = false)
        assertEquals(report.toJson().toString(), history.all().single().report.toJson().toString())

        val phone = """{"version":2,"facts":${facts("X1ZL1")},"details":[["Android","17"]],"apps":[["cam","Camera","1.1"]]}"""
        // Holds less than the app needs now, so it is made again from the snapshot below.
        assertNull(PhoneNow.from(JSONObject(phone)))

        val snapshot = """{"format":"vst-what-changed-snapshot","formatVersion":3,"createdAt":"2026-12-18T22:05:00+02:00","createdBy":"1.0-beta1","phoneLanguage":"en",""" +
            """"probes":{"model":{"ok":true,"value":"samsung SM-X"},"incremental":{"ok":true,"value":"X1ZK4"}},"apps":[{"package":"cam","label":"Camera","versionName":"1.0","versionCode":1,"system":true,"installed":true}],""" +
            """"texts":{},"modules":[],"flags":{},"files":[],"resources":{},"features":[]}"""
        val old = JSONObject(snapshot)
        assertEquals("X1ZK4", Facts.ofSnapshot(old).incremental)
        assertEquals(listOf("Camera 1.0"), PhoneNow.ofSnapshot(old).apps.map { "${it.label} ${it.version}" })
        assertEquals("X1ZK4", Facts.ofSnapshot(withoutPersonal(old)).incremental)
        assertTrue(Comparer(old, old).compare().changes.isEmpty())
    }

    @Test fun theNewestSnapshotsStay() {
        val files = (1..7).map { i -> folder.newFile("$i.json").apply { setLastModified(1_000_000L * i) } }
        assertEquals(listOf("3.json", "2.json", "1.json"), tooOld(files).map { it.name })
        assertTrue(tooOld(files.take(2)).isEmpty())
    }

    @Test fun namesOfSavedFiles() {
        assertEquals("vst-snapshot-Galaxy-S25-Plus-ZL1-2026-12-19", snapshotName("Galaxy S25+", "ZL1", "2026-12-19T10:00:00+02:00"))
        assertEquals("vst-snapshot-X-AB1A-261120-001", snapshotName("X", "AB1A.261120.001", ""))
    }
}
