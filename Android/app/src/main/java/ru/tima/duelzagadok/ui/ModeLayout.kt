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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Каркас экрана режима, строго вписанного в экран (аналог 100dvh + overflow: hidden):
 * ничего не прокручивается целиком, а [header] занимает свою высоту,
 * содержимое получает всё оставшееся место (как minmax(0, 1fr) + min-height: 0).
 * Прокрутка допускается только внутри списка сообщений чата — на экранах режимов.
 */
@Composable
fun ModeScreen(
    widthFraction: Float,
    maxWidth: Dp = 760.dp,
    horizontalPadding: Dp = 12.dp,
    verticalPadding: Dp = 6.dp,
    header: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.(columnWidth: Dp, contentHeight: Dp) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenW = maxWidth
        val screenH = maxHeight
        val byFraction = screenW * widthFraction
        val w = if (byFraction < maxWidth) byFraction else maxWidth

        androidx.compose.runtime.CompositionLocalProvider(LocalCompactFields provides true) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (header != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = verticalPadding)
                ) { header() }
            }
            // weight(1f) без прокрутки: содержимое ужимается, а не вылезает за экран.
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.TopCenter
            ) {
                val contentH = maxHeight
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(w)
                        .padding(horizontal = horizontalPadding, vertical = verticalPadding)
                ) {
                    content(w - horizontalPadding * 2, contentH)
                }
            }
        }
        }
    }
}
