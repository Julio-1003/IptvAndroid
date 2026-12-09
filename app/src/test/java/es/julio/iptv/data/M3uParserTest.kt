package es.julio.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {

    private val base = "https://example.org/lists/main.m3u"

    @Test
    fun parsesBasicEntryWithAttributes() {
        val result = M3uParser.parse(
            """
            #EXTM3U
            #EXTINF:-1 tvg-id="La1.es" tvg-logo="https://img.example.org/la1.png" group-title="News",La 1
            https://stream.example.org/la1.m3u8
            """.trimIndent(),
            base,
        )
        assertTrue(result.looksLikeM3u)
        assertEquals(1, result.channels.size)
        val ch = result.channels.single()
        assertEquals("La 1", ch.name)
        assertEquals("https://stream.example.org/la1.m3u8", ch.url)
        assertEquals(listOf("News"), ch.groups)
        assertEquals("https://img.example.org/la1.png", ch.logo)
        assertEquals("La1.es", ch.tvgId)
        assertEquals("tvg:La1.es|La 1", ch.id)
    }

    @Test
    fun keepsCommasInNameAndQuotedAttributes() {
        val result = M3uParser.parse(
            """
            #EXTM3U
            #EXTINF:-1 group-title="Noticias, Local",Noticias, Madrid
            https://stream.example.org/a.m3u8
            """.trimIndent(),
        )
        val ch = result.channels.single()
        assertEquals("Noticias, Madrid", ch.name)
        assertEquals(listOf("Noticias, Local"), ch.groups)
    }

    @Test
    fun splitsMultipleGroupsAndUsesExtgrpAsFallback() {
        val result = M3uParser.parse(
            """
            #EXTM3U
            #EXTINF:-1 group-title="Animation;Kids; Kids",Cartoons
            https://stream.example.org/c.m3u8
            #EXTINF:-1,Radio Uno
            #EXTGRP:Radio
            https://stream.example.org/r.mp3
            """.trimIndent(),
        )
        assertEquals(listOf("Animation", "Kids"), result.channels[0].groups)
        assertEquals(listOf("Radio"), result.channels[1].groups)
    }

    @Test
    fun readsHeadersFromExtvlcoptAndKodiSyntax() {
        val result = M3uParser.parse(
            """
            #EXTM3U
            #EXTINF:-1,Canal A
            #EXTVLCOPT:http-user-agent=Mozilla/5.0
            #EXTVLCOPT:http-referrer=https://ref.example.org/
            https://stream.example.org/a.m3u8
            #EXTINF:-1,Canal B
            https://stream.example.org/b.m3u8|User-Agent=Kodi%2F21&Referer=https://b.example.org/
            """.trimIndent(),
        )
        val (a, b) = result.channels
        assertEquals("Mozilla/5.0", a.userAgent)
        assertEquals("https://ref.example.org/", a.referrer)
        assertEquals("https://stream.example.org/b.m3u8", b.url)
        assertEquals("Kodi/21", b.userAgent)
        assertEquals("https://b.example.org/", b.referrer)
    }

    @Test
    fun resolvesRelativeUrlsAgainstPlaylistUrl() {
        val result = M3uParser.parse(
            """
            #EXTM3U
            #EXTINF:-1 tvg-logo="logos/x.png",Relativo
            streams/x.m3u8
            """.trimIndent(),
            base,
        )
        val ch = result.channels.single()
        assertEquals("https://example.org/lists/streams/x.m3u8", ch.url)
        assertEquals("https://example.org/lists/logos/x.png", ch.logo)
    }

    @Test
    fun acceptsPlainUrlLists() {
        val result = M3uParser.parse(
            """
            https://stream.example.org/live/canal-uno.m3u8
            https://stream.example.org/live/canal-dos.m3u8
            """.trimIndent(),
        )
        assertFalse(result.looksLikeM3u)
        assertEquals(listOf("canal-uno", "canal-dos"), result.channels.map { it.name })
    }

    @Test
    fun dropsExactDuplicatesAndKeepsIdsUnique() {
        val result = M3uParser.parse(
            """
            #EXTM3U
            #EXTINF:-1,Uno
            https://stream.example.org/same.m3u8
            #EXTINF:-1,Uno
            https://stream.example.org/same.m3u8
            #EXTINF:-1,Uno HD
            https://stream.example.org/same.m3u8
            """.trimIndent(),
        )
        assertEquals(1, result.duplicates)
        assertEquals(2, result.channels.size)
        assertEquals(2, result.channels.map { it.id }.toSet().size)
    }

    @Test
    fun skipsUnsupportedSchemesAndEntriesWithoutUrl() {
        val result = M3uParser.parse(
            """
            #EXTM3U
            #EXTINF:-1,RTMP
            rtmp://stream.example.org/live
            #EXTINF:-1,Sin URL
            #EXTINF:-1,Bueno
            http://stream.example.org/ok.m3u8
            #EXTINF:-1,Último sin URL
            """.trimIndent(),
        )
        assertEquals(listOf("Bueno"), result.channels.map { it.name })
        assertEquals(3, result.skipped)
    }

    @Test
    fun handlesBomAndRejectsHtml() {
        val m3u = M3uParser.parse("\uFEFF#EXTM3U\n#EXTINF:-1,X\nhttps://s.example.org/x.m3u8")
        assertTrue(m3u.looksLikeM3u)
        assertEquals(1, m3u.channels.size)

        val html = M3uParser.parse("<!DOCTYPE html>\n<html><body>Not found</body></html>", base)
        assertFalse(html.looksLikeM3u)
        assertTrue(html.channels.isEmpty())
    }

    @Test
    fun ignoresNonHttpLogos() {
        val result = M3uParser.parse(
            """
            #EXTM3U
            #EXTINF:-1 tvg-logo="data:image/png;base64,AAAA",Logo raro
            https://stream.example.org/a.m3u8
            """.trimIndent(),
        )
        assertNull(result.channels.single().logo)
    }
}
