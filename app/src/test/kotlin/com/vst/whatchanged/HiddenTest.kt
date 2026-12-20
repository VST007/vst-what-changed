package com.vst.whatchanged

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** All data here is made up. */
class HiddenTest {
    private val phone = JSONObject(
        """{"probes":{"model":{"ok":true,"value":"samsung SM-X1"}},
        "apps":[{"package":"x.camera","label":"Camera","system":true},{"package":"me.own","label":"My secret app","system":false}],
        "texts":{
          "x.camera":{"strings":[["vision_ai_tip","Made with Vision AI"],["SM_VISION_AI","Vision"],["abc_vision","Library vision"],["iris","The iriscamera is off"],["count","%1${'$'}s"]]},
          "android":{"strings":[["scam_found","Warning: scam"],["config_DefaultRonAgentAllowPackages","com.anthropic.claude:me.own:x.camera"]]}},
        "resources":{"x.camera":{"layout":["vision_ai_card","main"],"bool":["visionAiReady=true"],"drawable":["${'$'}vision_ai_anim__0"],"style":["VisionAi"]}}}""",
    )
    private val all = hiddenTexts(phone)
    private fun find(words: String) = findHidden(words, all).map { app -> "${app.label}: " + (app.texts.map { it.title ?: it.text } + app.names.map { it.name }).joinToString("|") }

    @Test fun findsTextsAndNames() {
        assertEquals(listOf("Camera: Made with Vision AI|Vision|vision_ai_card|visionAiReady"), find("vision ai"))
        assertEquals(find("vision ai"), find("Vision_AI "))
        assertEquals("2 texts, 2 names", hiddenCount(findHidden("vision ai", all).single()))
    }

    @Test fun onlyFromTheStartOfAWord() {
        assertEquals(listOf("Android itself: Warning: scam"), find("scam"))
        assertEquals(listOf("Android itself: Warning: scam"), find("sca"))
        assertTrue(find("amera").isEmpty())
        // Two letters are a whole word: "vi" doesn't find "vision", but "ai" finds "AI". One letter or nothing finds nothing.
        assertEquals(2, find("ai").size)
        assertTrue(find("vi").isEmpty())
        assertTrue(find("a").isEmpty() && find("  ").isEmpty() && find("(").isEmpty())
    }

    @Test fun listsAreFoundByTheirApps() {
        for (words in listOf("claude", "agent", "anthropic")) assertEquals(listOf("Android itself: Samsung's list of AI agent apps"), find(words))
        val list = findHidden("claude", all).single().texts.single().apps
        assertEquals(listOf("Claude", null, "Camera"), list.map { it.name })
        assertTrue(find("secret").isEmpty())
    }

    @Test fun nothingToSearchIsNoError() {
        assertTrue(hiddenTexts(JSONObject()).isEmpty())
        assertTrue(hiddenTexts(JSONObject().put("texts", JSONObject().put("a.b", JSONObject().put("strings", JSONArray().put("broken"))))).isEmpty())
    }
}
