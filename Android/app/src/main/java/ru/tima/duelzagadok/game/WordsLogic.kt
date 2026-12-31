package ru.tima.duelzagadok.game

/** Логика режима «Слова» (порт из v5_4_13.html). */
object WordsLogic {
    fun normalizeWord(w: String): String =
        w.lowercase()
            .replace('ё', 'е')
            .replace(Regex("[^a-zа-я0-9\\-\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** Требуемая первая буква: последняя значимая буква предыдущего слова. */
    fun getRequiredLetter(usedWords: List<String>): String {
        if (usedWords.isEmpty()) return ""
        val last = normalizeWord(usedWords.last())
        if (last.isEmpty()) return ""
        var idx = last.length - 1
        while (idx >= 0 && last[idx] in listOf('ь', 'ъ', 'ы', 'й', ' ')) idx--
        return if (idx >= 0) last[idx].toString() else last.last().toString()
    }

    fun isInDict(norm: String): Boolean =
        GameData.wordsDict.contains(norm) ||
            (norm.length >= 2 && Regex("^[a-zа-я\\-]+$").matches(norm))

    enum class Verdict { OK, REPEAT, WRONG_LETTER, INVALID }

    fun validate(
        raw: String,
        usedWords: List<String>
    ): Verdict {
        val norm = normalizeWord(raw)
        val alreadyUsed = usedWords.any { normalizeWord(it) == norm }
        val reqLetter = getRequiredLetter(usedWords)
        val startsOk = reqLetter.isEmpty() || (norm.isNotEmpty() && norm[0].toString() == reqLetter)
        val inDict = isInDict(norm)
        return when {
            norm.isEmpty() || !inDict -> Verdict.INVALID
            alreadyUsed -> Verdict.REPEAT
            !startsOk -> Verdict.WRONG_LETTER
            else -> Verdict.OK
        }
    }

    fun reasonText(verdict: Verdict, raw: String, usedWords: List<String>): String {
        val req = getRequiredLetter(usedWords)
        return when (verdict) {
            Verdict.REPEAT -> "Повтор слова «$raw»"
            Verdict.WRONG_LETTER -> "Неверная буква (нужна «${req.uppercase()}»)"
            Verdict.INVALID -> "Некорректное слово «$raw»"
            Verdict.OK -> ""
        }
    }
}
