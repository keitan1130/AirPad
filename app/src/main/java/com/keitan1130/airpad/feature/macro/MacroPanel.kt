package com.keitan1130.airpad.feature.macro

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.keitan1130.airpad.R
import com.keitan1130.airpad.feature.remote.RemoteViewModel
import com.keitan1130.airpad.feature.remote.SymbolButton

@Composable
fun MacroPanel(modifier: Modifier, model: RemoteViewModel, session: Long, enabled: Boolean,
               locked: Boolean, edit: () -> Unit, presets: @Composable (Modifier) -> Unit) {
    val items by model.macros.collectAsState()
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (!locked) SymbolButton(R.drawable.ic_settings, R.string.macro_edit, Modifier.size(48.dp), onClick = edit)
        var page by remember(items) { mutableIntStateOf(0) }
        var pagesCount by remember { mutableIntStateOf(1) }
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            val columns = (maxWidth / 80.dp).toInt().coerceAtLeast(1)
            val rows = (maxHeight / 52.dp).toInt().coerceIn(1, 6)
            val pages = items.chunked(rows * columns)
            SideEffect { pagesCount = pages.size + 1 }
            val current = page.coerceAtMost(pages.size)
            if (current == pages.size) presets(Modifier.fillMaxSize())
            else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                pages[current].chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { item ->
                            TextButton(onClick = { model.play(session, item) }, enabled = enabled,
                                modifier = Modifier.weight(1f).height(52.dp),
                                contentPadding = PaddingValues(2.dp)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(painterResource(macroIcons[item.icon]), stringResource(R.string.macro_play), Modifier.size(23.dp))
                                    Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (items.isNotEmpty()) {
            Box(Modifier.fillMaxHeight().width(48.dp), contentAlignment = Alignment.Center) {
                SymbolButton(R.drawable.ic_arrow_forward, R.string.next, Modifier.size(48.dp)) {
                    page = (page + 1) % pagesCount
                }
            }
        }
    }
}
