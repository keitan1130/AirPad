@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.keitan1130.airpad.feature.remote

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.keitan1130.airpad.R

val Panel.icon: Int
    get() = when (this) {
        Panel.KEYBOARD -> R.drawable.ic_keyboard
        Panel.MEDIA -> R.drawable.ic_play_circle
        Panel.PRESENTATION -> R.drawable.ic_slideshow
        Panel.NUMPAD -> R.drawable.ic_dialpad
        Panel.MACRO -> R.drawable.ic_grid_view
    }

@Composable
fun SymbolButton(
    icon: Int, label: Int, modifier: Modifier = Modifier,
    active: Boolean? = null, enabled: Boolean = true,
    accent: Boolean = false,
    detail: String? = null, hold: (() -> Unit)? = null, onClick: () -> Unit
) {
    val name = stringResource(label)
    val colors = MaterialTheme.colorScheme
    val tint by animateColorAsState(when {
        !enabled -> colors.onSurface.copy(alpha = .42f)
        active == true || accent -> colors.primary
        else -> colors.onSurfaceVariant
    })
    if (hold != null) {
        val description = stringResource(R.string.hold_modifier)
        Box(modifier.combinedClickable(enabled = enabled, onClick = onClick,
            onLongClick = hold, onLongClickLabel = description)
            .semantics {
                contentDescription = name
                if (active != null) selected = active
                if (detail != null) stateDescription = detail
            }, contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(26.dp), tint = tint)
            if (active == true) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
                .size(12.dp, 3.dp).background(tint, RoundedCornerShape(2.dp)))
            if (detail != null) Icon(painterResource(R.drawable.ic_lock), null,
                Modifier.align(Alignment.TopEnd).padding(3.dp).size(14.dp), tint = tint)
        }
        return
    }
    val hint = detail?.let { "$name · $it" } ?: name
    Box(modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp), contentAlignment = Alignment.Center) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
            tooltip = { PlainTooltip { Text(hint) } }, state = rememberTooltipState()
        ) {
            IconButton(
                onClick = onClick, enabled = enabled,
                modifier = Modifier.fillMaxSize().semantics {
                    contentDescription = name
                    if (active != null) selected = active
                    if (detail != null) stateDescription = detail
                }
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), null, Modifier.size(if (accent) 34.dp else 26.dp), tint = tint)
                    if (active == true) {
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
                            .size(12.dp, 3.dp).background(tint, RoundedCornerShape(2.dp)))
                    }
                }
            }
        }
    }
}
