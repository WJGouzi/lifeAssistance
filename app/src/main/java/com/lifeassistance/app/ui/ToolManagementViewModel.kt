package com.lifeassistance.app.ui

import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.lifeassistance.core.toolapi.ToolVisibility
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

internal data class ToolManagementDraft(val layout: HomeToolLayoutState, val hiddenIds: Set<String>)

@HiltViewModel
class ToolManagementViewModel @Inject constructor(
    private val layout: HomeToolLayout,
    private val visibility: ToolVisibility,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    val toolLayout = layout.state
    val availability = visibility.state
    internal var draft by mutableStateOf(readDraft())
        private set

    fun beginEditing() {
        if (draft == null) updateDraft(currentLayout())
    }

    fun move(id: String, targetId: String): Boolean {
        val draft = draft ?: return false
        val reordered = draft.layout.withMovedTool(id, targetId) ?: return false
        updateDraft(draft.copy(layout = reordered))
        return true
    }

    fun setIcon(id: String, icon: HomeToolIcon?) {
        val draft = draft ?: return
        val icons = draft.layout.icons
        updateDraft(draft.copy(layout = draft.layout.copy(icons = if (icon == null) icons - id else icons + (id to icon))))
    }

    fun setVisible(id: String, visible: Boolean): Boolean {
        val draft = draft ?: return visibility.setHidden(id, !visible)
        if (id in availability.value.busyIds) return false
        updateDraft(draft.copy(hiddenIds = if (visible) draft.hiddenIds - id else draft.hiddenIds + id))
        return true
    }

    fun restoreDefaults() {
        if (draft != null) updateDraft(ToolManagementDraft(layout.defaults(), emptySet()))
    }

    fun hasChanges(): Boolean = draft?.let { it != currentLayout() } == true

    fun save(): Boolean {
        val draft = draft ?: return true
        if (hasChanges() && !layout.save(draft.layout, draft.hiddenIds)) return false
        discard()
        return true
    }

    fun discard() {
        draft = null
        savedState.remove<Bundle>(DRAFT_KEY)
    }

    private fun currentLayout() = ToolManagementDraft(toolLayout.value, availability.value.hiddenIds)

    private fun updateDraft(next: ToolManagementDraft) {
        savedState[DRAFT_KEY] = Bundle().apply {
            putStringArrayList("order", ArrayList(next.layout.tools.map { it.id }))
            putStringArrayList("hidden", ArrayList(next.hiddenIds))
            putBundle("icons", Bundle().apply {
                next.layout.icons.forEach { (id, icon) -> putString(id, icon.name) }
            })
        }
        draft = next
    }

    private fun readDraft(): ToolManagementDraft? {
        val saved = savedState.get<Bundle>(DRAFT_KEY) ?: return null
        val tools = toolLayout.value.tools
        val byId = tools.associateBy { it.id }
        val ordered = (saved.getStringArrayList("order").orEmpty().mapNotNull(byId::get) + tools).distinctBy { it.id }
        val savedIcons = saved.getBundle("icons")
        val icons = tools.mapNotNull { tool ->
            HomeToolIcon.entries.firstOrNull { it.name == savedIcons?.getString(tool.id) }?.let { tool.id to it }
        }.toMap()
        return ToolManagementDraft(HomeToolLayoutState(ordered, icons), saved.getStringArrayList("hidden").orEmpty().toSet())
    }

    private companion object {
        const val DRAFT_KEY = "tool_management_draft"
    }
}
