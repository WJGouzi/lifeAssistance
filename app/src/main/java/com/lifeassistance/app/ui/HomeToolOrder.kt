package com.lifeassistance.app.ui

import android.content.Context
import com.lifeassistance.core.toolapi.ToolRegistry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HomeToolOrder @Inject constructor(
    @ApplicationContext context: Context,
    registry: ToolRegistry,
) {
    private val preferences = context.getSharedPreferences("home_layout", Context.MODE_PRIVATE)
    private val orderKey = "tool_order"
    private val savedIds = try {
        JSONArray(preferences.getString(orderKey, "[]") ?: "[]")
    } catch (_: JSONException) {
        JSONArray()
    }
    private val orderedTools = MutableStateFlow(
        (List(savedIds.length()) { savedIds.optString(it) }.mapNotNull(registry::findById) + registry.tools)
            .distinctBy { it.id },
    )
    val tools = orderedTools.asStateFlow()

    fun move(toolId: String, targetId: String): Boolean {
        val current = orderedTools.value
        val from = current.indexOfFirst { it.id == toolId }
        val to = current.indexOfFirst { it.id == targetId }
        if (from < 0 || to < 0 || from == to) return false

        val reordered = current.toMutableList()
        reordered.add(to, reordered.removeAt(from))
        preferences.edit().putString(orderKey, JSONArray(reordered.map { it.id }).toString()).apply()
        orderedTools.value = reordered
        return true
    }
}
