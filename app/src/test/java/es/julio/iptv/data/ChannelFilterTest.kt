package es.julio.iptv.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ChannelFilterTest {

    private fun channel(id: String, name: String, vararg groups: String, countries: List<String> = emptyList()) = Channel(
        id = id, name = name, url = "https://s.example.org/$id.m3u8", groups = groups.toList(),
        logo = null, tvgId = null, countries = countries, language = null, userAgent = null, referrer = null,
    )

    private val channels = listOf(
        channel("1", "Telemadrid", "News", countries = listOf("ES")),
        channel("2", "Clan TV", "Kids", "Animation", countries = listOf("ES", "AD")),
        channel("3", "Música Hits", countries = listOf("MX")),
        channel("4", "Favoritos FM", "Favoritos"), // grupo real con el mismo nombre que el filtro
    )

    @Test
    fun searchIgnoresCaseAndAccents() {
        assertEquals(listOf("3"), filterChannels(channels, "MUSICA", ChannelFilter.All, emptySet()).map { it.id })
        assertEquals(listOf("1"), filterChannels(channels, "telemadríd", ChannelFilter.All, emptySet()).map { it.id })
    }

    @Test
    fun favoritesFilterUsesIdsNotGroupNames() {
        val result = filterChannels(channels, "", ChannelFilter.Favorites, setOf("2"))
        assertEquals(listOf("2"), result.map { it.id })
    }

    @Test
    fun realGroupNamedLikeSpecialFilterStaysSeparate() {
        val result = filterChannels(channels, "", ChannelFilter.Group("Favoritos"), setOf("2"))
        assertEquals(listOf("4"), result.map { it.id })
    }

    @Test
    fun ungroupedAndMultiGroupFilters() {
        assertEquals(listOf("3"), filterChannels(channels, "", ChannelFilter.Ungrouped, emptySet()).map { it.id })
        assertEquals(listOf("2"), filterChannels(channels, "", ChannelFilter.Group("Animation"), emptySet()).map { it.id })
    }

    @Test
    fun collectsSortedDistinctGroups() {
        assertEquals(listOf("Animation", "Favoritos", "Kids", "News"), collectGroups(channels))
    }

    @Test
    fun filterRoundTripsThroughEncoding() {
        listOf(ChannelFilter.All, ChannelFilter.Favorites, ChannelFilter.Ungrouped, ChannelFilter.Group("A:B"))
            .forEach { assertEquals(it, ChannelFilter.decode(it.encode())) }
    }

    @Test
    fun countryIndexCountsAndLooksUpChannels() {
        val index = CountryIndex(channels)
        assertEquals(listOf(CountryCount("ES", 2), CountryCount("AD", 1), CountryCount("MX", 1)), index.counts)
        assertEquals(listOf("1", "2"), index["ES"].map { it.id })
        assertEquals(emptyList<Channel>(), index["FR"])
        assertEquals(true, "AD" in index)
    }

    @Test
    fun filtersCombineWithCountryScope() {
        val spain = CountryIndex(channels)["ES"]
        assertEquals(listOf("1"), filterChannels(spain, "tele", ChannelFilter.All, emptySet()).map { it.id })
        assertEquals(listOf("2"), filterChannels(spain, "", ChannelFilter.Group("Kids"), emptySet()).map { it.id })
        assertEquals(listOf("2"), filterChannels(spain, "", ChannelFilter.Favorites, setOf("2", "3")).map { it.id })
    }

    @Test
    fun noFilterReturnsSameListWithoutCopying() {
        assertEquals(true, filterChannels(channels, "  ", ChannelFilter.All, emptySet()) === channels)
    }
}
