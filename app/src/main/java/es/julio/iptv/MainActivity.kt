package es.julio.iptv

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.julio.iptv.player.PlayerScreen
import es.julio.iptv.ui.CatalogScreen
import es.julio.iptv.ui.CatalogViewModel
import es.julio.iptv.ui.IptvTheme

class MainActivity : ComponentActivity() {

    private val viewModel: CatalogViewModel by viewModels { CatalogViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // La app usa siempre tema oscuro: iconos claros en las barras del sistema.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            IptvTheme {
                Surface(Modifier.fillMaxSize()) {
                    IptvRoot(viewModel)
                }
            }
        }
    }
}

@Composable
private fun IptvRoot(viewModel: CatalogViewModel) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Vive aquí para conservar la posición de la lista al volver del reproductor.
    val listState = rememberLazyListState()
    LaunchedEffect(state.filter, state.appliedQuery) {
        if (listState.firstVisibleItemIndex > 0) listState.scrollToItem(0)
    }

    val current = session
    if (current != null) {
        val channelId = current.current.id
        PlayerScreen(
            session = current,
            isFavorite = channelId in state.favorites,
            onToggleFavorite = { viewModel.toggleFavorite(channelId) },
            onPrevious = viewModel::previous,
            onNext = viewModel::next,
            onClose = viewModel::closePlayer,
        )
    } else {
        CatalogScreen(viewModel = viewModel, listState = listState)
    }
}
