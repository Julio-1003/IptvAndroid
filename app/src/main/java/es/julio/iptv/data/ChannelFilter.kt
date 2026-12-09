package es.julio.iptv.data

/**
 * Filtro activo del catálogo. Los filtros especiales (Todos, Favoritos, Sin grupo) son
 * tipos propios, así que un grupo real llamado «Favoritos» o «Todos» no se confunde con ellos.
 */
sealed interface ChannelFilter {
    data object All : ChannelFilter
    data object Favorites : ChannelFilter
    data object Ungrouped : ChannelFilter
    data class Group(val name: String) : ChannelFilter

    /** Forma compacta para guardarlo en SavedStateHandle. */
    fun encode(): String = when (this) {
        All -> "all"
        Favorites -> "fav"
        Ungrouped -> "none"
        is Group -> "group:$name"
    }

    companion object {
        fun decode(value: String?): ChannelFilter = when {
            value == null || value == "all" -> All
            value == "fav" -> Favorites
            value == "none" -> Ungrouped
            value.startsWith("group:") -> Group(value.removePrefix("group:"))
            else -> All
        }
    }
}

/** Canales de un país con su recuento, para el selector. */
data class CountryCount(val code: String, val count: Int)

/**
 * Índice país → canales, construido una sola vez al cargar la lista. Filtrar por país
 * pasa a ser una búsqueda directa en lugar de recorrer todos los canales.
 */
class CountryIndex(channels: List<Channel>) {
    private val byCountry: Map<String, List<Channel>> = buildMap<String, MutableList<Channel>> {
        channels.forEach { ch -> ch.countries.forEach { getOrPut(it) { ArrayList() } += ch } }
    }

    /** Países ordenados de más a menos canales. */
    val counts: List<CountryCount> = byCountry
        .map { (code, list) -> CountryCount(code, list.size) }
        .sortedWith(compareByDescending<CountryCount> { it.count }.thenBy { it.code })

    operator fun get(code: String): List<Channel> = byCountry[code].orEmpty()

    operator fun contains(code: String): Boolean = code in byCountry
}

/**
 * Aplica búsqueda y filtro. Función pura: se prueba en la JVM.
 * [channels] ya debe venir acotada al país elegido (ver [CountryIndex]).
 */
fun filterChannels(
    channels: List<Channel>,
    query: String,
    filter: ChannelFilter,
    favorites: Set<String>,
): List<Channel> {
    val needle = normalizeForSearch(query)
    if (needle.isEmpty() && filter == ChannelFilter.All) return channels
    return channels.filter { ch ->
        val filterOk = when (filter) {
            ChannelFilter.All -> true
            ChannelFilter.Favorites -> ch.id in favorites
            ChannelFilter.Ungrouped -> ch.groups.isEmpty()
            is ChannelFilter.Group -> filter.name in ch.groups
        }
        filterOk && (needle.isEmpty() || ch.searchKey.contains(needle))
    }
}

/** Grupos reales de la lista, ordenados sin distinguir mayúsculas. */
fun collectGroups(channels: List<Channel>): List<String> =
    channels.asSequence()
        .flatMap { it.groups.asSequence() }
        .distinct()
        .sortedWith(String.CASE_INSENSITIVE_ORDER)
        .toList()
