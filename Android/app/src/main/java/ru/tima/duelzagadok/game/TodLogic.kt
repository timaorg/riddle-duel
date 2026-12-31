package ru.tima.duelzagadok.game

/** Логика «Правда или действие» (бутылочка, РП-текст). */
object TodLogic {
    /**
     * Цель бутылки: 90% на одного из двух игроков, 10% — ни на кого.
     * Возвращает 0, 1 или null.
     */
    fun pickBottleTarget(rnd: Double): Int? = when {
        rnd < 0.45 -> 0
        rnd < 0.90 -> 1
        else -> null
    }

    fun isRpMessage(text: String): Boolean {
        val raw = text.trim()
        return raw.startsWith("/me ", ignoreCase = true) ||
            Regex("^\\*[^*]+\\*$").matches(raw)
    }

    fun formatRpText(text: String): String {
        val raw = text.trim()
        return if (raw.startsWith("/me ", ignoreCase = true)) {
            "*" + raw.replace(Regex("^/me\\s+", RegexOption.IGNORE_CASE), "") + "*"
        } else raw
    }

    fun forceRpText(raw: String): String {
        return if (raw.startsWith("*") && raw.endsWith("*")) raw
        else "*" + raw.replace(Regex("^/me\\s+", RegexOption.IGNORE_CASE), "") + "*"
    }

    fun presets(choice: String): List<String> =
        if (choice == "truth") GameData.todPresetsTruth else GameData.todPresetsDare
}
