package es.julio.iptv.player

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import es.julio.iptv.R
import es.julio.iptv.ui.FavoriteToggle
import es.julio.iptv.ui.PlayerSession

private val ErrorColor = Color(0xFFFF8A80)

@Composable
fun PlayerScreen(
    session: PlayerSession,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val channel = session.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var forcedFullscreen by rememberSaveable { mutableStateOf(false) }

    val controller = remember { PlaybackController(context) }
    DisposableEffect(controller) {
        onDispose { controller.release() }
    }

    LaunchedEffect(channel.id) {
        controller.play(channel)
    }

    // Segundo plano: parar al salir de la app y reanudar al volver.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> controller.onStop()
                Lifecycle.Event.ON_START -> controller.onStart()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Pantalla completa forzada desde el botón (en móviles; en tablets Android 16 puede ignorarlo).
    DisposableEffect(forcedFullscreen, activity) {
        activity?.requestedOrientation = if (forcedFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    // En horizontal: modo inmersivo (oculta barras del sistema; se recuperan deslizando).
    DisposableEffect(isLandscape, activity) {
        val window = activity?.window
        if (window != null) {
            val insets = WindowCompat.getInsetsController(window, window.decorView)
            if (isLandscape) {
                insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insets.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                insets.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            window?.let {
                WindowCompat.getInsetsController(it, it.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        if (forcedFullscreen) forcedFullscreen = false else onClose()
    }

    val errorMessage = controller.errorMessage
    val groupLabel = channel.groups.joinToString(" · ").ifEmpty { stringResource(R.string.filter_ungrouped) }

    if (isLandscape) {
        var controlsVisible by remember { mutableStateOf(true) }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            VideoSurface(
                player = controller.player,
                modifier = Modifier.fillMaxSize(),
                controllerEnabled = errorMessage == null,
                onControllerVisibilityChange = { controlsVisible = it },
            )
            // Con un error, los controles propios siguen visibles para poder cambiar de canal.
            if (controlsVisible || errorMessage != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(Color(0x99000000))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(channel.name, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            stringResource(R.string.player_position, session.index + 1, session.channels.size, groupLabel),
                            color = Color.LightGray,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FavoriteToggle(isFavorite, channel.name, onToggleFavorite, inactiveColor = Color.White)
                    if (forcedFullscreen) {
                        TextButton(onClick = { forcedFullscreen = false }) {
                            Text(stringResource(R.string.player_exit_fullscreen), color = Color.White)
                        }
                    }
                }
                if (session.hasPrevious) {
                    ZapButton("◀", stringResource(R.string.player_previous_short), onPrevious, Modifier.align(Alignment.CenterStart).padding(start = 24.dp))
                }
                if (session.hasNext) {
                    ZapButton("▶", stringResource(R.string.player_next_short), onNext, Modifier.align(Alignment.CenterEnd).padding(end = 24.dp))
                }
            }
            if (errorMessage != null) {
                PlaybackErrorPanel(
                    message = errorMessage,
                    canSkip = session.hasNext,
                    onRetry = controller::retry,
                    onSkip = onNext,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                )
            }
        }
    } else {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .safeDrawingPadding(),
        ) {
            VideoSurface(
                player = controller.player,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                controllerEnabled = errorMessage == null,
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(channel.name, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            stringResource(R.string.player_position, session.index + 1, session.channels.size, groupLabel),
                            color = Color.Gray,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    FavoriteToggle(isFavorite, channel.name, onToggleFavorite, inactiveColor = Color.White)
                }

                if (errorMessage != null) {
                    PlaybackErrorPanel(
                        message = errorMessage,
                        canSkip = session.hasNext,
                        onRetry = controller::retry,
                        onSkip = onNext,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = onPrevious, enabled = session.hasPrevious, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.player_previous))
                    }
                    Button(onClick = onNext, enabled = session.hasNext, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.player_next))
                    }
                }
                OutlinedButton(onClick = { forcedFullscreen = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.player_fullscreen))
                }
                TextButton(onClick = onClose) {
                    Text(stringResource(R.string.player_back), color = Color.White)
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(
    player: Player,
    modifier: Modifier,
    /** false mientras hay un error: los controles del reproductor (▶) no se muestran detrás del panel. */
    controllerEnabled: Boolean = true,
    onControllerVisibilityChange: (Boolean) -> Unit = {},
) {
    val onVisibility by rememberUpdatedState(onControllerVisibilityChange)
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                keepScreenOn = true
                setShowNextButton(false)
                setShowPreviousButton(false)
                setShowFastForwardButton(false)
                setShowRewindButton(false)
                setControllerVisibilityListener(
                    PlayerView.ControllerVisibilityListener { visibility ->
                        onVisibility(visibility == View.VISIBLE)
                    },
                )
            }
        },
        update = { view ->
            if (view.player !== player) view.player = player
            if (view.useController != controllerEnabled) {
                if (!controllerEnabled) view.hideController()
                view.useController = controllerEnabled
            }
        },
        onRelease = { view -> view.player = null },
        modifier = modifier,
    )
}

@Composable
private fun ZapButton(symbol: String, label: String, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier = modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(Color(0x99000000))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = Color.White, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun PlaybackErrorPanel(
    @StringRes message: Int,
    canSkip: Boolean,
    onRetry: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(Color(0xFF2B2B2B), RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(message), color = ErrorColor, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
            if (canSkip) {
                OutlinedButton(onClick = onSkip) { Text(stringResource(R.string.player_skip), color = Color.White) }
            }
        }
    }
}
