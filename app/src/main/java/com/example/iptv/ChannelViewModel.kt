package com.example.iptv

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

const val PLAYLIST_URL = "https://iptv-org.github.io/iptv/index.m3u"
const val ALL = "Todos"
const val FAVS = "Favoritos"

class ChannelViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("iptv", Context.MODE_PRIVATE)

    private val _all = MutableStateFlow<List<Channel>>(emptyList())
    private val _query = MutableStateFlow("")
    private val _group = MutableStateFlow(ALL)
    private val _favorites = MutableStateFlow(
        prefs.getStringSet(KEY_FAVS, emptySet()).orEmpty().toSet()
    )
    private val _loading = MutableStateFlow(false)
    private val _error = MutableStateFlow<String?>(null)

    val query: StateFlow<String> = _query.asStateFlow()
    val group: StateFlow<String> = _group.asStateFlow()
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()
    val loading: StateFlow<Boolean> = _loading.asStateFlow()
    val error: StateFlow<String?> = _error.asStateFlow()

    val groups: StateFlow<List<String>> = _all.map { list ->
        listOf(ALL, FAVS) + list.map { it.group }.distinct().sorted()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, listOf(ALL, FAVS))

    val visible: StateFlow<List<Channel>> = combine(_all, _query, _group, _favorites) { list, q, g, favs ->
        list.filter { ch ->
            val groupOk = g == ALL || (g == FAVS && ch.url in favs) || ch.group == g
            val queryOk = q.isBlank() || ch.name.contains(q, ignoreCase = true)
            groupOk && queryOk
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            try {
                val text = withContext(Dispatchers.IO) {
                    URL(PLAYLIST_URL).openStream().bufferedReader().use { it.readText() }
                }
                _all.value = M3uParser.parse(text)
            } catch (e: Exception) {
                _error.value = e.message ?: "No se pudo descargar la lista"
            } finally {
                _loading.value = false
            }
        }
    }

    fun setQuery(value: String) { _query.value = value }

    fun setGroup(value: String) { _group.value = value }

    fun toggleFavorite(url: String) {
        val updated = _favorites.value.toMutableSet().apply {
            if (!add(url)) remove(url)
        }
        _favorites.value = updated
        prefs.edit().putStringSet(KEY_FAVS, updated).apply()
    }

    companion object {
        private const val KEY_FAVS = "favorites"
    }
}
