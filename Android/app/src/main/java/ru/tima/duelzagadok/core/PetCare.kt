package ru.tima.duelzagadok.core

import kotlinx.serialization.Serializable

/**
 * Состояние питомца — простая «тамагочи»-механика.
 * mood (настроение) и satiety (сытость) и energy (энергия) — 0..100.
 * lastSeen — время последнего обновления, чтобы начислить упадок за время отсутствия.
 */
@Serializable
data class PetCare(
    val mood: Int = 75,
    val satiety: Int = 70,
    val energy: Int = 80,
    val lastSeen: Long = 0L
) {
    val hungry: Boolean get() = satiety < 30
    val tired: Boolean get() = energy < 25
    val sad: Boolean get() = mood < 30

    /**
     * Упадок за время отсутствия: 1 единица настроения и сытости за каждые
     * 30 минут (около 2 в час), энергия — вдвое медленнее. Не больше 60 за раз.
     * lastSeen сдвигается только на «целые» шаги, остаток не теряется.
     */
    fun decayed(now: Long = System.currentTimeMillis()): PetCare {
        if (lastSeen <= 0L) return copy(lastSeen = now)
        val stepMs = 30L * 60_000L
        val steps = ((now - lastSeen) / stepMs).coerceIn(0L, 60L).toInt()
        if (steps <= 0) return this
        return copy(
            mood = (mood - steps).coerceAtLeast(0),
            satiety = (satiety - steps).coerceAtLeast(0),
            energy = (energy - steps / 2).coerceAtLeast(0),
            lastSeen = lastSeen + steps * stepMs
        )
    }

    /**
     * Эмоция питомца по состоянию: клипы happy/sad/hungry/angry/curious/sleepy
     * (у живых моделей Vuena они есть; старые танец-питомцы просто получат idle).
     */
    fun emotion(): String = when {
        energy < 22 -> "sleepy"
        satiety < 30 -> "hungry"
        mood < 30 -> "sad"
        mood < 45 -> "curious"
        mood > 82 && satiety > 60 && energy > 50 -> "happy"
        else -> "idle"
    }

    /** Короткая строка состояния для панели в лобби. */
    fun hint(): String = when {
        hungry && sad -> "Голодный и грустный"
        hungry -> "Проголодался"
        tired -> "Хочет спать"
        sad -> "Скучает"
        mood > 85 && satiety > 85 && energy > 85 -> "Счастье!"
        else -> "Весёлый"
    }
}
