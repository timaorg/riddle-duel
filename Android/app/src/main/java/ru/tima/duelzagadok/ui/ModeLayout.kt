package ru.tima.duelzagadok.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Компактный каркас экрана режима.
 *
 * Содержимое — центрированная колонка заданной доли ширины экрана (не шире
 * maxWidth): так экран выглядит собранно, а не растянутым на всю ширину.
 * Если передан [header], он рисуется на всю ширину экрана сверху (как шапка
 * режима на скриншотах), а остальное остаётся по центру.
 *
 * Внутрь передаются ширина колонки и высота экрана, чтобы содержимое
 * (например, доска шашек) могло подстроиться под них.
 */
@Composable
fun ModeScreen(
    widthFraction: Float,
    maxWidth: Dp = 760.dp,
    horizontalPadding: Dp = 12.dp,
    verticalPadding: Dp = 6.dp,
    header: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.(columnWidth: Dp, screenHeight: Dp) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val screenW = maxWidth
        val screenH = maxHeight
        val byFraction = screenW * widthFraction
        val w = if (byFraction < maxWidth) byFraction else maxWidth

        Column(modifier = Modifier.fillMaxSize()) {
            if (header != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = verticalPadding)
                ) { header() }
            }
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(w)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = horizontalPadding, vertical = verticalPadding)
                ) {
                    content(w - horizontalPadding * 2, screenH)
                }
            }
        }
    }
}
