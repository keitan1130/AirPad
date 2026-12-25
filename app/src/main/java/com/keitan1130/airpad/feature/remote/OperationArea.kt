package com.keitan1130.airpad.feature.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.keitan1130.airpad.R
import com.keitan1130.airpad.feature.settings.LocalPreferences
import com.keitan1130.airpad.feature.settings.Option

fun keyColumns(width: Dp, gap: Dp = 3.dp) = ((width + gap) / (48.dp + gap)).toInt().coerceIn(1, 10)

fun panelRows(panel: Panel, columns: Int): Int = when (panel) {
    Panel.KEYBOARD -> 5
    Panel.NUMPAD -> 5
    Panel.MEDIA -> if (columns >= 6) 1 else if (columns >= 3) 2 else 3
    Panel.PRESENTATION, Panel.MACRO -> if (columns >= 5) 1 else 2
}

@Composable
fun OperationArea(
    modifier: Modifier, pad: Boolean, panel: Panel?, locked: Boolean,
    release: () -> Unit, track: @Composable (Modifier) -> Unit, content: @Composable (Modifier) -> Unit
) {
    var ratios by rememberSaveable { mutableStateOf(FloatArray(Panel.entries.size * 2)) }
    BoxWithConstraints(modifier) {
        if (!pad) {
            content(Modifier.fillMaxSize())
            return@BoxWithConstraints
        }
        if (panel == null) {
            track(Modifier.fillMaxSize())
            return@BoxWithConstraints
        }
        val prefs = LocalPreferences.current
        val wide = when (prefs[Option.Orientation]) {
            1 -> false
            2 -> true
            else -> maxWidth > maxHeight
        }
        val slot = panel.ordinal * 2 + if (wide) 1 else 0
        val gap = 12.dp
        val total = ((if (wide) maxWidth else maxHeight) - gap).coerceAtLeast(1.dp)
        val requested = if (wide) when (panel) {
            Panel.KEYBOARD -> 510.dp
            Panel.NUMPAD -> 260.dp
            else -> 204.dp
        } else {
            val rows = panelRows(panel, keyColumns(maxWidth, prefs[Option.KeyGap].dp))
            val gapDp = prefs[Option.KeyGap]
            val keyDp = if (rows <= 2) 59 else prefs[Option.KeyHeight]
            (rows * (keyDp + gapDp) - gapDp).dp
        }
        val lower = minOf(if (wide) 204.dp else 50.dp, total * .55f)
        val upper = maxOf(lower, total - minOf(116.dp, total * .32f))
        val initial = minOf(requested, total * (if (wide) .56f else .70f))
        val ratio = ratios[slot]
        val extent = (if (ratio > 0) total * ratio else initial).coerceIn(lower, upper)
        val pixels = with(LocalDensity.current) { total.toPx() }
        val resize = stringResource(R.string.resize)
        val drag = rememberDraggableState { delta ->
            val current = ratios[slot].takeIf { it > 0 } ?: (extent / total)
            ratios = ratios.copyOf().also { it[slot] = (current - delta / pixels).coerceIn(lower / total, upper / total) }
        }
        val handle: @Composable () -> Unit = {
            Box(
                (if (wide) Modifier.width(gap).fillMaxHeight() else Modifier.height(gap).fillMaxWidth())
                    .testTag("divider")
                    .draggable(drag, if (wide) Orientation.Horizontal else Orientation.Vertical,
                        enabled = !locked, onDragStarted = { release() })
                    .semantics {
                        contentDescription = resize
                        if (!locked) setProgress {
                            ratios = ratios.copyOf().also { copy -> copy[slot] = it.coerceIn(lower / total, upper / total) }
                            true
                        }
                        progressBarRangeInfo = ProgressBarRangeInfo(extent / total, lower / total..upper / total)
                    },
                contentAlignment = Alignment.Center
            ) {
                Box((if (wide) Modifier.size(4.dp, 40.dp) else Modifier.size(40.dp, 4.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .48f), CircleShape))
            }
        }
        if (wide) Row(Modifier.fillMaxSize()) {
            if (prefs.on(Option.Left)) content(Modifier.width(extent).fillMaxHeight())
            else track(Modifier.weight(1f).fillMaxHeight())
            handle()
            if (prefs.on(Option.Left)) track(Modifier.weight(1f).fillMaxHeight())
            else content(Modifier.width(extent).fillMaxHeight())
        } else Column(Modifier.fillMaxSize()) {
            track(Modifier.weight(1f).fillMaxWidth())
            handle()
            content(Modifier.height(extent).fillMaxWidth())
        }
    }
}
