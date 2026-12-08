package com.lifeassistance.core.toolapi

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.Closeable
import javax.inject.Inject
import javax.inject.Singleton

data class ToolAvailability(
    val hiddenIds: Set<String> = emptySet(),
    val busyIds: Set<String> = emptySet(),
)

/** Serializes changes to visibility with the start and finish of tool work. */
@Singleton
class ToolVisibility @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("tool_visibility", Context.MODE_PRIVATE)
    private val current = MutableStateFlow(ToolAvailability(hiddenIds = prefs.getStringSet("hidden", null).orEmpty().toSet()))
    private val activeTasks = mutableMapOf<String, Int>()
    val state = current.asStateFlow()

    fun isHidden(id: String): Boolean = id in state.value.hiddenIds

    @Synchronized
    fun setHidden(id: String, hidden: Boolean): Boolean {
        val ids = current.value.hiddenIds
        return replaceHidden(if (hidden) ids + id else ids - id)
    }

    @Synchronized
    fun replaceHidden(hiddenIds: Set<String>): Boolean {
        val state = current.value
        val changed = (state.hiddenIds - hiddenIds) + (hiddenIds - state.hiddenIds)
        if (changed.isEmpty()) return true
        if (changed.any { it in state.busyIds }) return false
        val now = System.currentTimeMillis()
        val edit = prefs.edit().putStringSet("hidden", hiddenIds)
        changed.forEach { id -> edit.putLong("changed_$id", now) }
        edit.apply()
        current.value = state.copy(hiddenIds = hiddenIds.toSet())
        return true
    }

    /** Keep the returned handle open until the work and its cleanup have finished. */
    @Synchronized
    fun tryStartTask(id: String, scheduledAtMillis: Long? = null): Closeable? {
        if (isHidden(id)) return null
        if (scheduledAtMillis != null && scheduledAtMillis <= prefs.getLong("changed_$id", 0L)) return null
        activeTasks[id] = (activeTasks[id] ?: 0) + 1
        current.value = current.value.copy(busyIds = activeTasks.keys.toSet())
        var closed = false
        return Closeable {
            synchronized(this) {
                if (!closed) {
                    closed = true
                    val remaining = activeTasks.getValue(id) - 1
                    if (remaining == 0) activeTasks.remove(id) else activeTasks[id] = remaining
                    current.value = current.value.copy(busyIds = activeTasks.keys.toSet())
                }
            }
        }
    }
}
