package ru.tima.duelzagadok.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ru.tima.duelzagadok.R

/** Все питомцы — настоящие 3D-модели (GLB) с анимациями танца и реакции. */
enum class PetKind(
    val id: String,
    val title: String,
    val raw: Int,
    /** Низ модели по Y в координатах модели (ноги). */
    val footY: Float,
    /** Высота модели в координатах модели. */
    val modelHeight: Float
) {
    Panda("panda", "Панда", R.raw.panda_dance, 0f, 1.96f),
    Zebra("zebra", "Зебра", R.raw.pet_zebra, -1f, 2.0f),
    Wolf("wolf", "Волк", R.raw.pet_wolf, -1f, 2.0f),
    SmallLion("small_lion", "Львёнок", R.raw.pet_small_lion, -1f, 2.0f),
    Raccoon("raccoon", "Енот", R.raw.pet_raccoon, -1f, 2.0f),
    Ostrich("ostrich", "Страус", R.raw.pet_ostrich, -1f, 2.0f),
    Mole("mole", "Крот", R.raw.pet_mole, -1f, 2.0f),
    Lion("lion", "Лев", R.raw.pet_lion, -1f, 2.0f),
    Kangaroo("kangaroo", "Кенгуру", R.raw.pet_kangaroo, -1f, 2.0f),
    Giraffe("giraffe", "Жираф", R.raw.pet_giraffe, -1f, 2.0f),
    Donkey("donkey", "Осёл", R.raw.pet_donkey, -1f, 2.0f),
    Dog("dog", "Собака", R.raw.pet_dog, -1f, 2.0f),
    Chameleon("chameleon", "Хамелеон", R.raw.pet_chameleon, -1f, 2.0f),
    Bull("bull", "Бык", R.raw.pet_bull, -1f, 2.0f),
    Beaver("beaver", "Бобр", R.raw.pet_beaver, -1f, 2.0f),
    Bear("bear", "Медведь", R.raw.pet_bear, -1f, 2.0f),
    Cat("cat", "Кот", R.raw.pet_cat, 0f, 0.562f),
    Fox("fox", "Лиса", R.raw.pet_fox, 0f, 0.641f),
    Owl("owl", "Сова", R.raw.pet_owl, 0f, 0.637f);

    /** Живой питомец с настоящим скелетом (Vuena): у него есть действия, а не только танец. */
    val living: Boolean get() = this == Cat || this == Fox || this == Owl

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
    /** Анимация покоя: idle/dance/waltz/lezginka/somersault/sleep. */
    val anim: String = "idle",
    /** Наряд: ""/hat/cap/glasses/scarf. */
    val outfit: String = ""
)

/** Танцующий 3D-питомец в главном меню. */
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
