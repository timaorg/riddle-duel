package ru.tima.duelzagadok.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ru.tima.duelzagadok.R

/** Все питомцы — живые 3D-модели (GLB) со скелетом, действиями и эмоциями. */
enum class PetKind(
    val id: String,
    val title: String,
    val raw: Int,
    /** Низ модели по Y в координатах модели (ноги). */
    val footY: Float,
    /** Высота модели в координатах модели. */
    val modelHeight: Float,
    /** Модель из набора Vuena: у неё есть наряды и полный набор действий. */
    val vuena: Boolean = false
) {
    Cat("cat", "Кот", R.raw.pet_cat, 0f, 0.562f, vuena = true),
    Fox("fox", "Лиса", R.raw.pet_fox, 0f, 0.641f, vuena = true),
    Owl("owl", "Сова", R.raw.pet_owl, 0f, 0.637f, vuena = true),
    Corgi("corgi", "Корги", R.raw.pet_corgi, -4.752f, 404.373f),
    Dingo("dingo", "Динго", R.raw.pet_dingo, -0.048f, 4.098f),
    Hare("hare", "Заяц", R.raw.pet_hare, -0.048f, 5.405f),
    Hedgehog("hedgehog", "Ёжик", R.raw.pet_hedgehog, -0.048f, 4.487f),
    Koala("koala", "Коала", R.raw.pet_koala, -0.048f, 4.098f),
    Lion("lion", "Лев", R.raw.pet_lion, -0.048f, 4.154f),
    Tiger("tiger", "Тигр", R.raw.pet_tiger, -0.048f, 4.721f),
    Zebra("zebra", "Зебра", R.raw.pet_zebra, -0.048f, 4.368f),
    Ostrich("ostrich", "Страус", R.raw.pet_ostrich, -0.048f, 3.769f),
    Mole("mole", "Крот", R.raw.pet_mole, -0.048f, 3.748f),
    Beaver("beaver", "Бобр", R.raw.pet_beaver, -0.048f, 4.169f),
    Bull("bull", "Бык", R.raw.pet_bull, -0.048f, 3.748f),
    Elephant("elephant", "Слон", R.raw.pet_elephant, -0.048f, 3.748f),
    RedPanda("red_panda", "Красная панда", R.raw.pet_red_panda, -4.752f, 374.744f),
    Chihuahua("chihuahua", "Чихуахуа", R.raw.pet_chihuahua, -0.048f, 4.610f),
    Squirrel("squirrel", "Белка", R.raw.pet_squirrel, -0.048f, 4.851f),
    GlassFrog("glass_frog", "Лягушка", R.raw.pet_glass_frog, -0.055f, 3.755f),
    Penguin("penguin", "Пингвин", R.raw.pet_penguin, -0.048f, 3.748f);

    /** Все питомцы — живые, с настоящим скелетом и действиями. */
    val living: Boolean get() = true

    companion object {
        fun byId(id: String?): PetKind =
            entries.firstOrNull { it.id == id } ?: Cat
    }
}

/**
 * Один питомец на 3D-сцене.
 * x — смещение по X в долях половины ширины экрана (0 — центр, 1 — правый край),
 * scale — высота относительно базовой (1.0 ≈ 1.9 юнита).
 */
data class StagePet(
    val kind: PetKind,
    val x: Float = 0f,
    val scale: Float = 1f,
    /** Текущий клип: idle/walk/sit/sleep/eat/happy/sad/hungry/angry/curious/sleepy. */
    val anim: String = "idle",
    /** Наряд: ""/hat/cap/glasses/scarf. */
    val outfit: String = ""
)

/** Живой 3D-питомец на сцене (лобби, гардероб, комната). */
@Composable
fun HubPet(
    kind: PetKind,
    anim: String = "idle",
    outfit: String = "",
    x: Float = 0f,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        Pet3DView(
            stage = listOf(StagePet(kind, x = x, scale = 0.85f, anim = anim, outfit = outfit)),
            modifier = Modifier.fillMaxSize()
        )
    }
}
