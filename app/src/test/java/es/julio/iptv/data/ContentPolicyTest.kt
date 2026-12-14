package es.julio.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentPolicyTest {

    private fun channel(name: String, vararg groups: String) = Channel(
        id = name, name = name, url = "https://s.example.org/${name.hashCode()}.m3u8", groups = groups.toList(),
        logo = null, tvgId = null, countries = emptyList(), language = null, userAgent = null, referrer = null,
    )

    @Test
    fun excludesSportsGroupsInAnyLanguage() {
        assertTrue(ContentPolicy.isExcluded(channel("ESPN Latin America (1080p)", "Sports")))
        assertTrue(ContentPolicy.isExcluded(channel("Canal X", "Deportes")))
        assertTrue(ContentPolicy.isExcluded(channel("Canal Y", "News", "Sports")))
    }

    @Test
    fun excludesKnownSportsBrandsAndWordsWithoutGroup() {
        assertTrue(ContentPolicy.isExcluded(channel("Polsat Sport 1 (1080p)", "Undefined")))
        assertTrue(ContentPolicy.isExcluded(channel("TUDN (Mexico) (1080p)")))
        assertTrue(ContentPolicy.isExcluded(channel("NRT Sport")))
        assertTrue(ContentPolicy.isExcluded(channel("DAZN 1", "Entertainment")))
    }

    @Test
    fun keepsNonSportsChannels() {
        assertFalse(ContentPolicy.isExcluded(channel("TSN TeleSondrio News (480p)", "News")))
        assertFalse(ContentPolicy.isExcluded(channel("e.tv News & Sport (720p)", "News")))
        assertFalse(ContentPolicy.isExcluded(channel("Passport TV", "Travel")))
        assertFalse(ContentPolicy.isExcluded(channel("La 1", "General")))
    }

    @Test
    fun applyRemovesOnlyExcludedChannels() {
        val list = listOf(channel("La 1", "General"), channel("ESPN", "Sports"), channel("Clan", "Kids"))
        assertEquals(listOf("La 1", "Clan"), ContentPolicy.apply(list).map { it.name })
        val clean = listOf(channel("La 1", "General"))
        assertTrue(ContentPolicy.apply(clean) === clean)
    }

    @Test
    fun disabledPolicyKeepsEverything() {
        val list = listOf(channel("La 1", "General"), channel("beIN Sports", "Sports"), channel("L1 Max", "Sports"))
        assertTrue(ContentPolicy.apply(list, enabled = false) === list)
        assertEquals(listOf("La 1"), ContentPolicy.apply(list, enabled = true).map { it.name })
    }
}
