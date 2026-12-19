package dev.shark.dizzer.ui

import android.content.ComponentName
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.stringResource
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.google.common.util.concurrent.ListenableFuture
import dev.shark.dizzer.data.CatalogTrack
import dev.shark.dizzer.playback.PlaybackService

/**
 * Owns the connection to the playback service; everything visual lives in
 * [DizzerApp].
 *
 * The controller is activity-scoped rather than kept in a ViewModel because it
 * has to be released when the UI goes away — the session keeps playing without
 * it, and holding one from a backgrounded app leaks a binder connection.
 */
@UnstableApi
private const val ACTION_LISTEN = "dev.shark.dizzer.LISTEN_ONLY"
private const val ACTION_TOGGLE = "dev.shark.dizzer.PIP_TOGGLE"

class MainActivity : ComponentActivity() {

    private var controller by mutableStateOf<MediaController?>(null)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controllerGeneration = 0

    /**
     * Below Android 13 nothing applies the chosen language for us, so every
     * resource this activity reads has to come from a context that carries it.
     */
    override fun attachBaseContext(base: android.content.Context) {
        val store = (base.applicationContext as dev.shark.dizzer.DizzerApplication).language
        super.attachBaseContext(store.wrap(base))
    }

    /**
     * Bumped when something asks for the player to be open — the notification,
     * for now.
     *
     * A counter rather than a flag: two taps in a row are two requests, and a
     * boolean that is already true the second time would be ignored.
     */
    private var openPlayer by mutableStateOf(0)

    /**
     * A Spotify link the app was opened with.
     *
     * Carries a number for the same reason [openPlayer] does: the same link
     * twice is two requests, and a plain string would look unchanged the second
     * time.
     */
    private var link by mutableStateOf<LinkRequest?>(null)

    /**
     * A Jam a link asked for, held until the listener says yes.
     *
     * An `ACTION_SEND` or `ACTION_VIEW` arrives without a gesture inside this
     * app, and joining changes the signed-in account's social session. A new
     * request object, rather than a boolean, makes a second link with the same
     * token a second request the composition can see.
     */
    private data class JamRequest(val token: String)

    private var pendingJam by mutableStateOf<JamRequest?>(null)

    /** The screen's fastest mode while the app is on screen; see the class. */
    private val touchRefreshRate = TouchRefreshRate(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Transparent bars; DizzerTheme sets the icon colour, because it is the
        // only place that knows whether the app is currently light or dark.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        // Only on a fresh start. Re-created — a theme or a language changed —
        // the intent is still the one that opened the app, and taking it again
        // put that link's page over whatever the listener had opened since.
        if (savedInstanceState == null) {
            if (intent?.opensPlayer() == true) {
                openPlayer++
            }
            intent?.let(::takeLink)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                dev.shark.dizzer.playback.websdk.WebSdkRecovery.setupRequests.collect { request ->
                    if (request > 0) {
                        dev.shark.dizzer.playback.websdk.WebSdkRecovery.consume(request)
                        startActivity(android.content.Intent(this@MainActivity,
                            dev.shark.dizzer.playback.websdk.WebSdkActivity::class.java)
                            .putExtra("recovery", true))
                    }
                }
            }
        }

        setContent {
            dev.shark.dizzer.ui.theme.ChosenTheme {
                DizzerApp(
                    player = controller,
                    onPlay = ::play,
                    onEnqueue = ::enqueue,
                    onEnqueueAll = ::enqueueAll,
                    openPlayer = openPlayer,
                    link = link,
                )
                // A link from outside never joins on its own. The request waits
                // here until the listener says yes, so another app cannot change
                // the signed-in account's Jam session with a share intent.
                pendingJam?.let { request ->
                    AlertDialog(
                        onDismissRequest = { pendingJam = null },
                        title = { Text(stringResource(dev.shark.dizzer.R.string.jam_join_link)) },
                        text = { Text(stringResource(dev.shark.dizzer.R.string.jam_join_confirm)) },
                        confirmButton = {
                            TextButton(onClick = {
                                pendingJam = null
                                joinJam(request.token)
                            }) {
                                Text(stringResource(dev.shark.dizzer.R.string.jam_join))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingJam = null }) {
                                Text(stringResource(dev.shark.dizzer.R.string.cancel))
                            }
                        },
                    )
                }
            }
        }
    }

    /**
     * Shrinks into a floating window when leaving the app with a video playing.
     *
     * Only then: picture-in-picture on a music player with nothing to look at
     * would be a black rectangle covering whatever the user actually left to
     * do. The aspect ratio is the video's own, so the window is the picture
     * rather than the picture letterboxed inside a window.
     */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Either kind of video: YouTube's, and the music video Spotify has for
        // a track. Leaving the app while watching one means the same thing in
        // both cases.
        val watching = dev.shark.dizzer.backend.youtube.YouTubeVideoMode.enabled.value ||
            dev.shark.dizzer.backend.spotify.SpotifyVideoMode.enabled.value
        if (!watching) return
        runCatching { enterPictureInPictureMode(pipParams()) }
    }

    /**
     * The floating window, and the one button in it.
     *
     * The button is the thing YouTube puts there: keep the sound, drop the
     * picture. Pausing to close a video is the wrong end of what the listener
     * asked for — they left the app, so the music is what they are keeping.
     */
    private fun pipParams(): android.app.PictureInPictureParams {
        val size = controller?.videoSize
        val width = size?.width?.takeIf { it > 0 } ?: 16
        val height = size?.height?.takeIf { it > 0 } ?: 9

        // Play and pause first, because that is the one control anybody
        // expects a floating video to have.
        val playing = controller?.isPlaying == true
        val transport = android.app.RemoteAction(
            android.graphics.drawable.Icon.createWithResource(
                this,
                if (playing) {
                    dev.shark.dizzer.R.drawable.ic_pip_pause
                } else {
                    dev.shark.dizzer.R.drawable.ic_pip_play
                },
            ),
            getString(if (playing) dev.shark.dizzer.R.string.pause else dev.shark.dizzer.R.string.play),
            getString(if (playing) dev.shark.dizzer.R.string.pause else dev.shark.dizzer.R.string.play),
            android.app.PendingIntent.getBroadcast(
                this,
                1,
                android.content.Intent(ACTION_TOGGLE).setPackage(packageName),
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                    android.app.PendingIntent.FLAG_IMMUTABLE,
            ),
        )

        val listen = android.app.RemoteAction(
            android.graphics.drawable.Icon.createWithResource(this, dev.shark.dizzer.R.drawable.ic_headphones),
            getString(dev.shark.dizzer.R.string.pip_listen),
            getString(dev.shark.dizzer.R.string.pip_listen),
            android.app.PendingIntent.getBroadcast(
                this,
                0,
                android.content.Intent(ACTION_LISTEN).setPackage(packageName),
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                    android.app.PendingIntent.FLAG_IMMUTABLE,
            ),
        )

        return android.app.PictureInPictureParams.Builder()
            .setAspectRatio(android.util.Rational(width, height))
            .setActions(listOf(transport, listen))
            .build()
    }

    /**
     * Told by the button above: the picture goes, the song stays.
     *
     * Registered while the activity is alive and not exported — nothing outside
     * this app has any business asking for it.
     */
    private val listenRequest = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: android.content.Intent?) {
            if (intent?.action == ACTION_TOGGLE) {
                controller?.let { if (it.isPlaying) it.pause() else it.play() }
                return
            }
            if (intent?.action != ACTION_LISTEN) return
            val at = controller?.currentPosition ?: 0L
            if (dev.shark.dizzer.backend.spotify.SpotifyVideoMode.enabled.value) {
                dev.shark.dizzer.backend.spotify.SpotifyVideoMode.listen(at)
            } else {
                controller?.let(dev.shark.dizzer.backend.youtube.YouTubeVideoMode::toggle)
            }
            // Said before finishing, and this matters: the flag is the app's,
            // not the window's, and finishing from inside a floating window
            // does not always report the window closing. Left set, the next
            // time the app was opened it drew the floating window's layout —
            // a black rectangle with a video surface and nothing else.
            dev.shark.dizzer.backend.youtube.YouTubeVideoMode.setPictureInPicture(false)

            // Closing the window rather than going back to a full screen the
            // listener has already left. The music is in the service, and it
            // carries on.
            finish()
        }
    }

    /** Whether this activity is the floating window right now. */
    private var inPictureInPicture = false

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: android.content.res.Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPictureInPicture = isInPictureInPictureMode
        dev.shark.dizzer.backend.youtube.YouTubeVideoMode.setPictureInPicture(
            isInPictureInPictureMode,
        )
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.opensPlayer()) {
            openPlayer++
        }
        takeLink(intent)
    }

    /**
     * The whole of link handling on this side: recognise it, and pass it on.
     *
     * A `singleTask` activity gets the second link through `onNewIntent` rather
     * than a new instance, so both ways in lead here.
     */
    private fun takeLink(intent: android.content.Intent) {
        // A playlist tapped on the home-screen widget, with what is needed to
        // show it before it has loaded.
        if (intent.action == dev.shark.dizzer.widget.DizzerWidget.ACTION_OPEN_PLAYLIST) {
            val uri = intent.getStringExtra(dev.shark.dizzer.widget.DizzerWidget.EXTRA_URI) ?: return
            link = LinkRequest(
                uri = uri,
                n = (link?.n ?: 0) + 1,
                name = intent.getStringExtra(dev.shark.dizzer.widget.DizzerWidget.EXTRA_NAME).orEmpty(),
                artworkUrl = intent.getStringExtra(dev.shark.dizzer.widget.DizzerWidget.EXTRA_ARTWORK),
                fromWidget = true,
            )
            return
        }
        // A Jam link shared to Dizzer ("Share" → Dizzer): the way in that needs
        // no setting changed for Dizzer to open Spotify's links.
        if (intent.action == android.content.Intent.ACTION_SEND) {
            dev.shark.dizzer.data.Jam.tokenIn(intent.getStringExtra(android.content.Intent.EXTRA_TEXT))?.let(::askToJoinJam)
            return
        }
        if (intent.action != android.content.Intent.ACTION_VIEW) return
        val uri = dev.shark.dizzer.data.SpotifyLink.parse(intent.data) ?: return
        dev.shark.dizzer.data.Jam.tokenIn(uri)?.let {
            askToJoinJam(it)
            return
        }
        link = LinkRequest(uri, (link?.n ?: 0) + 1)
    }

    /** A link asked for a Jam; hold it for the dialog rather than acting on it. */
    private fun askToJoinJam(token: String) {
        pendingJam = JamRequest(token)
    }

    /** Into the Jam a link names, saying how it went. */
    private fun joinJam(token: String) {
        lifecycleScope.launch {
            val joined = dev.shark.dizzer.data.Jam.join(token)
            android.widget.Toast.makeText(
                this@MainActivity,
                getString(if (joined) dev.shark.dizzer.R.string.jam_joined else dev.shark.dizzer.R.string.jam_join_failed),
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun android.content.Intent.opensPlayer(): Boolean =
        action == dev.shark.dizzer.playback.ACTION_OPEN_PLAYER ||
            getBooleanExtra(dev.shark.dizzer.playback.EXTRA_OPEN_PLAYER, false)

    override fun onStart() {
        touchRefreshRate.hold()
        dev.shark.dizzer.data.RemoteConnect.onAppOpened()
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            listenRequest,
            android.content.IntentFilter(ACTION_LISTEN).apply { addAction(ACTION_TOGGLE) },
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        super.onStart()
        val generation = ++controllerGeneration
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                val candidate = runCatching { future.get() }.getOrNull()
                val active = generation == controllerGeneration &&
                    lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                if (!active) {
                    candidate?.release()
                    return@addListener
                }
                controller = candidate
                // The floating window's own button has to say what it does now,
                // and the system only redraws it when the parameters are set
                // again.
                candidate?.addListener(object : androidx.media3.common.Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        if (!inPictureInPicture) return
                        runCatching { setPictureInPictureParams(pipParams()) }
                    }
                })
            },
            MoreExecutors.directExecutor(),
        )
    }

    override fun onStop() {
        touchRefreshRate.reset()
        runCatching { unregisterReceiver(listenRequest) }
        ++controllerGeneration
        controllerFuture?.cancel(false)
        controllerFuture = null
        controller?.release()
        controller = null
        super.onStop()
    }

    /** Sends the visible list to the session, starting at the tapped track. */
    private fun play(
        tracks: List<CatalogTrack>,
        index: Int,
        contextUri: String? = null,
        asContext: Boolean = false,
        contextLabel: String = "",
        /**
         * Where in the track to start, for playback that is being picked up
         * rather than begun: bringing the music back from another device is the
         * one caller that has somewhere to resume from. Starting at zero and
         * seeking afterwards is not the same thing, and sounds like it: the
         * track begins, then jumps.
         */
        positionMs: Long = 0L,
    ) {
        val player = controller ?: return

        // An episode picks up where the listener left it, from whichever list
        // it was tapped in; see EpisodeProgress.
        val tapped = tracks.getOrNull(index)
        @Suppress("NAME_SHADOWING")
        val positionMs = if (positionMs == 0L && tapped?.isEpisode == true) {
            (application as dev.shark.dizzer.DizzerApplication).episodeProgress.resumeFor(tapped)
        } else {
            positionMs
        }

        // Offline, the queue is only what can actually be played.
        //
        // The rows for the rest are already inert, so nothing here is being
        // taken away that the listener could have chosen — but a queue is not
        // only what was tapped. Left whole it would advance into a track that
        // cannot be fetched, and the silence after a downloaded song would look
        // like the download had failed rather than like the song after it was
        // never here. Files on the phone play in every mode; they were never
        // coming over the network.
        val reachable = if (!dev.shark.dizzer.playback.OfflineMode.active.value) {
            tracks
        } else {
            val here = (application as dev.shark.dizzer.DizzerApplication)
                .downloads.files.value
            tracks.filter { it.uri.startsWith("local:") || it.localFile != null || it.uri in here }
        }

        // One player plays a queue: Spotify's engine or the phone's own files,
        // not both. A Spotify playlist's local entries are Spotify's to play —
        // the engine opens the matched file between the streamed tracks — and
        // an entry with no file on this phone is left out, as the engine could
        // only skip it. The phone's own shelf plays on the files' own player.
        val local = dev.shark.dizzer.data.LocalLibrary
        val tappedLocal = tracks.getOrNull(index)?.uri?.let(local::isLocal) == true
        val playable = reachable.filter {
            local.isLocal(it.uri) == tappedLocal && (!local.isSpotifyLocal(it.uri) || it.localFile != null)
        }
        if (playable.isEmpty()) return

        // The song that was tapped keeps its place, wherever the filtering left
        // it; falling back to the top rather than to whatever now sits at the
        // old index, which would be a different song entirely.
        val wanted = tracks.getOrNull(index)?.uri
        val start = playable.indexOfFirst { it.uri == wanted }.coerceAtLeast(0)

        // Another device playing the account: the song goes there, as in
        // Spotify's own apps, rather than starting here and taking the music
        // away from it. Only when that device will not take it does it play here.
        val remote = dev.shark.dizzer.data.RemoteConnect.devices.value
            .firstOrNull { it.active && !it.isThisPhone }
        val streamable = playable.all { it.uri.startsWith("spotify:track:") || it.uri.startsWith("spotify:episode:") }
        if (remote != null && dev.shark.dizzer.data.RemoteConnect.elsewhereActive.value && streamable) {
            val from = (start - REMOTE_BEFORE).coerceAtLeast(0)
            val window = playable.subList(from, minOf(playable.size, start + REMOTE_AFTER)).map { it.uri }
            val source = contextUri?.takeIf { asContext && it.startsWith("spotify:") }
            lifecycleScope.launch {
                val sent = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        dev.shark.dizzer.playback.soloist.SoloistEngine.playListOn(remote.id, window, start - from, positionMs, source)
                    }.getOrDefault(false)
                }
                if (sent) {
                    android.util.Log.i("DizzerUi", "played on ${remote.name}: ${window.size} songs at ${start - from}")
                } else {
                    android.util.Log.w("DizzerUi", "${remote.name} would not play it; playing here")
                    playHere(player, playable, start, positionMs, contextUri, asContext, contextLabel, tappedLocal)
                }
            }
            return
        }
        playHere(player, playable, start, positionMs, contextUri, asContext, contextLabel, tappedLocal)
    }

    private fun playHere(
        player: androidx.media3.common.Player,
        playable: List<CatalogTrack>,
        start: Int,
        positionMs: Long,
        contextUri: String?,
        asContext: Boolean,
        contextLabel: String,
        tappedLocal: Boolean,
    ) {
        player.setMediaItems(
            // The phone's files out of a Spotify playlist are not that
            // playlist to the engine, which would load the context from
            // Spotify and play its tracks instead.
            playable.map {
                val spotifyContext = tappedLocal && contextUri?.startsWith("spotify:") == true
                toMediaItem(it, contextUri.takeUnless { spotifyContext }, asContext && !spotifyContext, contextLabel)
            },
            start,
            positionMs,
        )
        player.prepare()
        player.play()
    }

    /**
     * Appends one track to the end of the queue.
     *
     * Starts playback when nothing is loaded: queueing onto an idle player and
     * having nothing happen reads as the gesture having failed.
     */
    private fun enqueue(track: CatalogTrack) {
        val player = controller ?: return
        val wasEmpty = player.mediaItemCount == 0
        // The index is a formality: the item asks to play next and the queue in
        // the service picks the place, because only it knows where the run of
        // already-queued tracks ends.
        player.addMediaItem(toMediaItem(track, playNext = true))
        if (wasEmpty) {
            player.prepare()
            player.play()
        } else {
            // Said, because nothing on screen changes: the song went somewhere
            // the listener cannot see from here.
            android.widget.Toast.makeText(
                this,
                getString(dev.shark.dizzer.R.string.added_to_queue, track.name),
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }

    /**
     * Appends multiple tracks to the end of the queue (used for continuous Autoplay).
     */
    private fun enqueueAll(tracks: List<CatalogTrack>) {
        val player = controller ?: return
        if (tracks.isEmpty()) return
        val wasEmpty = player.mediaItemCount == 0
        val items = tracks.map { toMediaItem(it, playNext = false) }
        player.addMediaItems(items)
        if (wasEmpty) {
            player.prepare()
            player.play()
        }
    }

    private fun toMediaItem(
        track: CatalogTrack,
        contextUri: String? = null,
        asContext: Boolean = false,
        contextLabel: String = "",
        playNext: Boolean = false,
    ): MediaItem =
        MediaItem.Builder()
            // The media id carries the track's URI; PlayQueue refuses anything else.
            .setMediaId(track.uri)
            // The same URI again, as the thing to play. The librespot player
            // ignores it and works off the media id, but ExoPlayer — which is
            // what the YouTube backend uses — plays the URI and nothing else;
            // its resolver turns a `ytmusic:` one into a real stream at load.
            .setUri(track.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.name)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)
                    // Left unset when unknown rather than sent as zero: some of
                    // YouTube's shelves carry no length, and a zero here would
                    // win over the one the player works out from the stream.
                    .setDurationMs(track.durationMs.takeIf { it > 0 })
                    // The copy saved beside the download, when there is one.
                    //
                    // Not a fallback but a preference, the same way the app's
                    // own artwork reads it: the URL names the picture, so the
                    // bytes cannot have changed, and a file plays offline while
                    // a URL is a fetch that fails. The notification was the one
                    // place still handed the URL, so a downloaded song played
                    // with a blank tile on the lock screen.
                    .setArtworkUri(
                        track.artworkUrl?.let { url ->
                            dev.shark.dizzer.download.DownloadExtras.fileOf(url, "art")
                                ?.let(android.net.Uri::fromFile)
                                ?: android.net.Uri.parse(url)
                        },
                    )
                    // Where the queue came from, carried with the item because
                    // the engine lives in the service and this is the only
                    // channel between them that survives the session boundary.
                    .setExtras(
                        android.os.Bundle().apply {
                            contextUri?.let { putString(EXTRA_CONTEXT_URI, it) }
                            putBoolean(EXTRA_CONTEXT_ORDERED, asContext)
                            if (contextLabel.isNotEmpty()) {
                                putString(EXTRA_CONTEXT_LABEL, contextLabel)
                            }
                            // So the artist's name in the player is a way to
                            // reach them, rather than a caption.
                            track.artistUri?.let { putString(EXTRA_ARTIST_URI, it) }
                            // And the record, so its name under the title is a
                            // way in as well.
                            track.albumUri?.let { putString(EXTRA_ALBUM_URI, it) }
                            // Marked in the player the way every other client
                            // marks it, and only when it is true.
                            if (track.explicit) putBoolean(EXTRA_EXPLICIT, true)
                            // And each credited artist separately, so a track
                            // by two people opens the one that was pressed.
                            val credited = track.artists.filter { it.uri != null }
                            if (credited.isNotEmpty()) {
                                putStringArrayList(
                                    EXTRA_ARTIST_NAMES,
                                    ArrayList(credited.map { it.name }),
                                )
                                putStringArrayList(
                                    EXTRA_ARTIST_URIS,
                                    ArrayList(credited.map { it.uri!! }),
                                )
                            }
                            if (playNext) putBoolean(EXTRA_PLAY_NEXT, true)
                        },
                    )
                    .build(),
            )
            .build()
}

/** A `spotify:` URI the app was opened with, and which opening it was. */
data class LinkRequest(
    val uri: String,
    val n: Int,
    val name: String = "",
    val artworkUrl: String? = null,
    /** A playlist of the current source, from the widget, rather than a Spotify link. */
    val fromWidget: Boolean = false,
)

/** Key for the context URI carried in a media item's metadata extras. */
const val EXTRA_CONTEXT_URI = "dev.shark.dizzer.CONTEXT_URI"

/** Whether that queue is the context in its own order; see DizzerApp's `onPlay`. */
const val EXTRA_CONTEXT_ORDERED = "dev.shark.dizzer.CONTEXT_ORDERED"

/**
 * Set by "add to queue": play this right after the current track rather than at
 * the end of the queue.
 */
const val EXTRA_PLAY_NEXT = "dev.shark.dizzer.PLAY_NEXT"

/** What to show the listener: "Playlist · Estate 2025", "Ricerca". */
const val EXTRA_CONTEXT_LABEL = "dev.shark.dizzer.CONTEXT_LABEL"

/** The first artist's own uri, so the player's second line can be opened. */
const val EXTRA_ARTIST_URI = "dev.shark.dizzer.ARTIST_URI"

/** The record the playing track is from; see [EXTRA_ARTIST_URI]. */
const val EXTRA_ALBUM_URI = "dev.shark.dizzer.ALBUM_URI"

/** Whether the track carries Spotify's explicit-content rating. */
const val EXTRA_EXPLICIT = "dev.shark.dizzer.EXPLICIT"

/** Every credited artist, in order, as two lists that line up. */
const val EXTRA_ARTIST_NAMES = "dev.shark.dizzer.ARTIST_NAMES"
const val EXTRA_ARTIST_URIS = "dev.shark.dizzer.ARTIST_URIS"

/** How much of the list goes to another device around the song tapped. */
private const val REMOTE_BEFORE = 50
private const val REMOTE_AFTER = 300
