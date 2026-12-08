package com.lifeassistance.feature.dailybriefing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BriefingNavigationTest {
    @Test
    fun `same-site links stay in the briefing WebView`() {
        assertEquals(BriefingNavigation.MAIN, briefingNavigation(latestBriefingUrl))
        assertEquals(BriefingNavigation.MAIN, briefingNavigation("https://BRIEFING.wjlhm.top/#tech"))
    }

    @Test
    fun `the archive and snapshots stay in the briefing history when opened in a new window`() {
        val archive = "${latestBriefingUrl}archive.html?from=latest"
        val snapshot = "${latestBriefingUrl}archive/2026-12-07_0830.html#tech"
        for (url in listOf(archive, snapshot)) {
            assertTrue(webUri(url)!!.isBriefingArchive())
            assertEquals(BriefingNavigation.MAIN, briefingNavigation(url, opensNewWindow = true))
        }
        assertFalse(webUri(latestBriefingUrl)!!.isBriefingArchive())
    }

    @Test
    fun `external links and other new windows open in the article reader`() {
        val external = "https://github.com/example/project"
        assertEquals(BriefingNavigation.ARTICLE, briefingNavigation(external))
        assertEquals(BriefingNavigation.ARTICLE, briefingNavigation(external, opensNewWindow = true))
        assertEquals(BriefingNavigation.ARTICLE, briefingNavigation(latestBriefingUrl, opensNewWindow = true))
        assertEquals(BriefingNavigation.ARTICLE, briefingNavigation("https://briefing.wjlhm.top.example.com/archive.html"))
        assertEquals(BriefingNavigation.ARTICLE, briefingNavigation("https://briefing.wjlhm.top@example.com/"))
    }

    @Test
    fun `non-web and malformed URLs are blocked`() {
        for (url in listOf("file:///etc/hosts", "intent://example.com", "javascript:void(0)", "https:///archive.html")) {
            assertEquals(BriefingNavigation.BLOCK, briefingNavigation(url))
        }
    }
}
