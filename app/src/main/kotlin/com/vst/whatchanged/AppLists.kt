package com.vst.whatchanged

enum class InList { STILL, NEW, REMOVED }

/** One app in a list that the phone's maker keeps inside the system. [name] is null when nobody knows it. */
class Listed(val pkg: String, val name: String?, val state: InList = InList.STILL)

private val PACKAGE = Regex("[a-z]\\w*(\\.[A-Za-z]\\w*)+")
private val BETWEEN = Regex("[:;,|\\s]+")

/** The full names of apps in a text such as "com.example.one:com.example.two:com.example.three", or null when it is no such list. */
internal fun appList(text: String, atLeast: Int = 3): List<String>? {
    if ('.' !in text) return null
    val parts = text.split(BETWEEN).filter { it.isNotEmpty() }
    val apps = parts.filter(PACKAGE::matches)
    return apps.distinct().takeIf { it.size >= atLeast && apps.size >= parts.size * 0.8 }
}

/** What some lists hold, as far as their names tell. What they are used for can't be seen. */
private val LISTS = mapOf(
    "config_DefaultRonAgentAllowPackages" to "AI agent apps",
    "config_SummaryNotificationAllowPackages" to "apps for notification summaries",
    "config_DefaultConversationAppsPackages" to "chat apps",
    "config_DefaultConversationHistoryAppsPackages" to "chat apps with history",
    "config_DefaultOngoingActivityRemoteViewAllowPackages" to "apps for ongoing activities",
    "config_defaultListenerAccessPackages" to "apps that may read notifications",
    "config_secDefaultListenerAccessPackages" to "more apps that may read notifications",
    "config_defaultDndAccessPackages" to "apps with Do Not Disturb access",
    "global_search_pkgs" to "apps in search",
)

/** "Samsung's list of AI agent apps". [model] begins with the maker. */
internal fun listTitle(name: String, model: String?): String {
    val maker = model.orEmpty().substringBefore(' ').takeIf { it.length > 1 }?.let { if (it == it.lowercase()) it.replaceFirstChar(Char::uppercase) else it }
    val own = LISTS[name]
    val what = own ?: "apps: " + words(name.removePrefix("config_").replace(Regex("_?(packages|pkgs|package_names)$", RegexOption.IGNORE_CASE), ""))
    return if (maker == null) "List of $what" else "$maker's list of $what"
}

/** Names of apps that are often in such lists. Only these and the names of system apps are shown, never that a person has an app. */
private val APP_NAMES = mapOf(
    "com.openai.chatgpt" to "ChatGPT", "com.google.android.apps.bard" to "Gemini", "com.facebook.stella" to "Meta AI", "com.anthropic.claude" to "Claude",
    "ai.x.grok" to "Grok", "com.microsoft.copilot" to "Copilot", "ai.perplexity.app.android" to "Perplexity", "ai.mainfunc.genspark" to "Genspark",
    "com.deepseek.chat" to "DeepSeek", "com.moonshot.kimichat" to "Kimi", "com.larus.nova" to "Doubao", "com.aliyun.tongyi" to "Qwen",
    "com.whatsapp" to "WhatsApp", "com.facebook.orca" to "Messenger", "com.facebook.katana" to "Facebook", "com.instagram.android" to "Instagram",
    "org.telegram.messenger" to "Telegram", "org.thoughtcrime.securesms" to "Signal", "com.kakao.talk" to "KakaoTalk", "jp.naver.line.android" to "LINE",
    "com.tencent.mm" to "WeChat", "com.viber.voip" to "Viber", "com.discord" to "Discord", "com.Slack" to "Slack", "com.snapchat.android" to "Snapchat",
    "com.microsoft.teams" to "Teams", "com.google.android.apps.messaging" to "Google Messages", "com.google.android.gm" to "Gmail",
    "com.samsung.android.bixby.agent" to "Bixby", "com.samsung.android.messaging" to "Samsung Messages",
)

/** [label] is what the phone calls it, and only for system apps. */
internal fun listedName(pkg: String, label: String?) = APP_NAMES[pkg] ?: label?.takeIf { it != pkg }

/** "Bixby, ChatGPT, Gemini, Claude and 16 more", with the names people know first. */
internal fun shortList(apps: List<Listed>): String {
    val names = apps.sortedBy { it.name == null }.map { it.name ?: it.pkg }
    return names.take(4).joinToString() + if (names.size > 4) " and ${names.size - 4} more" else ""
}
