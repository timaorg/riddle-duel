package ru.tima.duelzagadok.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.sin

enum class PetKind(val title: String) {
    Panda("Панда"),
    Cat("Кот"),
    Fox("Лис"),
    Robot("Робот")
}

/**
 * Танцующий питомец.
 * Панда — ассет (res/drawable-nodpi/panda.png) с танцевальной анимацией:
 * пружинящее покачивание вверх-вниз, лёгкий наклон корпуса, «дыхание» и
 * плавающие нотки/звёздочки. Кот/Лис/Робот остаются процедурными.
 */
@Composable
fun HubPet(kind: PetKind, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "pet")
    val beat by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(620, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beat"
    )

    if (kind == PetKind.Panda) {
        val bounce = (sin(beat * 2 * PI).toFloat() + 1f) / 2f     // 0..1 плавный прыжок
        val sway = sin(beat * 2 * PI).toFloat()                    // -1..1 наклон

        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            // Светящиеся нотки/звёзды вокруг танцующей панды
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val u = minOf(size.width, size.height) / 1000f
                drawMusicNote(
                    pos = Offset(cx - 320f * u + sin(beat * 2 * PI).toFloat() * 18f * u, cy - 120f * u - 70f * u * bounce),
                    u = u, alpha = 0.85f, color = Color(0xFFFFD166)
                )
                drawMusicNote(
                    pos = Offset(cx + 320f * u - sin(beat * 2 * PI).toFloat() * 18f * u, cy - 60f * u - 90f * u * bounce),
                    u = u, alpha = 0.7f, color = Color(0xFFFF9AC4)
                )
                drawSparkle(pos = Offset(cx + 280f * u, cy - 250f * u - 30f * u * bounce), r = 16f * u, alpha = 0.9f)
                drawSparkle(pos = Offset(cx - 290f * u, cy - 40f * u), r = 11f * u, alpha = 0.6f)
                drawSparkle(pos = Offset(cx + 340f * u, cy + 60f * u), r = 9f * u, alpha = 0.5f)
                // тень на полу под пандой
                drawOval(
                    color = Color(0x66000000),
                    topLeft = Offset(cx - 210f * u, cy + 300f * u),
                    size = Size(420f * u - 70f * u * bounce, 62f * u)
                )
            }
            Image(
                painter = painterResource(id = ru.tima.duelzagadok.R.drawable.panda),
                contentDescription = "Панда",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize(0.86f)
                    .graphicsLayer {
                        translationY = 26f * (bounce - 0.5f) * 2f * 0.5f
                        rotationZ = sway * 4.5f
                        scaleX = 1f + 0.03f * sway
                        scaleY = 1f - 0.02f * sway
                    }
            )
        }
        return
    }

    val t = beat
    val bounce = (sin(t * 2 * PI).toFloat() + 1f) / 2f
    val sway = sin(t * 2 * PI).toFloat()
    val armL = sin(t * 2 * PI + 0.6).toFloat()
    val armR = sin(t * 2 * PI + 2.2).toFloat()
    val tail = sin(t * 2 * PI + 1.1).toFloat()

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val u = minOf(size.width, size.height) / 1000f

        drawOval(
            color = Color(0x55000000),
            topLeft = Offset(cx - 190f * u, cy + 320f * u),
            size = Size(380f * u - 60f * u * bounce, 60f * u)
        )
        drawMusicNote(
            pos = Offset(cx - 250f * u + sin(t * 2 * PI).toFloat() * 18f * u, cy - 180f * u - 60f * u * bounce),
            u = u, alpha = 0.85f, color = Color(0xFFFFD166)
        )
        drawMusicNote(
            pos = Offset(cx + 250f * u - sin(t * 2 * PI).toFloat() * 18f * u, cy - 120f * u - 80f * u * bounce),
            u = u, alpha = 0.7f, color = Color(0xFFFF9AC4)
        )
        drawSparkle(pos = Offset(cx + 210f * u, cy - 260f * u - 30f * u * bounce), r = 16f * u, alpha = 0.9f)
        drawSparkle(pos = Offset(cx - 230f * u, cy - 40f * u), r = 11f * u, alpha = 0.6f)
        drawSparkle(pos = Offset(cx + 300f * u, cy + 60f * u), r = 9f * u, alpha = 0.5f)

        val lift = -34f * u * bounce
        val pivotX = cx
        val pivotY = cy + 210f * u

        rotate(degrees = sway * 4.5f, pivot = Offset(pivotX, pivotY)) {
            when (kind) {
                PetKind.Panda -> Unit
                PetKind.Cat -> drawCat(cx, cy + lift, u, armL, armR, tail, bounce)
                PetKind.Fox -> drawFox(cx, cy + lift, u, armL, armR, tail, bounce)
                PetKind.Robot -> drawRobot(cx, cy + lift, u, armL, armR, bounce)
            }
        }
    }
}

// ===== Персонажи =====

private fun DrawScope.drawCat(cx: Float, cy: Float, u: Float, armL: Float, armR: Float, tail: Float, bounce: Float) {
    val fur = Color(0xFFF2B66D)
    val furDark = Color(0xFFD18A3C)
    val cream = Color(0xFFFFF4E0)
    val dark = Color(0xFF2A2018)

    // хвост
    rotate(degrees = -25f + tail * 20f, pivot = Offset(cx + 100f * u, cy + 140f * u)) {
        drawRoundRect(
            color = furDark,
            topLeft = Offset(cx + 90f * u, cy + 60f * u),
            size = Size(42f * u, 170f * u),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(21f * u, 21f * u)
        )
    }
    drawOval(fur, Offset(cx - 110f * u, cy + 140f * u), Size(100f * u, 80f * u))
    drawOval(fur, Offset(cx + 10f * u, cy + 140f * u), Size(100f * u, 80f * u))
    drawOval(fur, Offset(cx - 120f * u, cy - 10f * u), Size(240f * u, 230f * u))
    drawOval(cream, Offset(cx - 70f * u, cy + 50f * u), Size(140f * u, 150f * u))

    val lAngle = -35f + armL * 16f
    rotate(degrees = lAngle, pivot = Offset(cx - 100f * u, cy + 20f * u)) {
        drawOval(furDark, Offset(cx - 180f * u, cy - 40f * u), Size(100f * u, 60f * u))
    }
    val rAngle = 35f - armR * 16f
    rotate(degrees = rAngle, pivot = Offset(cx + 100f * u, cy + 20f * u)) {
        drawOval(furDark, Offset(cx + 80f * u, cy - 40f * u), Size(100f * u, 60f * u))
    }

    val headY = cy - 140f * u
    // уши
    val earL = Path().apply {
        moveTo(cx - 170f * u, headY - 40f * u); lineTo(cx - 120f * u, headY - 150f * u); lineTo(cx - 40f * u, headY - 100f * u); close()
    }
    val earR = Path().apply {
        moveTo(cx + 170f * u, headY - 40f * u); lineTo(cx + 120f * u, headY - 150f * u); lineTo(cx + 40f * u, headY - 100f * u); close()
    }
    drawPath(earL, fur); drawPath(earR, fur)
    drawPath(earL, Color(0xFFFFB8C8), style = Stroke(width = 10f * u))
    drawCircle(fur, 150f * u, Offset(cx, headY))
    drawOval(cream, Offset(cx - 90f * u, headY), Size(180f * u, 130f * u))

    // глаза
    drawOval(dark, Offset(cx - 96f * u, headY - 50f * u), Size(50f * u, 60f * u))
    drawOval(dark, Offset(cx + 46f * u, headY - 50f * u), Size(50f * u, 60f * u))
    drawCircle(Color.White, 10f * u, Offset(cx - 82f * u, headY - 30f * u))
    drawCircle(Color.White, 10f * u, Offset(cx + 60f * u, headY - 30f * u))
    // нос
    val nose = Path().apply {
        moveTo(cx - 16f * u, headY + 30f * u); lineTo(cx + 16f * u, headY + 30f * u); lineTo(cx, headY + 50f * u); close()
    }
    drawPath(nose, Color(0xFFFF8FA8))
    // усы
    for (i in 0..1) {
        val off = i * 16f * u
        drawLine(dark, Offset(cx - 70f * u, headY + 60f * u + off), Offset(cx - 150f * u, headY + 50f * u + off * 2), strokeWidth = 4f * u)
        drawLine(dark, Offset(cx + 70f * u, headY + 60f * u + off), Offset(cx + 150f * u, headY + 50f * u + off * 2), strokeWidth = 4f * u)
    }
}

private fun DrawScope.drawFox(cx: Float, cy: Float, u: Float, armL: Float, armR: Float, tail: Float, bounce: Float) {
    val fur = Color(0xFFE8743B)
    val furDark = Color(0xFFB8511F)
    val cream = Color(0xFFFFF1DE)
    val dark = Color(0xFF2A1A12)

    // хвост
    rotate(degrees = -30f + tail * 22f, pivot = Offset(cx + 100f * u, cy + 120f * u)) {
        drawOval(fur, Offset(cx + 100f * u, cy + 30f * u), Size(150f * u, 80f * u))
        drawOval(cream, Offset(cx + 200f * u, cy + 24f * u), Size(70f * u, 70f * u))
    }
    drawOval(furDark, Offset(cx - 110f * u, cy + 150f * u), Size(100f * u, 76f * u))
    drawOval(furDark, Offset(cx + 10f * u, cy + 150f * u), Size(100f * u, 76f * u))
    drawOval(fur, Offset(cx - 110f * u, cy - 10f * u), Size(220f * u, 220f * u))
    drawOval(cream, Offset(cx - 60f * u, cy + 50f * u), Size(120f * u, 140f * u))

    val lAngle = -40f + armL * 16f
    rotate(degrees = lAngle, pivot = Offset(cx - 95f * u, cy + 20f * u)) {
        drawOval(furDark, Offset(cx - 170f * u, cy - 40f * u), Size(95f * u, 58f * u))
    }
    val rAngle = 40f - armR * 16f
    rotate(degrees = rAngle, pivot = Offset(cx + 95f * u, cy + 20f * u)) {
        drawOval(furDark, Offset(cx + 75f * u, cy - 40f * u), Size(95f * u, 58f * u))
    }

    val headY = cy - 140f * u
    val earL = Path().apply {
        moveTo(cx - 180f * u, headY - 20f * u); lineTo(cx - 140f * u, headY - 170f * u); lineTo(cx - 40f * u, headY - 90f * u); close()
    }
    val earR = Path().apply {
        moveTo(cx + 180f * u, headY - 20f * u); lineTo(cx + 140f * u, headY - 170f * u); lineTo(cx + 40f * u, headY - 90f * u); close()
    }
    drawPath(earL, furDark); drawPath(earR, furDark)
    drawCircle(fur, 150f * u, Offset(cx, headY))
    // мордочка
    drawOval(cream, Offset(cx - 110f * u, headY + 10f * u), Size(220f * u, 150f * u))

    drawOval(dark, Offset(cx - 100f * u, headY - 50f * u), Size(46f * u, 56f * u))
    drawOval(dark, Offset(cx + 54f * u, headY - 50f * u), Size(46f * u, 56f * u))
    drawCircle(Color.White, 9f * u, Offset(cx - 86f * u, headY - 32f * u))
    drawCircle(Color.White, 9f * u, Offset(cx + 68f * u, headY - 32f * u))
    val nose = Path().apply {
        moveTo(cx - 16f * u, headY + 30f * u); lineTo(cx + 16f * u, headY + 30f * u); lineTo(cx, headY + 52f * u); close()
    }
    drawPath(nose, dark)
}

private fun DrawScope.drawRobot(cx: Float, cy: Float, u: Float, armL: Float, armR: Float, bounce: Float) {
    val body = Color(0xFF8FA9E8)
    val bodyDark = Color(0xFF4E6CC0)
    val light = Color(0xFFEAF1FF)
    val glow = Color(0xFF5FE0FF)

    drawRoundRect(bodyDark, Offset(cx - 90f * u, cy + 160f * u), Size(70f * u, 70f * u), androidx.compose.ui.geometry.CornerRadius(16f * u, 16f * u))
    drawRoundRect(bodyDark, Offset(cx + 20f * u, cy + 160f * u), Size(70f * u, 70f * u), androidx.compose.ui.geometry.CornerRadius(16f * u, 16f * u))

    drawRoundRect(body, Offset(cx - 110f * u, cy - 10f * u), Size(220f * u, 200f * u), androidx.compose.ui.geometry.CornerRadius(40f * u, 40f * u))
    drawRoundRect(light, Offset(cx - 60f * u, cy + 40f * u), Size(120f * u, 90f * u), androidx.compose.ui.geometry.CornerRadius(20f * u, 20f * u))
    // индикатор
    drawCircle(glow, 16f * u, Offset(cx, cy + 85f * u))

    val lAngle = -35f + armL * 18f
    rotate(degrees = lAngle, pivot = Offset(cx - 100f * u, cy + 20f * u)) {
        drawRoundRect(bodyDark, Offset(cx - 185f * u, cy - 30f * u), Size(90f * u, 54f * u), androidx.compose.ui.geometry.CornerRadius(16f * u, 16f * u))
        drawCircle(glow, 20f * u, Offset(cx - 190f * u, cy - 4f * u))
    }
    val rAngle = 35f - armR * 18f
    rotate(degrees = rAngle, pivot = Offset(cx + 100f * u, cy + 20f * u)) {
        drawRoundRect(bodyDark, Offset(cx + 95f * u, cy - 30f * u), Size(90f * u, 54f * u), androidx.compose.ui.geometry.CornerRadius(16f * u, 16f * u))
        drawCircle(glow, 20f * u, Offset(cx + 190f * u, cy - 4f * u))
    }

    // голова
    val headY = cy - 130f * u
    drawLine(bodyDark, Offset(cx, headY - 70f * u), Offset(cx, headY - 140f * u), strokeWidth = 8f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    drawCircle(glow, 18f * u, Offset(cx, headY - 146f * u))
    drawRoundRect(body, Offset(cx - 130f * u, headY - 80f * u), Size(260f * u, 170f * u), androidx.compose.ui.geometry.CornerRadius(34f * u, 34f * u))
    drawRoundRect(Color(0xFF101728), Offset(cx - 100f * u, headY - 50f * u), Size(200f * u, 110f * u), androidx.compose.ui.geometry.CornerRadius(24f * u, 24f * u))
    // глаза-диоды
    drawCircle(glow, 20f * u, Offset(cx - 48f * u, headY + 6f * u))
    drawCircle(glow, 20f * u, Offset(cx + 48f * u, headY + 6f * u))
    val smile = Path().apply {
        moveTo(cx - 40f * u, headY + 48f * u)
        quadraticBezierTo(cx, headY + 76f * u, cx + 40f * u, headY + 48f * u)
    }
    drawPath(smile, glow, style = Stroke(width = 7f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round))
}

// ===== Декор =====

private fun DrawScope.drawMusicNote(pos: Offset, u: Float, alpha: Float, color: Color) {
    val c = color.copy(alpha = alpha)
    drawOval(c, Offset(pos.x - 22f * u, pos.y + 14f * u), Size(30f * u, 22f * u))
    drawLine(c, Offset(pos.x + 6f * u, pos.y + 22f * u), Offset(pos.x + 6f * u, pos.y - 40f * u), strokeWidth = 7f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    val flag = Path().apply {
        moveTo(pos.x + 6f * u, pos.y - 40f * u)
        quadraticBezierTo(pos.x + 40f * u, pos.y - 26f * u, pos.x + 30f * u, pos.y + 2f * u)
    }
    drawPath(flag, c, style = Stroke(width = 7f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round))
}

private fun DrawScope.drawSparkle(pos: Offset, r: Float, alpha: Float) {
    val c = Color(0xFFFFFFFF).copy(alpha = alpha)
    val path = Path().apply {
        moveTo(pos.x, pos.y - r)
        quadraticBezierTo(pos.x + r * 0.18f, pos.y - r * 0.18f, pos.x + r, pos.y)
        quadraticBezierTo(pos.x + r * 0.18f, pos.y + r * 0.18f, pos.x, pos.y + r)
        quadraticBezierTo(pos.x - r * 0.18f, pos.y + r * 0.18f, pos.x - r, pos.y)
        quadraticBezierTo(pos.x - r * 0.18f, pos.y - r * 0.18f, pos.x, pos.y - r)
        close()
    }
    drawPath(path, c)
}
