package nl.as8.vibed.supernova.core

/**
 * Saves [GameState] as plain text lines ("key=value", one "note=" line per note),
 * so it fits in SharedPreferences and survives app updates. Unknown keys are ignored.
 */
object Codec {
    fun encode(s: GameState): String = buildString {
        fun kv(k: String, v: Any?) = append(k).append('=').append(v ?: "").append('\n')
        kv("v", 1)
        kv("xp", s.xp); kv("dailyXp", s.dailyXp); kv("dailyXpDay", s.dailyXpDay); kv("dailyGoal", s.dailyGoal)
        kv("streak", s.streak); kv("bestStreak", s.bestStreak); kv("lastPracticeDay", s.lastPracticeDay)
        kv("hearts", s.hearts); kv("heartsAt", s.heartsAt)
        kv("lessonsDone", s.lessonsDone); kv("speedBest", s.speedBest)
        kv("recent", s.recent.joinToString("") { if (it) "1" else "0" })
        kv("letterLabels", s.letterLabels.name); kv("keySound", s.keySound)
        kv("rEnabled", s.reminder.enabled); kv("rHour", s.reminder.hour); kv("rMinute", s.reminder.minute)
        kv("rIgnored", s.reminder.ignoredInARow); kv("rPaused", s.reminder.pausedForIgnoring)
        kv("selectedStage", s.selectedStage)
        s.practiceNotes?.let { kv("practiceNotes", it.sorted().joinToString("|")) }
        kv("unlockedUpTo", s.unlockedUpTo); kv("sessionNo", s.sessionNo)
        s.resume?.let { r -> kv("resume", r.stageId + ";" + r.done + ";" + r.questions.joinToString("|") { it.id }) }
        for ((id, n) in s.stageLessons) kv("stage", "$id,$n")
        for ((id, n) in s.bestStars) kv("stars", "$id,$n")
        for ((id, m) in s.memory) kv("note", "$id,${m.box},${m.dueAt},${m.seen},${m.correct},${m.avgMs},${m.lastLesson}")
    }

    fun decode(text: String?): GameState {
        if (text.isNullOrBlank()) return GameState()
        val single = mutableMapOf<String, String>()
        val stages = mutableMapOf<String, Int>()
        val stars = mutableMapOf<String, Int>()
        val memory = mutableMapOf<String, NoteMemory>()
        for (line in text.lineSequence()) {
            val i = line.indexOf('=')
            if (i <= 0) continue
            val k = line.substring(0, i)
            val v = line.substring(i + 1)
            try {
                when (k) {
                    "stage" -> v.split(",").let { stages[it[0]] = it[1].toInt() }
                    "stars" -> v.split(",").let { stars[it[0]] = it[1].toInt() }
                    "note" -> v.split(",").let {
                        NoteCard.parse(it[0]) // validate
                        memory[it[0]] = NoteMemory(it[1].toInt(), it[2].toLong(), it[3].toInt(), it[4].toInt(), it[5].toInt(), it[6].toInt())
                    }
                    else -> single[k] = v
                }
            } catch (ignored: RuntimeException) {
                // A broken line is skipped; the rest still loads.
            }
        }
        val d = GameState()
        fun int(k: String, def: Int) = single[k]?.toIntOrNull() ?: def
        fun long(k: String, def: Long) = single[k]?.toLongOrNull() ?: def
        fun bool(k: String, def: Boolean) = single[k]?.toBooleanStrictOrNull() ?: def
        return GameState(
            memory = memory,
            xp = int("xp", d.xp), dailyXp = int("dailyXp", d.dailyXp), dailyXpDay = long("dailyXpDay", d.dailyXpDay),
            dailyGoal = int("dailyGoal", d.dailyGoal),
            streak = int("streak", d.streak), bestStreak = int("bestStreak", d.bestStreak),
            lastPracticeDay = long("lastPracticeDay", d.lastPracticeDay),
            hearts = int("hearts", d.hearts), heartsAt = long("heartsAt", d.heartsAt),
            lessonsDone = int("lessonsDone", d.lessonsDone), stageLessons = stages, speedBest = int("speedBest", d.speedBest),
            recent = single["recent"]?.map { it == '1' } ?: emptyList(),
            letterLabels = single["letterLabels"]?.let { runCatching { LetterLabels.valueOf(it) }.getOrNull() } ?: d.letterLabels,
            keySound = bool("keySound", d.keySound),
            reminder = ReminderState(
                enabled = bool("rEnabled", false), hour = int("rHour", 19), minute = int("rMinute", 0),
                ignoredInARow = int("rIgnored", 0), pausedForIgnoring = bool("rPaused", false),
            ),
            selectedStage = single["selectedStage"]?.ifEmpty { null },
            resume = single["resume"]?.let { v ->
                runCatching {
                    val (id, done, qs) = v.split(";")
                    Curriculum.stage(id) // validate
                    ResumeLesson(id, qs.split("|").filter { it.isNotEmpty() }.map { NoteCard.parse(it) }, done.toInt())
                }.getOrNull()
            },
            bestStars = stars,
            unlockedUpTo = int("unlockedUpTo", 0), sessionNo = int("sessionNo", int("lessonsDone", 0)),
            practiceNotes = single["practiceNotes"]?.let { v -> v.split("|").filter { it.isNotEmpty() }.toSet() }
                // Older versions saved only a clef.
                ?: single["practiceClef"]?.let { c -> Clef.entries.firstOrNull { it.code == c } }?.let { PracticeNotes.clef(it) },
        )
    }
}
