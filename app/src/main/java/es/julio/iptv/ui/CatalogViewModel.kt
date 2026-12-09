package es.julio.iptv.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.julio.iptv.IptvApplication
import es.julio.iptv.data.Channel
import es.julio.iptv.data.ChannelFilter
import es.julio.iptv.data.CountryCount
import es.julio.iptv.data.CountryIndex
import es.julio.iptv.data.DEFAULT_PLAYLIST_URL
import es.julio.iptv.data.Playlist
import es.julio.iptv.data.PlaylistException
import es.julio.iptv.data.PlaylistRepository
import es.julio.iptv.data.PreferencesStore
import es.julio.iptv.data.collectGroups
import es.julio.iptv.data.filterChannels
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Canales congelados al abrir el reproductor + posición actual (para el zapping). */
data class PlayerSession(val channels: List<Channel>, val index: Int) {
    val current: Channel get() = channels[index]
    val hasPrevious: Boolean get() = index > 0
    val hasNext: Boolean get() = index < channels.lastIndex
}

data class CatalogUiState(
    val isLoading: Boolean = false,
    /** Error de la última carga; puede coexistir con datos guardados. */
    val error: PlaylistException? = null,
    val hasData: Boolean = false,
    val totalCount: Int = 0,
    val visible: List<Channel> = emptyList(),
    val groups: List<String> = emptyList(),
    val hasUngrouped: Boolean = false,
    val filter: ChannelFilter = ChannelFilter.All,
    /** País elegido (código ISO o INT), o null para todos. */
    val country: String? = null,
    /** Países de la lista con su número de canales, de más a menos. */
    val countries: List<CountryCount> = emptyList(),
    /** Búsqueda ya aplicada (con debounce). */
    val appliedQuery: String = "",
    val favorites: Set<String> = emptySet(),
)

/** Lista cargada con los datos derivados que no cambian al buscar o filtrar. */
private data class LoadedCatalog(
    val playlist: Playlist,
    val groups: List<String>,
    val hasUngrouped: Boolean,
    val countryIndex: CountryIndex,
) {
    /** Canales del país elegido (búsqueda directa en el índice) o todos. */
    fun channelsFor(country: String?): List<Channel> =
        if (country == null) playlist.channels else countryIndex[country]
}

@OptIn(FlowPreview::class)
class CatalogViewModel(
    private val repository: PlaylistRepository,
    private val prefs: PreferencesStore,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val catalog = MutableStateFlow<LoadedCatalog?>(null)
    private val loading = MutableStateFlow(false)
    private val error = MutableStateFlow<PlaylistException?>(null)
    private val favorites = MutableStateFlow(prefs.favorites())

    /** Texto del buscador sin retraso (para el campo de texto). */
    val query: StateFlow<String> = savedState.getStateFlow(KEY_QUERY, "")
    private val filter = savedState.getStateFlow(KEY_FILTER, ChannelFilter.All.encode())
        .map { ChannelFilter.decode(it) }
    private val country = savedState.getStateFlow<String?>(KEY_COUNTRY, prefs.selectedCountry)
    private val selection = combine(filter, country) { f, c -> f to c }

    private val _session = MutableStateFlow<PlayerSession?>(null)
    val session: StateFlow<PlayerSession?> = _session.asStateFlow()

    private val _sourceUrl = MutableStateFlow(prefs.playlistUrl)
    val sourceUrl: StateFlow<String> = _sourceUrl.asStateFlow()

    private val status = combine(loading, error) { isLoading, err -> isLoading to err }

    /**
     * Búsqueda y filtrado fuera del hilo principal, con 250 ms de espera al escribir.
     * Con un país elegido se parte solo de sus canales (índice), y los grupos que se
     * muestran son los de ese país.
     */
    val uiState: StateFlow<CatalogUiState> = combine(
        catalog,
        query.debounce { if (it.isEmpty()) 0L else 250L },
        selection,
        favorites,
        status,
    ) { loaded, q, (f, c), favs, (isLoading, err) ->
        val scope = loaded?.channelsFor(c).orEmpty()
        CatalogUiState(
            isLoading = isLoading,
            error = err,
            hasData = loaded != null,
            totalCount = loaded?.playlist?.channels?.size ?: 0,
            visible = filterChannels(scope, q, f, favs),
            groups = when {
                loaded == null -> emptyList()
                c == null -> loaded.groups
                else -> collectGroups(scope)
            },
            hasUngrouped = if (c == null) loaded?.hasUngrouped == true else scope.any { it.groups.isEmpty() },
            filter = f,
            country = c,
            countries = loaded?.countryIndex?.counts.orEmpty(),
            appliedQuery = q,
            favorites = favs,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatalogUiState(isLoading = true))

    private var loadJob: Job? = null

    init {
        refresh(force = false)
    }

    /**
     * Carga la lista. Muestra primero la guardada (si hay) y luego descarga, salvo que la
     * guardada sea reciente y no se fuerce. Solo hay una carga activa a la vez.
     */
    fun refresh(force: Boolean = true) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val job = coroutineContext[Job]
            val url = _sourceUrl.value
            loading.value = true
            error.value = null
            try {
                if (catalog.value?.playlist?.sourceUrl != url) {
                    repository.loadCached(url)?.let { applyPlaylist(it) }
                }
                val age = repository.cacheAgeMillis(url)
                val isFresh = catalog.value != null && age != null && age < PlaylistRepository.FRESH_FOR_MILLIS
                if (force || !isFresh) {
                    applyPlaylist(repository.download(url))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: PlaylistException) {
                error.value = e
            } catch (e: Exception) {
                error.value = PlaylistException(PlaylistException.Kind.UNKNOWN, cause = e)
            } finally {
                if (loadJob === job) loading.value = false
            }
        }
    }

    private suspend fun applyPlaylist(playlist: Playlist) {
        val loaded = withContext(Dispatchers.Default) {
            LoadedCatalog(
                playlist = playlist,
                groups = collectGroups(playlist.channels),
                hasUngrouped = playlist.channels.any { it.groups.isEmpty() },
                countryIndex = CountryIndex(playlist.channels),
            )
        }
        favorites.value = prefs.migrateLegacyFavorites(playlist.channels)
        // Si el país guardado no existe en esta lista, se vuelve a "todos".
        country.value?.let { if (it !in loaded.countryIndex) setCountry(null) }
        catalog.value = loaded
        restoreSessionIfNeeded(playlist.channels)
    }

    /** Tras la muerte del proceso, vuelve a abrir el canal que se estaba viendo. */
    private fun restoreSessionIfNeeded(channels: List<Channel>) {
        val id = savedState.get<String>(KEY_CHANNEL) ?: return
        if (_session.value != null) return
        val scope = catalog.value?.channelsFor(country.value) ?: channels
        val list = filterChannels(
            scope,
            query.value,
            ChannelFilter.decode(savedState.get<String>(KEY_FILTER)),
            favorites.value,
        )
        val index = list.indexOfFirst { it.id == id }
        if (index >= 0) {
            _session.value = PlayerSession(list, index)
        } else {
            savedState.remove<String>(KEY_CHANNEL)
        }
    }

    fun onQueryChange(value: String) {
        savedState[KEY_QUERY] = value
    }

    fun onFilterChange(value: ChannelFilter) {
        savedState[KEY_FILTER] = value.encode()
    }

    /**
     * Elige país (null = todos). Si el grupo activo no existe en ese país, vuelve a "Todos"
     * para no dejar la lista vacía sin motivo aparente.
     */
    fun onCountryChange(code: String?) {
        setCountry(code)
        val current = ChannelFilter.decode(savedState.get<String>(KEY_FILTER))
        val loaded = catalog.value ?: return
        val scope = loaded.channelsFor(code)
        val stillValid = when (current) {
            is ChannelFilter.Group -> scope.any { current.name in it.groups }
            ChannelFilter.Ungrouped -> scope.any { it.groups.isEmpty() }
            else -> true
        }
        if (!stillValid) onFilterChange(ChannelFilter.All)
    }

    private fun setCountry(code: String?) {
        // set (no remove): remove() desconecta el StateFlow de la clave.
        savedState[KEY_COUNTRY] = code
        prefs.selectedCountry = code
    }

    fun toggleFavorite(channelId: String) {
        val updated = favorites.value.toMutableSet().apply {
            if (!add(channelId)) remove(channelId)
        }
        favorites.value = updated
        prefs.saveFavorites(updated)
    }

    fun openChannel(channel: Channel) {
        val list = uiState.value.visible
        val index = list.indexOfFirst { it.id == channel.id }
        if (index >= 0) setSession(PlayerSession(list, index))
    }

    fun next() {
        val s = _session.value ?: return
        if (s.hasNext) setSession(s.copy(index = s.index + 1))
    }

    fun previous() {
        val s = _session.value ?: return
        if (s.hasPrevious) setSession(s.copy(index = s.index - 1))
    }

    fun closePlayer() {
        _session.value = null
        savedState.remove<String>(KEY_CHANNEL)
    }

    /** Cambia la lista M3U; null vuelve a la predeterminada. */
    fun changeSource(url: String?) {
        val target = url?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_PLAYLIST_URL
        if (target == _sourceUrl.value) return
        prefs.playlistUrl = target
        _sourceUrl.value = target
        catalog.value = null
        savedState[KEY_FILTER] = ChannelFilter.All.encode()
        refresh(force = true)
    }

    private fun setSession(session: PlayerSession) {
        _session.value = session
        savedState[KEY_CHANNEL] = session.current.id
    }

    companion object {
        private const val KEY_QUERY = "query"
        private const val KEY_FILTER = "filter"
        private const val KEY_CHANNEL = "channel"
        private const val KEY_COUNTRY = "country"

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as IptvApplication
                CatalogViewModel(
                    repository = app.container.playlistRepository,
                    prefs = app.container.preferences,
                    savedState = createSavedStateHandle(),
                )
            }
        }
    }
}
