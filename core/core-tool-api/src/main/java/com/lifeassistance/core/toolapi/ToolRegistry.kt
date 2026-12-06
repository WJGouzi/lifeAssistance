package com.lifeassistance.core.toolapi

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Central registry that discovers all [ToolPlugin] implementations bound via Hilt multibindings.
 */
@Singleton
class ToolRegistry @Inject constructor(
    plugins: Set<@JvmSuppressWildcards ToolPlugin>,
) {
    val tools: List<ToolPlugin> = plugins.sortedBy { it.order }

    fun findById(id: String): ToolPlugin? = tools.firstOrNull { it.id == id }

    fun findByRoute(route: String): ToolPlugin? = tools.firstOrNull { it.startRoute == route }
}
