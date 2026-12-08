package com.lifeassistance.app.ui

import android.content.Context
import com.lifeassistance.core.toolapi.ToolPlugin
import com.lifeassistance.core.toolapi.ToolRegistry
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

@Singleton
class HomeToolLayout @Inject constructor(
    @ApplicationContext context: Context,
    private val registry: ToolRegistry,
) {
    private val prefs = context.getSharedPreferences("home_layout", Context.MODE_PRIVATE)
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
        val layout = current.value
        val visibleSlots = layout.tools.indices.filter { layout.tools[it].id !in hiddenIds }
        val visible = visibleSlots.map { layout.tools[it] }.toMutableList()
        val from = visible.indexOfFirst { it.id == toolId }
        val to = visible.indexOfFirst { it.id == targetId }
        if (from < 0 || to < 0 || from == to) return false
        visible.add(to, visible.removeAt(from))
        val order = layout.tools.toMutableList()
        visibleSlots.forEachIndexed { index, slot -> order[slot] = visible[index] }
        save(layout.copy(tools = order))
        return true
    }

    @Synchronized
    fun setIcon(id: String, icon: HomeToolIcon?) {
        if (registry.findById(id) == null) return
        val layout = current.value
        save(layout.copy(icons = if (icon == null) layout.icons - id else layout.icons + (id to icon)))
    }

    @Synchronized
    fun reset() = save(HomeToolLayoutState(registry.tools))

    private fun save(layout: HomeToolLayoutState) {
        prefs.edit()
            .putString("tool_order", JSONArray(layout.tools.map { it.id }).toString())
            .putString("tool_icons", JSONObject(layout.icons.mapValues { it.value.name }).toString())
            .apply()
        current.value = layout
    }
}
