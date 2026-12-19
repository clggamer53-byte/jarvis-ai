package com.jarvis.ai.domain.engine

import com.jarvis.ai.domain.tools.JarvisTool
import org.json.JSONObject

/**
 * Offline mini-brain of JARVIS. Works with no internet and no AI key.
 *
 * It understands fixed phone commands in Hindi, English and Hinglish: time,
 * date, battery, torch, volume, open app / website, camera, settings, alarms,
 * timers, reminders and memory. For real questions it returns null, so the
 * online AI brain answers those.
 */
class LocalBrain(tools: List<JarvisTool>) {

    private val byName = tools.associateBy { it.name }

    /** Returns a spoken reply, or null when this needs the online AI brain. */
    suspend fun respond(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val lower = text.lowercase()
        val words = lower.replace(Regex("[^a-z0-9\\u0900-\\u097F\\s]"), " ").split(Regex("\\s+")).filter { it.isNotBlank() }
        val hasAny: (Array<String>) -> Boolean = { keys -> keys.any { lower.contains(it) } }

        suspend fun run(name: String, args: JSONObject = JSONObject()): String? {
            val tool = byName[name] ?: return null
            if (tool.risky) return null
            return try {
                tool.execute(args)
            } catch (e: Exception) {
                "ERROR: ${e.message ?: "failed"}"
            }
        }

        fun tidy(out: String): String = when {
            out.startsWith("ERROR:") -> "Sir, ${out.removePrefix("ERROR:").trim()}"
            out.startsWith("PERMISSION_NEEDED:") -> "Sir, iske liye permission chahiye. Popup me Allow dabayein, phir dobara bolein."
            else -> out
        }

        // ---------- Small talk ----------
        val greetings = setOf("hi", "hello", "hey", "namaste", "namaskar", "salam", "ram", "hii", "hlo")
        if (words.isNotEmpty() && words.size <= 4 && words.any { it in greetings }) {
            return "Namaste Sir! Main JARVIS hoon, aapka personal assistant. Bataiye, kya karna hai?"
        }
        if (hasAny(arrayOf("tum kaun", "who are you", "tumhara naam", "your name", "kaun ho"))) {
            return "Main JARVIS hoon, Sir. Aapka apna personal AI assistant."
        }
        if (hasAny(arrayOf("kya kar sakte", "what can you do", "kya kya kar", "madad", "help"))) {
            return "Main apps aur websites khol sakta hoon, time aur battery bata sakta hoon, torch aur volume control kar sakta hoon, alarm, timer aur reminder laga sakta hoon, aur aapki baatein yaad rakh sakta hoon. Internet wale sawalon ke liye Settings me AI connection on karein."
        }
        if (hasAny(arrayOf("thank you", "thanks", "shukriya", "dhanyavad", "dhanyawad"))) {
            return "Koi baat nahi, Sir."
        }
        if (hasAny(arrayOf("good night", "goodnight", "bye", "alvida", "so raha"))) {
            return "Theek hai Sir. Main yahin hoon jab zaroorat ho."
        }
        if (hasAny(arrayOf("kya haal", "kaise ho", "how are you"))) {
            return "Main bilkul theek hoon, Sir. Aap bataiye."
        }

        // ---------- Alarm / timer / reminder ----------
        if (hasAny(arrayOf("alarm", "uthana", "uthao"))) {
            val m = Regex("""(\d{1,2})(?::(\d{2}))?\s*(am|pm|baje|bje|o'clock)?""").find(lower)
            if (m != null) {
                var hour = m.groupValues[1].toIntOrNull() ?: -1
                val minute = m.groupValues[2].toIntOrNull() ?: 0
                val ampm = m.groupValues[3]
                if (hour in 0..23 && minute in 0..59) {
                    if ((ampm == "pm") && hour < 12) hour += 12
                    if ((ampm == "am") && hour == 12) hour = 0
                    val label = if (hasAny(arrayOf("subah", "morning"))) "Morning alarm" else "JARVIS alarm"
                    run("set_alarm", JSONObject().put("hour", hour).put("minute", minute).put("label", label))?.let { return tidy(it) }
                }
            }
        }
        if (hasAny(arrayOf("timer", "countdown"))) {
            val m = Regex("""(\d+)\s*(second|sec|minute|min|ghante|ghanta|hour)""").find(lower)
            if (m != null) {
                val n = m.groupValues[1].toIntOrNull() ?: 0
                val unit = m.groupValues[2]
                val seconds = if (unit.startsWith("s")) n else if (unit.startsWith("h") || unit.startsWith("gh")) n * 3600 else n * 60
                if (seconds > 0) run("set_timer", JSONObject().put("seconds", seconds))?.let { return tidy(it) }
            }
        }
        if (hasAny(arrayOf("reminder", "remind", "yaad dila", "yaad dilana"))) {
            val m = Regex("""(\d+)\s*(second|sec|minute|min|ghante|ghanta|hour)""").find(lower)
            if (m != null) {
                val n = m.groupValues[1].toIntOrNull() ?: 0
                val unit = m.groupValues[2]
                val minutes = if (unit.startsWith("s")) 1 else if (unit.startsWith("h") || unit.startsWith("gh")) n * 60 else n
                val about = text.replace(Regex("""(?i)(yaad dilana|yaad dila|remind me|reminder|set|lagao|laga do|me|mein|after|baad|baad me|please)"""), " ")
                    .replace(Regex("""\d+\s*(second|sec|minute|min|ghante|ghanta|hour)s?""", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("""\s+"""), " ").trim()
                if (minutes >= 1) {
                    run("create_reminder", JSONObject().put("text", about.ifBlank { "Reminder" }).put("in_minutes", minutes))
                        ?.let { return tidy(it) }
                }
            }
        }

        // ---------- Time / date ----------
        if (hasAny(arrayOf("time kya", "kya time", "what time", "samay", "waqt", "kitne baje", "baje hain", "baje hai", "time batao", "time bata"))) {
            run("get_datetime")?.let { return tidy(it) }
        }
        if (hasAny(arrayOf("date", "tareekh", "tarikh", "aaj ka din", "aaj kya din", "aaj kon sa din", "today's date", "aaj ki"))) {
            run("get_datetime")?.let { return tidy(it) }
        }

        // ---------- Battery ----------
        if (hasAny(arrayOf("battery", "charge kitna", "charging"))) {
            run("battery_status")?.let { return tidy(it) }
        }

        // ---------- Torch ----------
        if (hasAny(arrayOf("torch", "flashlight", "batti"))) {
            val on = !hasAny(arrayOf("off", "band", "bujha", "bujha do"))
            run("torch", JSONObject().put("on", on))?.let { return tidy(it) }
        }

        // ---------- Volume ----------
        if (hasAny(arrayOf("volume", "awaaz", "aawaz", "sound"))) {
            val num = Regex("""(?:volume|awaaz|aawaz|sound)\D{0,12}(\d{1,3})""").find(lower)?.groupValues?.get(1)?.toIntOrNull()
            val percent = when {
                num != null -> num
                hasAny(arrayOf("full", "poora", "pura", "max")) -> 100
                hasAny(arrayOf("mute", "silent", "band")) -> 0
                else -> null
            }
            if (percent != null) {
                run("set_volume", JSONObject().put("percent", percent.coerceIn(0, 100)))?.let { return tidy(it) }
            }
        }

        // ---------- Camera / settings ----------
        if (hasAny(arrayOf("camera", "selfie", "photo kheencho", "photo khinch"))) {
            run("open_camera")?.let { return tidy(it) }
        }
        if (hasAny(arrayOf("wifi", "wi-fi"))) {
            run("open_settings", JSONObject().put("panel", "wifi"))?.let { return tidy(it) }
        }
        if (lower.contains("bluetooth")) {
            run("open_settings", JSONObject().put("panel", "bluetooth"))?.let { return tidy(it) }
        }
        if (hasAny(arrayOf("location", "gps"))) {
            run("open_settings", JSONObject().put("panel", "location"))?.let { return tidy(it) }
        }

        // ---------- Open app or website ----------
        val openVerb = hasAny(arrayOf("khol do", "kholo", "open karo", "chalu karo", "chalao", "launch")) ||
            words.any { it == "open" || it == "khol" }
        if (openVerb) {
            var target = lower
            for (verb in listOf(
                "please", "zara", "kripya", "khol do", "kholo", "khol", "open karo", "open", "chalao",
                "chalu karo", "launch", "start", "kar do", "karo", "do", "application", "app", "mera", "mere",
                "liye", "ka", "ki", "ke", "ko",
            )) {
                target = target.replace(Regex("\\b" + Regex.escape(verb) + "\\b"), " ")
            }
            target = target.replace(Regex("\\s+"), " ").trim()
            if (target.isNotEmpty()) {
                val siteLike = target.contains(".") || target.contains("http") || hasAny(arrayOf("website", "site"))
                if (siteLike) {
                    val clean = target.replace("website", "").replace("site", "").trim()
                    run("open_website", JSONObject().put("url", clean))?.let { return tidy(it) }
                }
                val appOut = run("open_app", JSONObject().put("app_name", target))
                if (appOut != null && !appOut.startsWith("ERROR:")) return tidy(appOut)
                if (!target.contains(" ")) {
                    val webOut = run("open_website", JSONObject().put("url", "https://www.$target.com"))
                    if (webOut != null && !webOut.startsWith("ERROR:")) return tidy(webOut)
                }
                if (appOut != null) return tidy(appOut)
            }
        }

        // ---------- Memory ----------
        val remember = Regex(
            """(?:yaad rakho|yaad rakh lo|yaad rakh|remember that|remember|note kar lo|note karo)\s*[:,-]?\s*(.+)""",
            RegexOption.IGNORE_CASE,
        ).find(text)
        if (remember != null) {
            val fact = remember.groupValues[1].trim().trimEnd('.', '!')
            if (fact.length >= 2) {
                run("remember_fact", JSONObject().put("fact", fact))?.let { return tidy(it) }
            }
        }
        if (hasAny(arrayOf("kya yaad", "what do you remember", "meri memory", "memory me kya", "mere baare me", "mere bare me", "about me", "yaad kya hai"))) {
            run("recall_memory")?.let { return tidy(it) }
        }

        return null
    }
}
