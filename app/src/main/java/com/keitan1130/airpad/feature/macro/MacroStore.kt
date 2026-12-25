package com.keitan1130.airpad.feature.macro

import android.content.Context
import androidx.core.content.edit
import com.keitan1130.airpad.core.input.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

class MacroStore(context: Context) {
    private val prefs = context.getSharedPreferences("macros", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(load())
    val items = state.asStateFlow()

    private fun load(): List<Macro> = runCatching {
        val rows = JSONArray(prefs.getString("v1", "[]"))
        require(rows.length() <= 32)
        List(rows.length()) { i ->
            val row = rows.getJSONArray(i)
            val steps = row.getJSONArray(3)
            require(steps.length() in 1..32)
            Macro(row.getString(0), row.getString(1), row.getInt(2), List(steps.length()) { j ->
                val step = steps.getJSONArray(j)
                MacroStep(KeyStroke(step.getInt(0), step.getInt(1)), step.getInt(2))
            })
        }
    }.getOrDefault(emptyList())

    fun save(items: List<Macro>) {
        require(items.size <= 32)
        val rows = JSONArray()
        items.forEach { item ->
            val steps = JSONArray()
            item.steps.forEach {
                steps.put(JSONArray().put(it.key.usage).put(it.key.modifiers).put(it.waitMs))
            }
            rows.put(JSONArray().put(item.id).put(item.name).put(item.icon).put(steps))
        }
        prefs.edit { putString("v1", rows.toString()) }
        state.value = items
    }
}
