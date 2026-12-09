package es.julio.iptv.data

import android.content.SharedPreferences
import androidx.core.content.edit

const val DEFAULT_PLAYLIST_URL = "https://iptv-org.github.io/iptv/index.m3u"

/**
 * Preferencias de la app: lista elegida, favoritos y metadatos de la caché.
 * Encapsula SharedPreferences para poder migrar el formato sin tocar la UI.
 */
class PreferencesStore(private val prefs: SharedPreferences) {

    var playlistUrl: String
        get() = prefs.getString(KEY_PLAYLIST_URL, null) ?: DEFAULT_PLAYLIST_URL
        set(value) = prefs.edit { putString(KEY_PLAYLIST_URL, value) }

    fun favorites(): Set<String> =
        prefs.getStringSet(KEY_FAVORITES, emptySet()).orEmpty().toSet()

    fun saveFavorites(ids: Set<String>) = prefs.edit { putStringSet(KEY_FAVORITES, ids) }

    /**
     * La versión 1.0 guardaba los favoritos por dirección del stream. Convierte esas
     * entradas al id del canal cuando la dirección sigue existiendo en la lista.
     * Las que ya no existen se conservan por si vuelven a aparecer.
     */
    fun migrateLegacyFavorites(channels: List<Channel>): Set<String> {
        val current = favorites()
        val legacy = current.filter { it.startsWith("http://") || it.startsWith("https://") }
        if (legacy.isEmpty()) return current
        val idByUrl = channels.associate { it.url to it.id }
        val migrated = current.map { idByUrl[it] ?: it }.toSet()
        if (migrated != current) saveFavorites(migrated)
        return migrated
    }

    /** Último país elegido en el filtro (código ISO), o null para todos. */
    var selectedCountry: String?
        get() = prefs.getString(KEY_COUNTRY, null)
        set(value) = prefs.edit { putString(KEY_COUNTRY, value) }

    var cachedSourceUrl: String?
        get() = prefs.getString(KEY_CACHE_SOURCE, null)
        set(value) = prefs.edit { putString(KEY_CACHE_SOURCE, value) }

    var cachedAtMillis: Long
        get() = prefs.getLong(KEY_CACHE_TIME, 0L)
        set(value) = prefs.edit { putLong(KEY_CACHE_TIME, value) }

    private companion object {
        const val KEY_PLAYLIST_URL = "playlist_url"
        const val KEY_FAVORITES = "favorites"
        const val KEY_CACHE_SOURCE = "cache_source"
        const val KEY_CACHE_TIME = "cache_time"
        const val KEY_COUNTRY = "country"
    }
}
