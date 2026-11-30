package com.example.iptv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    IptvApp()
                }
            }
        }
    }
}

@Composable
fun IptvApp(vm: ChannelViewModel = viewModel()) {
    val visible by vm.visible.collectAsState()
    val groups by vm.groups.collectAsState()
    val query by vm.query.collectAsState()
    val group by vm.group.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val loading by vm.loading.collectAsState()
    val error by vm.error.collectAsState()

    // Sesión de reproducción: lista congelada + índice actual (para zapping)
    var session by remember { mutableStateOf<Pair<List<Channel>, Int>?>(null) }

    BackHandler(enabled = session != null) { session = null }

    val current = session
    if (current != null) {
        PlayerScreen(
            list = current.first,
            index = current.second,
            onIndex = { session = current.first to it },
            onClose = { session = null }
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Text(
            text = "Canales (${visible.size})",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(16.dp)
        )

        OutlinedTextField(
            value = query,
            onValueChange = vm::setQuery,
            singleLine = true,
            label = { Text("Buscar canal") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )

        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(groups) { g ->
                FilterChip(
                    selected = g == group,
                    onClick = { vm.setGroup(g) },
                    label = { Text(g) }
                )
            }
        }

        when {
            loading -> Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator()
                Text("Descargando lista de canales…", modifier = Modifier.padding(top = 12.dp))
            }

            error != null -> Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Error: $error")
                Button(onClick = { vm.load() }, modifier = Modifier.padding(top = 12.dp)) {
                    Text("Reintentar")
                }
            }

            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(visible, key = { _, ch -> ch.url }) { index, ch ->
                    ChannelRow(
                        channel = ch,
                        isFavorite = ch.url in favorites,
                        onPlay = { session = visible to index },
                        onToggleFavorite = { vm.toggleFavorite(ch.url) }
                    )
                }
            }
        }
    }
}

@Composable
fun ChannelRow(
    channel: Channel,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (channel.logo != null) {
            AsyncImage(
                model = channel.logo,
                contentDescription = null,
                modifier = Modifier.size(44.dp)
            )
        } else {
            Text("📺", modifier = Modifier.width(44.dp))
        }

        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = channel.group,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        TextButton(onClick = onToggleFavorite) {
            Text(if (isFavorite) "★" else "☆", style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
fun PlayerScreen(
    list: List<Channel>,
    index: Int,
    onIndex: (Int) -> Unit,
    onClose: () -> Unit
) {
    val channel = list[index]
    val context = androidx.compose.ui.platform.LocalContext.current

    val player = remember { ExoPlayer.Builder(context).build() }
    var error by remember { mutableStateOf<String?>(null) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(err: PlaybackException) {
                error = err.errorCodeName
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(channel.url) {
        error = null
        player.setMediaItem(MediaItem.fromUri(channel.url))
        player.prepare()
        player.playWhenReady = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
    ) {
        AndroidView(
            factory = { ctx -> PlayerView(ctx).apply { this.player = player } },
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
        )

        Column(modifier = Modifier.padding(16.dp)) {
            Text(channel.name, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${index + 1} / ${list.size} · ${channel.group}", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            error?.let { Text("Error de reproducción: $it", color = Color(0xFFFF8A80), modifier = Modifier.padding(top = 8.dp)) }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Button(onClick = { onIndex(index - 1) }, enabled = index > 0) { Text("◀ Anterior") }
            Button(onClick = { onIndex(index + 1) }, enabled = index < list.lastIndex) { Text("Siguiente ▶") }
        }

        TextButton(onClick = onClose, modifier = Modifier.padding(16.dp)) {
            Text("Volver a la lista", color = Color.White)
        }
    }
}
