package es.julio.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CountriesTest {

    @Test
    fun normalizesCodesNamesAndSpecialCases() {
        assertEquals("ES", normalizeCountry("es"))
        assertEquals("GB", normalizeCountry("uk")) // iptv-org usa .uk en los tvg-id
        assertEquals("ES", normalizeCountry("Spain"))
        assertEquals("CI", normalizeCountry("Ivory Coast"))
        assertEquals("TR", normalizeCountry("Turkiye"))
        assertEquals("CW", normalizeCountry("Curacao"))
        assertEquals(INTERNATIONAL, normalizeCountry("International"))
        assertNull(normalizeCountry("Atlantis"))
        assertNull(normalizeCountry("  "))
        assertNull(normalizeCountry(null))
    }

    @Test
    fun buildsFlagEmoji() {
        assertEquals("🇪🇸", flagEmoji("ES"))
        assertEquals("🌐", flagEmoji(INTERNATIONAL))
    }

    @Test
    fun takesCountryFromTvgCountryOrTvgId() {
        val result = M3uParser.parse(
            """
            #EXTM3U
            #EXTINF:-1 tvg-id="La1.es@SD",La 1
            https://s.example.org/la1.m3u8
            #EXTINF:-1 tvg-id="BBCOne.uk@HD",BBC One
            https://s.example.org/bbc.m3u8
            #EXTINF:-1 tvg-id="Foo.us@SD" tvg-country="MX;AR",Foo
            https://s.example.org/foo.m3u8
            #EXTINF:-1,Sin id
            https://s.example.org/x.m3u8
            """.trimIndent(),
        )
        assertEquals(
            listOf(listOf("ES"), listOf("GB"), listOf("MX", "AR"), emptyList()),
            result.channels.map { it.countries },
        )
    }

    @Test
    fun broadcastIndexOverridesOriginCountry() {
        val channels = M3uParser.parse(
            """
            #EXTM3U
            #EXTINF:-1 tvg-id="4Afghanistan.fr@SD",4 Afghanistan
            https://s.example.org/4af.m3u8
            #EXTINF:-1 tvg-id="La1.es@SD",La 1
            https://s.example.org/la1.m3u8
            """.trimIndent(),
        ).channels
        val index = M3uParser.parseCountryIndex(
            """
            #EXTM3U
            #EXTINF:-1 tvg-id="4Afghanistan.fr@SD" group-title="Afghanistan",4 Afghanistan
            https://s.example.org/4af.m3u8
            #EXTINF:-1 tvg-id="4Afghanistan.fr@SD" group-title="Iran",4 Afghanistan
            https://s.example.org/4af.m3u8
            #EXTINF:-1 tvg-id="X.xx@SD" group-title="Nowhere Land",X
            https://s.example.org/unknown.m3u8
            """.trimIndent().lineSequence(),
        )
        assertEquals(mapOf("https://s.example.org/4af.m3u8" to listOf("AF", "IR")), index)

        val merged = M3uParser.applyBroadcastCountries(channels, index)
        assertEquals(listOf("AF", "IR"), merged[0].countries) // zona de emisión
        assertEquals(listOf("ES"), merged[1].countries) // sin datos: se queda el origen
        assertEquals(channels[0].searchKey, merged[0].searchKey)
    }
}
