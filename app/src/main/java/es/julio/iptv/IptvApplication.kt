package es.julio.iptv

import android.app.Application
import android.content.Context
import es.julio.iptv.data.PlaylistRepository
import es.julio.iptv.data.PreferencesStore
import java.io.File

/** Inyección de dependencias manual: suficiente para el tamaño de la app. */
class IptvApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(context: Context) {
    val preferences = PreferencesStore(context.getSharedPreferences("iptv", Context.MODE_PRIVATE))

    // filesDir (no cacheDir) para que Android no borre la lista y funcione sin conexión.
    val playlistRepository = PlaylistRepository(File(context.filesDir, "playlist"), preferences)
}
