package com.lifeassistance.app.ui

import android.content.Context
import android.content.SharedPreferences
import com.lifeassistance.core.toolapi.ToolPlugin
import com.lifeassistance.core.toolapi.ToolRegistry
import com.lifeassistance.core.toolapi.ToolVisibility
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

enum class HomeToolIcon(val label: String, val glyph: String) {
    HEART("爱心", "❤️"), TARGET("目标", "🎯"), TIMER("计时", "⏱️"), BOOK("阅读", "📖"),
    SUN("晴天", "☀️"), NOTES("笔记", "📝"), STAR("星标", "⭐"),
}

data class HomeToolLayoutState(val tools: List<ToolPlugin>, val icons: Map<String, HomeToolIcon> = emptyMap())

internal fun HomeToolLayoutState.withMovedTool(toolId: String, targetId: String, hiddenIds: Set<String> = emptySet()): HomeToolLayoutState? {
    val visibleSlots = tools.indices.filter { tools[it].id !in hiddenIds }
    val visible = visibleSlots.map { tools[it] }.toMutableList()
    val from = visible.indexOfFirst { it.id == toolId }
    val to = visible.indexOfFirst { it.id == targetId }
    if (from < 0 || to < 0 || from == to) return null
    visible.add(to, visible.removeAt(from))
    val order = tools.toMutableList()
    visibleSlots.forEachIndexed { index, slot -> order[slot] = visible[index] }
    return copy(tools = order)
}

@Singleton
class HomeToolLayout @Inject constructor(
    @ApplicationContext context: Context,
    private val registry: ToolRegistry,
    private val visibility: ToolVisibility,
) {
    private val prefs = context.getSharedPreferences(ToolVisibility.HOME_PREFERENCES, Context.MODE_PRIVATE)
    private val current = MutableStateFlow(read())
    val state = current.asStateFlow()

    private fun read(): HomeToolLayoutState {
        val savedOrder = try {
            JSONArray(prefs.getString("tool_order", "[]") ?: "[]")
        } catch (_: JSONException) {
            JSONArray()
        }
        val savedIcons = try {
            JSONObject(prefs.getString("tool_icons", "{}") ?: "{}")
        } catch (_: JSONException) {
            JSONObject()
        }
        val order = List(savedOrder.length()) { savedOrder.optString(it) }.mapNotNull(registry::findById)
        val icons = registry.tools.mapNotNull { tool ->
            HomeToolIcon.entries.firstOrNull { it.name == savedIcons.optString(tool.id) }?.let { tool.id to it }
        }.toMap()
        return HomeToolLayoutState((order + registry.tools).distinctBy { it.id }, icons)
    }

    @Synchronized
    fun move(toolId: String, targetId: String, hiddenIds: Set<String> = emptySet()): Boolean {
        val next = current.value.withMovedTool(toolId, targetId, hiddenIds) ?: return false
        prefs.edit().writeLayout(next).apply()
        current.value = next
        return true
    }

    fun defaults() = HomeToolLayoutState(registry.tools)

    @Synchronized
    fun save(layout: HomeToolLayoutState, hiddenIds: Set<String>): Boolean {
        if (!visibility.replaceHidden(hiddenIds) { writeLayout(layout) }) return false
        current.value = layout
        return true
    }

    private fun SharedPreferences.Editor.writeLayout(layout: HomeToolLayoutState): SharedPreferences.Editor =
        putString("tool_order", JSONArray(layout.tools.map { it.id }).toString())
            .putString("tool_icons", JSONObject(layout.icons.mapValues { it.value.name }).toString())
}
