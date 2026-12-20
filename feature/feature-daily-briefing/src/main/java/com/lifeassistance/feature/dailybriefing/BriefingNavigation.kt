package com.lifeassistance.feature.dailybriefing

import java.net.URI
import java.net.URISyntaxException

internal const val briefingHost = "briefing.wjlhm.top"
internal const val latestBriefingUrl = "https://$briefingHost/"

internal enum class BriefingNavigation { MAIN, ARTICLE, BLOCK }

internal fun webUri(url: String): URI? {
    val uri = try {
        URI(url)
    } catch (_: URISyntaxException) {
        return null
    }
    val isWeb = uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)
    return uri.takeIf { isWeb && it.host != null }
}

internal fun URI.isBriefingArchive(): Boolean {
    if (!host.equals(briefingHost, ignoreCase = true)) return false
    val path = normalize().path
    return path == "/archive.html" || path.startsWith("/archive/")
}

internal fun briefingNavigation(url: String, opensNewWindow: Boolean = false): BriefingNavigation {
    val uri = webUri(url) ?: return BriefingNavigation.BLOCK
    val isBriefing = uri.host.equals(briefingHost, ignoreCase = true)
    return if (isBriefing && (!opensNewWindow || uri.isBriefingArchive())) BriefingNavigation.MAIN
    else BriefingNavigation.ARTICLE
}
