package es.julio.iptv.data

/**
 * Política de contenido: canales que la app no muestra nunca.
 *
 * El filtro se puede desactivar al compilar (-PhideSports=false → BuildConfig.HIDE_SPORTS)
 * para pruebas locales; por defecto está activo.
 *
 * Los deportes se excluyen por completo (decisión del proyecto): buena parte de esas
 * emisiones son señales de pago redistribuidas por terceros, suelen estar geobloqueadas y
 * son las que más reclamaciones generan. Se quitan antes de construir el catálogo, así que
 * no aparecen en la lista, en los filtros, en el índice por país ni en el zapping.
 *
 * Se excluye un canal si:
 * - alguno de sus grupos es de deportes (Sports, Deportes, Esportes…);
 * - su nombre contiene una marca deportiva conocida (ESPN, DAZN, beIN, TUDN…);
 * - su nombre incluye una palabra de deportes y no es un canal de noticias
 *   («e.tv News & Sport» se queda; «NRT Sport» se va).
 */
object ContentPolicy {

    private val SPORTS_GROUPS = setOf(
        "sports", "sport", "deportes", "deporte", "esportes", "esporte", "sportif", "sportivo",
    )

    private val SPORTS_BRANDS = Regex(
        "\\b(" + listOf(
            "espn", "dazn", "bein", "eurosport", "fox ?sports?", "sky ?sports?", "tyc ?sports",
            "tudn", "win ?sports?", "laliga", "movistar ?(deportes|laliga|liga de campeones)",
            "gol ?tv", "nba ?tv", "nfl ?network", "mlb ?network", "nhl ?network", "premier ?sports",
            "setanta", "supersport", "arena ?sport", "polsat ?sport", "sportsnet", "claro ?sports",
            "star ?sports", "ten ?sports", "ptv ?sports", "real ?madrid ?tv", "bar[cç]a ?tv",
        ).joinToString("|") + ")\\b",
        RegexOption.IGNORE_CASE,
    )

    private val SPORTS_WORDS = Regex(
        "\\b(sports?|deportes?|esportes?|sportif|f[uú]tbol|football|soccer)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val NEWS_GROUPS = setOf("news", "noticias")

    fun isExcluded(channel: Channel): Boolean {
        val groups = channel.groups.map { it.lowercase() }
        if (groups.any { it in SPORTS_GROUPS }) return true
        if (SPORTS_BRANDS.containsMatchIn(channel.name)) return true
        return SPORTS_WORDS.containsMatchIn(channel.name) && groups.none { it in NEWS_GROUPS }
    }

    /**
     * Lista sin los canales excluidos; devuelve la misma lista si no hay ninguno
     * o si el filtro está desactivado ([enabled] = false).
     */
    fun apply(channels: List<Channel>, enabled: Boolean = true): List<Channel> =
        if (!enabled || channels.none(::isExcluded)) channels else channels.filterNot(::isExcluded)
}
