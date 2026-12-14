package es.julio.iptv.data

import es.julio.iptv.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Playlist(
    val sourceUrl: String,
    val channels: List<Channel>,
    val skipped: Int,
    val fetchedAtMillis: Long,
    val fromCache: Boolean,
)

class PlaylistException(val kind: Kind, val httpCode: Int = 0, cause: Throwable? = null) :
    Exception(kind.name, cause) {
    enum class Kind { NETWORK, HTTP, INVALID, TOO_LARGE, UNKNOWN }
}

/**
 * Descarga, valida y guarda en disco la lista de canales.
 *
 * - La descarga va a un archivo temporal y solo sustituye a la caché si el contenido
 *   es una lista M3U con canales. Una respuesta inválida (un HTML con código 200, por
 *   ejemplo) nunca borra la última lista buena.
 * - Tiempos máximos de conexión y lectura, tamaño máximo y redirecciones http↔https.
 * - Todo el trabajo se hace fuera del hilo principal.
 */
class PlaylistRepository(
    private val directory: File,
    private val prefs: PreferencesStore,
) {
    private val cacheFile get() = File(directory, "playlist.m3u")
    private val countryCacheFile get() = File(directory, "countries.m3u")

    /** Lista guardada, si corresponde a [sourceUrl]. */
    suspend fun loadCached(sourceUrl: String): Playlist? = withContext(Dispatchers.Default) {
        val file = cacheFile
        if (!file.exists() || prefs.cachedSourceUrl != sourceUrl) return@withContext null
        val result = runCatching { parsePlaylist(file, sourceUrl) }.getOrNull()
            ?: return@withContext null
        if (result.channels.isEmpty()) return@withContext null
        val channels = withBroadcastCountries(ContentPolicy.apply(result.channels, BuildConfig.HIDE_SPORTS), sourceUrl, countryCacheFile)
        Playlist(sourceUrl, channels, result.skipped, prefs.cachedAtMillis, fromCache = true)
    }

    /** Antigüedad de la caché; null si falta algo (por ejemplo, el índice de países tras actualizar). */
    fun cacheAgeMillis(sourceUrl: String): Long? =
        if (
            prefs.cachedSourceUrl == sourceUrl &&
            cacheFile.exists() &&
            (countryIndexUrlFor(sourceUrl) == null || countryCacheFile.exists())
        ) {
            System.currentTimeMillis() - prefs.cachedAtMillis
        } else {
            null
        }

    /**
     * Descarga [sourceUrl] y, si es una lista de iptv-org, a la vez su índice por país de
     * emisión. Lanza [PlaylistException] si la lista principal falla o no es válida; si solo
     * falla el índice de países, se usa el último guardado (o el país del tvg-id).
     */
    suspend fun download(sourceUrl: String): Playlist = withContext(Dispatchers.IO) {
        directory.mkdirs()
        val temp = File(directory, "playlist.download")
        val countryTemp = File(directory, "countries.download")
        val companionUrl = countryIndexUrlFor(sourceUrl)
        try {
            val companion = companionUrl?.let { url ->
                async { runCatching { fetchToFile(url, countryTemp) }.isSuccess }
            }
            fetchToFile(sourceUrl, temp)
            val result = withContext(Dispatchers.Default) { parsePlaylist(temp, sourceUrl) }
            if (!result.looksLikeM3u || result.channels.isEmpty()) {
                throw PlaylistException(PlaylistException.Kind.INVALID)
            }
            val companionOk = companion?.await() == true
            ensureActive()

            replaceFile(temp, cacheFile)
            if (companionOk) replaceFile(countryTemp, countryCacheFile)
            val now = System.currentTimeMillis()
            prefs.cachedSourceUrl = sourceUrl
            prefs.cachedAtMillis = now

            val channels = withBroadcastCountries(ContentPolicy.apply(result.channels, BuildConfig.HIDE_SPORTS), sourceUrl, countryCacheFile)
            Playlist(sourceUrl, channels, result.skipped, now, fromCache = false)
        } finally {
            temp.delete()
            countryTemp.delete()
        }
    }

    private fun parsePlaylist(file: File, sourceUrl: String): M3uParser.Result =
        file.bufferedReader().useLines { M3uParser.parse(it, sourceUrl) }

    /** Aplica los países de emisión del índice guardado; si no hay o falla, deja los del tvg-id. */
    private suspend fun withBroadcastCountries(
        channels: List<Channel>,
        sourceUrl: String,
        countryFile: File,
    ): List<Channel> = withContext(Dispatchers.Default) {
        if (countryIndexUrlFor(sourceUrl) == null || !countryFile.exists()) return@withContext channels
        val index = runCatching {
            countryFile.bufferedReader().useLines { M3uParser.parseCountryIndex(it) }
        }.getOrDefault(emptyMap())
        M3uParser.applyBroadcastCountries(channels, index)
    }

    private fun replaceFile(source: File, target: File) {
        if (!source.renameTo(target)) source.copyTo(target, overwrite = true)
    }

    private fun fetchToFile(sourceUrl: String, target: File) {
        var url = sourceUrl
        repeat(MAX_REDIRECTS + 1) {
            val connection = try {
                (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = false // se siguen a mano para permitir http↔https
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "*/*")
                }
            } catch (e: Exception) {
                throw PlaylistException(PlaylistException.Kind.NETWORK, cause = e)
            }
            try {
                val code = try {
                    connection.responseCode
                } catch (e: IOException) {
                    throw PlaylistException(PlaylistException.Kind.NETWORK, cause = e)
                }
                when (code) {
                    in 300..399 -> {
                        val location = connection.getHeaderField("Location")
                            ?: throw PlaylistException(PlaylistException.Kind.HTTP, code)
                        url = URL(URL(url), location).toString()
                        return@repeat
                    }
                    !in 200..299 -> throw PlaylistException(PlaylistException.Kind.HTTP, code)
                }
                val declared = connection.contentLengthLong
                if (declared > MAX_BYTES) throw PlaylistException(PlaylistException.Kind.TOO_LARGE)
                try {
                    connection.inputStream.use { input ->
                        target.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var total = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                total += read
                                if (total > MAX_BYTES) {
                                    throw PlaylistException(PlaylistException.Kind.TOO_LARGE)
                                }
                                output.write(buffer, 0, read)
                            }
                        }
                    }
                } catch (e: IOException) {
                    throw PlaylistException(PlaylistException.Kind.NETWORK, cause = e)
                }
                return
            } finally {
                connection.disconnect()
            }
        }
        throw PlaylistException(PlaylistException.Kind.NETWORK) // demasiadas redirecciones
    }

    companion object {
        private const val IPTV_ORG_BASE = "https://iptv-org.github.io/iptv/"
        const val COUNTRY_INDEX_URL = IPTV_ORG_BASE + "index.country.m3u"

        /**
         * Índice de países de emisión que corresponde a una lista: solo para las listas de
         * iptv-org (todas comparten direcciones con index.country.m3u).
         */
        fun countryIndexUrlFor(sourceUrl: String): String? =
            COUNTRY_INDEX_URL.takeIf {
                sourceUrl.startsWith(IPTV_ORG_BASE) &&
                    sourceUrl.endsWith(".m3u") &&
                    sourceUrl != COUNTRY_INDEX_URL
            }

        /** Si la caché es más reciente que esto, no se vuelve a descargar al abrir la app. */
        const val FRESH_FOR_MILLIS = 6 * 60 * 60 * 1000L
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val MAX_BYTES = 50L * 1024 * 1024
        private const val MAX_REDIRECTS = 5
        const val USER_AGENT = "IptvAndroid/1.1 (Android)"
    }
}
