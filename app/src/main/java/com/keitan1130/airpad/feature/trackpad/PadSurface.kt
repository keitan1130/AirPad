package com.keitan1130.airpad.feature.trackpad

import com.keitan1130.airpad.feature.remote.SymbolButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import com.keitan1130.airpad.feature.settings.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.keitan1130.airpad.R

@Composable
fun PadSurface(modifier: Modifier, host: String?, input: Modifier, connect: () -> Unit) {
    val prefs = LocalPreferences.current
    val contacts = remember { mutableStateOf(emptyList<Offset>()) }
    val touches = if (!prefs.on(Option.Touch)) Modifier else Modifier.pointerInput(host) {
        try {
            awaitPointerEventScope {
                while (true) {
                    contacts.value = awaitPointerEvent(PointerEventPass.Initial).changes
                        .filter { it.pressed }.map { it.position }
                }
            }
        } finally {
            contacts.value = emptyList()
        }
    }.drawWithContent {
        drawContent()
        contacts.value.forEach { drawCircle(androidx.compose.ui.graphics.Color(0x667D60F0), 18.dp.toPx(), it) }
    }
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val hint = stringResource(R.string.hint)
    Box(
        modifier.testTag("trackpad").clip(shape).background(c.surfaceContainerLow)
            .border(1.dp, c.outlineVariant.copy(alpha = .6f), shape)
            .drawWithCache {
                val step = 20.dp.toPx()
                val dots = Path()
                val cols = (size.width / step).toInt()
                val rows = (size.height / step).toInt()
                for (i in 0..cols) for (j in 0..rows) {
                    val x = size.width / 2f + (i - cols / 2f) * step
                    val y = size.height / 2f + (j - rows / 2f) * step
                    dots.addOval(androidx.compose.ui.geometry.Rect(Offset(x, y), 1.dp.toPx()))
                }
                val glow = Brush.radialGradient(
                    listOf(c.primary.copy(alpha = .18f), c.primary.copy(alpha = 0f)),
                    radius = size.minDimension.coerceAtLeast(1f) * .72f
                )
                onDrawBehind {
                    if (host == null) drawRect(glow)
                    if (prefs.on(Option.Dots)) drawPath(dots, c.onSurfaceVariant.copy(alpha = .17f))
                }
            }.then(touches).then(input),
        contentAlignment = Alignment.Center
    ) {
        if (host == null) {
            SymbolButton(R.drawable.ic_bluetooth_searching, R.string.pair_device,
                Modifier.size(68.dp), accent = true, onClick = connect)
        } else {
            Box(Modifier.fillMaxSize().semantics { contentDescription = hint })
            Text(host, Modifier.align(Alignment.TopCenter).padding(8.dp),
                color = c.onSurfaceVariant, style = MaterialTheme.typography.labelSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
