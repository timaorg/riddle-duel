package ru.tima.duelzagadok.ui

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlinx.coroutines.delay

/**
 * Заставка VeXeL на чёрном фоне.
 *
 * Сценарий (мс от старта):
 *   0–700   на чёрном плавно появляются белые V, X, L с белой световой обводкой;
 *   700–1500 X плавно увеличивается и переходит с белого на красный,
 *            у X появляются красные лучи;
 *   900–2000 прямые горизонтальные лучи идут от X к V (влево) и к L (вправо),
 *            останавливаются на их уровне;
 *  2000–2500 лучи дошли — X «потух» и вернулся в белый, лучи гаснут;
 *  1900–2700 после этого проявляются белые E (VeXeL);
 *  2700–3600 буквы наполняются белым, свечение утихает, остаётся фоновое
 *            осветление; все буквы имеют белую световую обводку (туман).
 */
@Composable
fun VexelSplash(onDone: () -> Unit) {
    var elapsed by remember { mutableStateOf(0L) }

    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        while (true) {
            elapsed = System.currentTimeMillis() - start
            if (elapsed >= TOTAL_MS) break
            delay(16)
        }
        onDone()
    }

    val appear = smooth(clamp01(elapsed / 700f))
    val xGrow = smooth(clamp01((elapsed - 700f) / 800f))
    val xRed = smooth(clamp01((elapsed - 700f) / 700f))
    val rayGrow = smooth(clamp01((elapsed - 900f) / 1100f))
    val rayAlpha = smooth(clamp01((elapsed - 900f) / 300f)) * (1f - smooth(clamp01((elapsed - 2100f) / 600f)))
    // после того как лучи дошли — X гаснет обратно в белый
    val xExtinguish = smooth(clamp01((elapsed - 1950f) / 500f))
    val eAppear = smooth(clamp01((elapsed - 1900f) / 1000f))
    val fill = smooth(clamp01((elapsed - 2700f) / 900f))
    val bgLight = fill
    val glowLevel = 1f - 0.45f * fill

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDone() }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val unit = minOf(w, h) / 1000f
            val cx = w / 2f
            val cy = h / 2f

            fun vx(x: Float) = cx + (x - 500f) * unit

            val gap = 130f
            val vPos = Offset(vx(500f - gap * 2.5f), cy)
            val e1Pos = Offset(vx(500f - gap * 1.25f), cy)
            val xPos = Offset(vx(500f), cy)
            val e2Pos = Offset(vx(500f + gap * 1.25f), cy)
            val lPos = Offset(vx(500f + gap * 2.5f), cy)

            val xScale = 1f + 0.16f * xGrow
            val xColor = lerpColor(
                lerpColor(Color.White, Color(0xFFFF2B2B), xRed),
                Color.White,
                xExtinguish
            )
            val xGlowStrength = (0.9f + (0.9f * xRed * (1f - xExtinguish) + 0.25f * xExtinguish)) * glowLevel
            val fontSizePx = 205f * unit

            /** Белая световая обводка (туман) вокруг буквы. */
            fun drawGlowOutline(
                text: String,
                center: Offset,
                scale: Float,
                strength: Float,
                outlineColor: Int = 0xFFFFFFFF.toInt()
            ) {
                if (strength <= 0.01f) return
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = withAlpha(outlineColor, strength * 0.85f)
                        textSize = fontSizePx * scale
                        typeface = Typeface.DEFAULT_BOLD
                        textAlign = Paint.Align.CENTER
                        maskFilter = BlurMaskFilter(34f * unit * scale, BlurMaskFilter.Blur.OUTER)
                    }
                    val fm = Paint().apply {
                        textSize = fontSizePx * scale
                        typeface = Typeface.DEFAULT_BOLD
                    }.fontMetrics
                    native.drawText(text, center.x, center.y - (fm.ascent + fm.descent) / 2f, p)

                    // второй, более тонкий слой тумана
                    p.maskFilter = BlurMaskFilter(16f * unit * scale, BlurMaskFilter.Blur.NORMAL)
                    p.color = withAlpha(outlineColor, strength * 0.35f)
                    native.drawText(text, center.x, center.y - (fm.ascent + fm.descent) / 2f, p)
                }
            }

            fun drawLetter(
                text: String,
                center: Offset,
                coreAlpha: Float,
                scale: Float = 1f,
                color: Color = Color.White
            ) {
                if (coreAlpha <= 0.001f) return
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val fm = Paint().apply {
                        textSize = fontSizePx * scale
                        typeface = Typeface.DEFAULT_BOLD
                    }.fontMetrics
                    val baseline = center.y - (fm.ascent + fm.descent) / 2f
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = color.toArgbInt(coreAlpha)
                        textSize = fontSizePx * scale
                        typeface = Typeface.DEFAULT_BOLD
                        textAlign = Paint.Align.CENTER
                    }
                    native.drawText(text, center.x, baseline, p)
                }
            }

            // --- Фоновое осветление в финале ---
            if (bgLight > 0.001f) {
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val r = 640f * unit
                    val shader = RadialGradient(
                        cx, cy, r,
                        intArrayOf(
                            android.graphics.Color.argb((150 * bgLight).toInt(), 235, 240, 255),
                            android.graphics.Color.argb((70 * bgLight).toInt(), 200, 215, 255),
                            android.graphics.Color.argb(0, 0, 0, 0)
                        ),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    native.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader })
                }
            }

            // --- Световая обводка (туман) у всех букв ---
            drawGlowOutline("V", vPos, 1f, appear * 0.9f * glowLevel)
            drawGlowOutline("L", lPos, 1f, appear * 0.9f * glowLevel)
            drawGlowOutline("X", xPos, xScale, appear * xGlowStrength)
            val eLeftAlpha = smooth(clamp01(eAppear / 0.8f))
            val eRightAlpha = smooth(clamp01((eAppear - 0.25f) / 0.75f))
            drawGlowOutline("E", e1Pos, 1f, eLeftAlpha * 0.85f * glowLevel)
            drawGlowOutline("E", e2Pos, 1f, eRightAlpha * 0.85f * glowLevel)

            // --- Сами буквы ---
            drawLetter("V", vPos, appear)
            drawLetter("L", lPos, appear)
            drawLetter("X", xPos, appear, xScale, xColor)
            drawLetter("E", e1Pos, eLeftAlpha)
            drawLetter("E", e2Pos, eRightAlpha)

            // --- Горизонтальные лучи от X к V и L ---
            if (rayAlpha > 0.001f) {
                val halfW = 70f * unit * xScale       // половина ширины X
                val vEdge = gap * 1.25f * unit        // правый край V
                val lEdge = gap * 1.25f * unit        // левый край L
                val startLeft = xPos.x - halfW
                val startRight = xPos.x + halfW
                val endLeft = vPos.x + vEdge
                val endRight = lPos.x - lEdge

                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.argb((rayAlpha * 230f).toInt().coerceIn(0, 255), 255, 50, 50)
                        strokeWidth = 16f * unit
                        strokeCap = Paint.Cap.ROUND
                        maskFilter = BlurMaskFilter(22f * unit, BlurMaskFilter.Blur.NORMAL)
                    }
                    val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.argb((rayAlpha * 255f).toInt().coerceIn(0, 255), 255, 150, 150)
                        strokeWidth = 4f * unit
                        strokeCap = Paint.Cap.ROUND
                    }
                    val leftNow = startLeft + (endLeft - startLeft) * rayGrow
                    val rightNow = startRight + (endRight - startRight) * rayGrow
                    // левый луч
                    native.drawLine(startLeft, cy, leftNow, cy, halo)
                    native.drawLine(startLeft, cy, leftNow, cy, core)
                    // правый луч
                    native.drawLine(startRight, cy, rightNow, cy, halo)
                    native.drawLine(startRight, cy, rightNow, cy, core)
                    // мягкое пятно у кончиков лучей
                    val tip = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.argb((rayAlpha * 200f).toInt().coerceIn(0, 255), 255, 90, 90)
                        maskFilter = BlurMaskFilter(26f * unit, BlurMaskFilter.Blur.NORMAL)
                    }
                    native.drawCircle(leftNow, cy, 9f * unit, tip)
                    native.drawCircle(rightNow, cy, 9f * unit, tip)
                }
            }

            // --- Финальное белое наполнение ---
            if (fill > 0.001f) {
                val count = 5
                for (i in 1..count) {
                    val layer = i / count.toFloat()
                    drawIntoCanvas { canvas ->
                        val native = canvas.nativeCanvas
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.argb(
                                (30 * fill * (1f - layer * 0.6f)).toInt().coerceIn(0, 255),
                                255, 255, 255
                            )
                            textSize = fontSizePx
                            typeface = Typeface.DEFAULT_BOLD
                            textAlign = Paint.Align.CENTER
                            maskFilter = BlurMaskFilter((12f + 9f * layer) * unit, BlurMaskFilter.Blur.NORMAL)
                        }
                        val fm = Paint().apply {
                            textSize = fontSizePx
                            typeface = Typeface.DEFAULT_BOLD
                        }.fontMetrics
                        val offset = -(fm.ascent + fm.descent) / 2f
                        listOf(
                            "V" to vPos, "X" to xPos, "L" to lPos,
                            "E" to e1Pos, "E" to e2Pos
                        ).forEach { (t, pos) ->
                            native.drawText(t, pos.x, pos.y + offset, p)
                        }
                    }
                }
            }
        }
    }
}

private const val TOTAL_MS = 3700L

private fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)

private fun smooth(t: Float): Float = t * t * (3f - 2f * t)

private fun Color.toArgbInt(alphaMul: Float = 1f): Int =
    android.graphics.Color.argb(
        (alpha * alphaMul * 255f).toInt().coerceIn(0, 255),
        (red * 255f).toInt().coerceIn(0, 255),
        (green * 255f).toInt().coerceIn(0, 255),
        (blue * 255f).toInt().coerceIn(0, 255)
    )

private fun withAlpha(argb: Int, alpha: Float): Int =
    (argb and 0x00FFFFFF) or (android.graphics.Color.argb(
        (alpha * 255f).toInt().coerceIn(0, 255), 0, 0, 0
    ) and 0xFF000000.toInt())

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val k = clamp01(t)
    return Color(
        red = a.red + (b.red - a.red) * k,
        green = a.green + (b.green - a.green) * k,
        blue = a.blue + (b.blue - a.blue) * k,
        alpha = a.alpha + (b.alpha - a.alpha) * k
    )
}
