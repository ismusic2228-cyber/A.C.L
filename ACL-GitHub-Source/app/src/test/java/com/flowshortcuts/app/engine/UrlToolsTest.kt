package com.flowshortcuts.app.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class UrlToolsTest {

    @Test
    fun normalizesHttpAndCustomSchemes() {
        assertEquals("https://github.com/ismusic2228-cyber/A.C.L", UrlTools.normalizeForOpen("github.com/ismusic2228-cyber/A.C.L"))
        assertEquals("https://example.com", UrlTools.normalizeForOpen("https://example.com"))
        assertEquals("tg://resolve?domain=itfish54", UrlTools.normalizeForOpen("tg://resolve?domain=itfish54"))
        assertEquals("mailto:test@example.com", UrlTools.normalizeForOpen("mailto:test@example.com"))
    }

    @Test
    fun extractsFirstAndAllLinksFromText() {
        val sample = "Check out https://github.com/ismusic2228-cyber/A.C.L, and also https://t.me/itfish54!"
        assertEquals("https://github.com/ismusic2228-cyber/A.C.L", UrlTools.execute("EXTRACT_FIRST", sample))
        assertEquals(
            "https://github.com/ismusic2228-cyber/A.C.L\nhttps://t.me/itfish54",
            UrlTools.execute("EXTRACT_ALL", sample)
        )
    }

    @Test
    fun stripsTrackingAndHandlesHostPathAndQueryParams() {
        val dirty = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&utm_source=share&si=abc123&t=42"
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=42", UrlTools.execute("STRIP_TRACKING", dirty))
        assertEquals("www.youtube.com", UrlTools.execute("GET_HOST", dirty))
        assertEquals("/watch", UrlTools.execute("GET_PATH", dirty))
        assertEquals("dQw4w9WgXcQ", UrlTools.execute("GET_QUERY_PARAM", dirty, paramName = "v"))
        assertEquals(
            "https://example.com/search?q=acl+app",
            UrlTools.execute("SET_QUERY_PARAM", "https://example.com/search", paramName = "q", paramValue = "acl app")
        )
        assertEquals("hello world!", UrlTools.execute("URL_DECODE", "hello%20world%21"))
    }
}
