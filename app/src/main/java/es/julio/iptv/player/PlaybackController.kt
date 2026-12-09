package es.julio.iptv.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import es.julio.iptv.R
import es.julio.iptv.data.Channel

/**
 * Envuelve un único ExoPlayer para la pantalla de reproducción:
 * - cabeceras por canal (User-Agent / Referer) y redirecciones http↔https;
 * - foco de audio (se pausa con llamadas u otras apps) y pausa al desconectar auriculares;
 * - recuperación automática de directos que se quedan atrás (BEHIND_LIVE_WINDOW);
 * - reintento como HLS cuando la dirección no indica el formato;
 * - parada al pasar a segundo plano y reanudación al volver.
 */
@OptIn(UnstableApi::class)
class PlaybackController(context: Context) {

    private val appContext = context.applicationContext

    val player: ExoPlayer = ExoPlayer.Builder(appContext)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    /** Mensaje de error a mostrar, o null si no hay error. */
    @get:StringRes
    var errorMessage: Int? by mutableStateOf(null)
        private set

    private var channel: Channel? = null
    private var triedAsHls = false
    private var resumeOnStart = false

    private val listener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            val current = channel ?: return
            when {
                error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> {
                    player.seekToDefaultPosition()
                    player.prepare()
                }
                !triedAsHls && error.errorCode in RETRY_AS_HLS && !looksLikeHls(current.url) -> {
                    triedAsHls = true
                    prepare(current, forceHls = true)
                }
                else -> errorMessage = messageFor(error)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) errorMessage = null
        }
    }

    init {
        player.addListener(listener)
    }

    fun play(target: Channel) {
        channel = target
        triedAsHls = false
        errorMessage = null
        prepare(target, forceHls = false)
    }

    fun retry() {
        channel?.let(::play)
    }

    /** Al pasar a segundo plano: libera red y decodificador, pero recuerda el canal. */
    fun onStop() {
        resumeOnStart = player.playWhenReady && channel != null
        player.stop()
    }

    fun onStart() {
        if (resumeOnStart && errorMessage == null) {
            player.prepare()
            player.playWhenReady = true
        }
        resumeOnStart = false
    }

    fun release() {
        player.removeListener(listener)
        player.release()
    }

    private fun prepare(target: Channel, forceHls: Boolean) {
        try {
            player.setMediaSource(buildMediaSource(target, forceHls))
            player.prepare()
            player.playWhenReady = true
        } catch (e: Exception) {
            // Por ejemplo, un formato sin módulo de Media3 (SmoothStreaming).
            errorMessage = R.string.err_play_format
        }
    }

    private fun buildMediaSource(target: Channel, forceHls: Boolean): MediaSource {
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        target.userAgent?.let(http::setUserAgent)
        target.referrer?.let { http.setDefaultRequestProperties(mapOf("Referer" to it)) }

        val item = MediaItem.Builder()
            .setUri(target.url)
            .setMediaId(target.id)
            .apply { if (forceHls) setMimeType(MimeTypes.APPLICATION_M3U8) }
            .build()

        return DefaultMediaSourceFactory(DefaultDataSource.Factory(appContext, http))
            .createMediaSource(item)
    }

    private companion object {
        val RETRY_AS_HLS = setOf(
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        )

        fun looksLikeHls(url: String): Boolean =
            url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)

        @StringRes
        fun messageFor(error: PlaybackException): Int = when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            -> R.string.err_play_network

            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
                val status = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
                if (status == 401 || status == 403) R.string.err_play_forbidden else R.string.err_play_unavailable
            }

            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
            -> R.string.err_play_unavailable

            PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
            -> R.string.err_play_forbidden

            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
            -> R.string.err_play_format

            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            -> R.string.err_play_decoder

            else -> R.string.err_play_generic
        }
    }
}
