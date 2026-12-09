package es.julio.iptv.data

import java.net.URI
import java.net.URLDecoder

/**
 * Parser de listas M3U/M3U8 extendidas. Kotlin puro: se prueba en la JVM sin dispositivo.
 *
 * Soporta:
 * - `#EXTINF` con atributos entre comillas que pueden contener comas (`group-title="A, B"`).
 * - Nombres con comas («Noticias, Madrid»): se separa por la primera coma fuera de comillas.
 * - Varios grupos separados por `;` (formato de iptv-org) y `#EXTGRP`.
 * - Cabeceras por canal: `#EXTVLCOPT:http-user-agent=` / `http-referrer=` y el formato
 *   de Kodi `url|User-Agent=...&Referer=...`.
 * - Direcciones relativas, resueltas contra la URL de la lista.
 * - Listas de solo direcciones (sin `#EXTINF`).
 * - Duplicados: las entradas idénticas (mismo nombre y misma dirección) se descartan;
 *   el resto recibe un id único.
 *
 * Solo acepta direcciones http(s): son las que el reproductor y la configuración de red
 * de la app pueden abrir. El resto se cuenta en [Result.skipped].
 */
object M3uParser {

    data class Result(
        val channels: List<Channel>,
        /** Entradas descartadas: sin dirección, esquema no admitido o mal formadas. */
        val skipped: Int,
        /** Duplicados exactos eliminados. */
        val duplicates: Int,
        /** true si la lista empieza por `#EXTM3U` o contiene al menos un `#EXTINF`. */
        val looksLikeM3u: Boolean,
    )

    private val attrRegex = Regex("""([\w-]+)\s*=\s*"([^"]*)"""")

    fun parse(text: String, baseUrl: String? = null): Result = parse(text.lineSequence(), baseUrl)

    fun parse(lines: Sequence<String>, baseUrl: String? = null): Result {
        val builder = ChannelListBuilder()
        var pending: PendingEntry? = null
        var skipped = 0
        var looksLikeM3u = false
        var first = true

        for (raw in lines) {
            var line = raw.trim()
            if (first) {
                line = line.removePrefix("\uFEFF").trim()
                if (line.isEmpty()) continue
                first = false
                if (line.startsWith("#EXTM3U", ignoreCase = true)) {
                    looksLikeM3u = true
                    continue
                }
            }
            when {
                line.isEmpty() -> Unit

                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    looksLikeM3u = true
                    if (pending != null) skipped++ // #EXTINF sin dirección detrás
                    pending = parseExtInf(line)
                }

                line.startsWith("#EXTVLCOPT", ignoreCase = true) -> {
                    val option = line.substringAfter(':', "")
                    pending?.applyHeaderOption(option.substringBefore('='), option.substringAfter('=', ""))
                }

                line.startsWith("#EXTGRP", ignoreCase = true) -> {
                    pending?.extGroup = line.substringAfter(':', "").trim().ifEmpty { null }
                }

                line.startsWith("#") -> Unit // otras directivas o comentarios

                else -> {
                    val entry = pending ?: PendingEntry()
                    pending = null
                    if (!builder.add(entry, line, baseUrl)) skipped++
                }
            }
        }
        if (pending != null) skipped++

        return Result(
            channels = builder.channels,
            skipped = skipped,
            duplicates = builder.duplicates,
            looksLikeM3u = looksLikeM3u,
        )
    }

    // ---------------------------------------------------------------------

    private class PendingEntry(
        val title: String = "",
        val attrs: Map<String, String> = emptyMap(),
    ) {
        var extGroup: String? = null
        var userAgent: String? = null
        var referrer: String? = null

        fun applyHeaderOption(key: String, value: String) {
            val v = value.trim().ifEmpty { return }
            when (key.trim().lowercase()) {
                "http-user-agent", "user-agent" -> userAgent = v
                "http-referrer", "http-referer", "referrer", "referer" -> referrer = v
            }
        }
    }

    private fun parseExtInf(line: String): PendingEntry {
        val body = line.substringAfter(':', "")
        val (attrPart, title) = splitAtTitleComma(body)
        val attrs = attrRegex.findAll(attrPart)
            .associate { it.groupValues[1].lowercase() to it.groupValues[2].trim() }
        return PendingEntry(title = title.trim(), attrs = attrs)
    }

    /** Separa atributos y título por la primera coma que no esté dentro de comillas. */
    private fun splitAtTitleComma(body: String): Pair<String, String> {
        var inQuotes = false
        body.forEachIndexed { i, c ->
            when {
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> return body.substring(0, i) to body.substring(i + 1)
            }
        }
        return body to ""
    }

    private class ChannelListBuilder {
        val channels = ArrayList<Channel>()
        var duplicates = 0
        private val seenExact = HashSet<String>()
        private val usedIds = HashMap<String, Int>()

        /** Devuelve false si la entrada no es válida (se cuenta como descartada). */
        fun add(entry: PendingEntry, rawUrl: String, baseUrl: String?): Boolean {
            // Formato Kodi: url|User-Agent=xxx&Referer=yyy
            val urlPart = rawUrl.substringBefore('|').trim()
            val kodiHeaders = rawUrl.substringAfter('|', "")
            if (kodiHeaders.isNotEmpty()) {
                kodiHeaders.split('&').forEach { pair ->
                    val key = pair.substringBefore('=')
                    val value = decode(pair.substringAfter('=', ""))
                    entry.applyHeaderOption(key, value)
                }
            }

            val url = resolveHttpUrl(urlPart, baseUrl) ?: return false

            val attrs = entry.attrs
            val name = entry.title
                .ifEmpty { attrs["tvg-name"].orEmpty() }
                .ifEmpty { fallbackName(url) }

            if (!seenExact.add("$name\u0000$url")) {
                duplicates++
                return true // no es un error: simplemente ya estaba
            }

            val groups = (attrs["group-title"]?.takeIf { it.isNotBlank() } ?: entry.extGroup)
                ?.split(';')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                .orEmpty()

            val tvgId = attrs["tvg-id"]?.takeIf { it.isNotBlank() }
            channels += Channel(
                id = uniqueId(baseId(tvgId, name, url)),
                name = name,
                url = url,
                groups = groups,
                logo = attrs["tvg-logo"]?.let { resolveHttpUrl(it, baseUrl) },
                tvgId = tvgId,
                countries = countriesFrom(attrs["tvg-country"], tvgId),
                language = attrs["tvg-language"]?.takeIf { it.isNotBlank() },
                userAgent = entry.userAgent,
                referrer = entry.referrer,
            )
            return true
        }

        /**
         * Id base: con tvg-id se usa tvg-id + nombre (sobrevive a cambios de dirección del
         * emisor); sin tvg-id, la dirección. Si aun así se repite, se añade un sufijo #n.
         */
        private fun baseId(tvgId: String?, name: String, url: String): String =
            if (tvgId != null) "tvg:$tvgId|$name" else "url:$url"

        private fun uniqueId(base: String): String {
            val count = usedIds.getOrDefault(base, 0) + 1
            usedIds[base] = count
            return if (count == 1) base else "$base#$count"
        }
    }

    /**
     * Países declarados en `tvg-country` (separados por `;` o `,`) o, si no hay, el país de
     * origen que iptv-org codifica en el tvg-id: `Nombre.es@SD` → ES.
     */
    private fun countriesFrom(tvgCountry: String?, tvgId: String?): List<String> {
        val declared = tvgCountry
            ?.split(';', ',')
            ?.mapNotNull(::normalizeCountry)
            ?.distinct()
            .orEmpty()
        if (declared.isNotEmpty()) return declared
        val suffix = tvgId?.substringBefore('@')?.substringAfterLast('.', "")
        return listOfNotNull(suffix?.takeIf { it.length == 2 }?.let(::normalizeCountry))
    }

    /**
     * Lee una lista agrupada por país (`index.country.m3u` de iptv-org: el group-title es el
     * país de emisión) y devuelve dirección del stream → países. Solo lee lo imprescindible.
     */
    fun parseCountryIndex(lines: Sequence<String>): Map<String, List<String>> {
        val result = HashMap<String, MutableList<String>>()
        var pendingCountry: String? = null
        for (raw in lines) {
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val group = GROUP_TITLE.find(line)?.groupValues?.get(1)
                    pendingCountry = normalizeCountry(group)
                }
                line.isEmpty() || line.startsWith("#") -> Unit
                else -> {
                    val country = pendingCountry ?: continue
                    pendingCountry = null
                    val list = result.getOrPut(line.substringBefore('|').trim()) { ArrayList(1) }
                    if (country !in list) list += country
                }
            }
        }
        return result
    }

    /** Sustituye los países de cada canal por los de emisión, cuando el índice los conoce. */
    fun applyBroadcastCountries(
        channels: List<Channel>,
        countriesByUrl: Map<String, List<String>>,
    ): List<Channel> =
        if (countriesByUrl.isEmpty()) {
            channels
        } else {
            channels.map { ch -> countriesByUrl[ch.url]?.let { ch.copy(countries = it) } ?: ch }
        }

    private val GROUP_TITLE = Regex("""group-title\s*=\s*"([^"]*)"""")

    private fun resolveHttpUrl(raw: String, baseUrl: String?): String? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        if (isHttp(value)) return value
        if (value.contains("://")) return null // rtmp://, rtsp://, udp://… no admitidos
        if (baseUrl == null) return null
        return runCatching { URI(baseUrl).resolve(value.replace(" ", "%20")).toString() }
            .getOrNull()
            ?.takeIf(::isHttp)
    }

    private fun isHttp(value: String): Boolean =
        value.startsWith("http://", ignoreCase = true) || value.startsWith("https://", ignoreCase = true)

    private fun fallbackName(url: String): String =
        runCatching { URI(url.substringBefore('?')).path }.getOrNull()
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            ?.takeIf { it.isNotBlank() }
            ?: runCatching { URI(url).host }.getOrNull()
            ?: url

    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
}
