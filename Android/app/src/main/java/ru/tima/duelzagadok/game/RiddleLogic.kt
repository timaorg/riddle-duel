package ru.tima.duelzagadok.game

/** Логика режима «Загадки», перенесённая из v5_4_13.html. */
object RiddleLogic {
    const val MAX_ATTEMPTS = 3
    const val MAX_ROUNDS = 6

    data class PickedRiddle(val index: Int, val riddle: GameData.Riddle)

    fun normalizeAnswer(str: String): String {
        return str.lowercase()
            .replace('ё', 'е')
            .replace(Regex("[^a-zа-я0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun isCorrectAnswer(userText: String, accepted: List<String>): Boolean {
        val norm = normalizeAnswer(userText)
        if (norm.isEmpty()) return false
        val words = norm.split(" ")
        return accepted.any { ans ->
            val target = normalizeAnswer(ans)
            if (target.isEmpty()) return@any false
            if (target.contains(" ")) norm.contains(target)
            else norm == target || (target.length > 2 && words.contains(target))
        }
    }

    /** Аналог pickRiddle(level, used): возвращает загадку, не входящую в used, если возможно. */
    fun pickRiddle(level: String, used: List<Int>, rnd: Double): PickedRiddle {
        val list = GameData.riddlesByLevel[level] ?: GameData.riddlesByLevel.getValue("easy")
        val free = list.indices.filter { it !in used }
        val pool = if (free.isNotEmpty()) free else list.indices.toList()
        val idx = pool[(rnd * pool.size).toInt().coerceIn(0, pool.size - 1)]
        return PickedRiddle(idx, list[idx])
    }

    fun isCorrectAttempt(userText: String, current: GameData.Riddle): Boolean =
        isCorrectAnswer(userText, current.a)
}
