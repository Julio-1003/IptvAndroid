package es.julio.iptv.data

import java.text.Normalizer

/**
 * Un canal de la lista.
 *
 * @property id identificador estable y único dentro de la lista. Se usa como clave de
 *   las filas de la UI y de los favoritos. Ver [M3uParser] para cómo se calcula.
 * @property groups grupos del canal; vacío si la lista no indica ninguno.
 * @property countries países donde se emite (códigos ISO o [INTERNATIONAL]). Con la lista
 *   de iptv-org es la zona de emisión real; si no hay más datos, el país de origen del tvg-id.
 * @property userAgent cabecera User-Agent que exige el emisor (o null).
 * @property referrer cabecera Referer que exige el emisor (o null).
 */
data class Channel(
    val id: String,
    val name: String,
    val url: String,
    val groups: List<String>,
    val logo: String?,
    val tvgId: String?,
    val countries: List<String>,
    val language: String?,
    val userAgent: String?,
    val referrer: String?,
    /** Nombre normalizado (minúsculas, sin tildes). Se calcula una vez y copy() lo conserva. */
    val searchKey: String = normalizeForSearch(name),
)

/** Minúsculas y sin diacríticos: «Telemadrid» encuentra «telemadríd» y viceversa. */
fun normalizeForSearch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(DIACRITICS, "")
        .lowercase()
        .trim()

private val DIACRITICS = Regex("\\p{Mn}+")
