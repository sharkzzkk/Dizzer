package dev.shark.dizzer.backend.lyrics

import android.content.Context
import dev.shark.dizzer.data.Catalog
import dev.shark.dizzer.data.Lyrics
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Where a song's words can come from; see [LyricsLibrary]. */
enum class LyricsSource(val label: String) {
    /** A `.lrc` beside one of the phone's own songs, or the words in its tags; see LocalLyrics. */
    LOCAL_FILE("LRC"),
    YOUTUBE_MUSIC("YouTube Music"),
    AMLL("AMLL"),
    SPICY_LYRICS("Spicy Lyrics"),
    APPLE_MUSIC("Apple Music"),
    BETTER_LYRICS("Better Lyrics"),
    SPOTIFY("Spotify"),
    LRCLIB("LRCLIB"),
    NETEASE("NetEase"),
    KUGOU("KuGou"),
    LYRICS_OVH("Lyrics.ovh"),
    LETRAS_MUS_BR("Letras.mus.br"),
    GENIUS("Genius"),
}

/** The song the words are asked for. */
data class LyricsQuery(val uri: String, val title: String, val artist: String, val durationMs: Long)

/** Stable identity carried by every asynchronous lyrics result. */
data class LyricsIdentity(val query: LyricsQuery, val generation: Long = 0L) {
    fun matches(other: LyricsQuery): Boolean =
        query.uri == other.uri && same(query.title) == same(other.title) &&
            same(query.artist) == same(other.artist) &&
            (query.durationMs <= 0L || other.durationMs <= 0L ||
                kotlin.math.abs(query.durationMs - other.durationMs) <= 8_000L)

    private fun same(value: String): String = value.trim().lowercase()
}

/**
 * Every source of lyrics, in one place, and what they answered before.
 *
 * Each backend used to write its own chain by hand, and a source added to one
 * was missing from the other. Here is the one list: the order a song is asked
 * in when nobody has chosen, every source at once when the listener wants to
 * see what else there is, and a copy on disk of what was shown.
 *
 * The copy is kept per song with the source it came from. A source the
 * listener picked stays picked; one the order arrived at is asked again after
 * a month, since archives fill up and a line-timed answer may by then have a
 * word-timed one.
 */
object LyricsLibrary {

    private val json = Json { ignoreUnknownKeys = true }
    private var directory: File? = null

    fun attach(
        context: Context,
        spicyKey: () -> String = { "" },
        preferred: () -> String = { "" },
        lyricsFolder: () -> String = { "" },
    ) {
        directory = File(context.applicationContext.cacheDir, "lyrics").apply { mkdirs() }
        LocalLyrics.attach(context)
        LocalLyrics.folder = lyricsFolder
        SpicyLyrics.key = spicyKey
        this.preferred = preferred
    }

    /** The source picked in the settings by name, or blank for the best one; see [preferredFor]. */
    private var preferred: () -> String = { "" }

    /**
     * The one source the listener wants words from, where it can be asked
     * about this song. Only its words are shown: a song it has nothing for
     * shows none, however much the others have, unless the listener picks
     * another source for that song themselves.
     */
    fun preferredFor(uri: String): LyricsSource? =
        LyricsSource.entries.firstOrNull { it.name == preferred() }?.takeIf { it in sourcesFor(uri) }

    /** Whether these words may be shown for the song, by the source the listener prefers. */
    fun shows(uri: String, lyrics: Lyrics): Boolean =
        preferredFor(uri)?.let { it.name == lyrics.source } ?: true

    /**
     * Whether words already in hand are worth asking the sources about again:
     * not timed to the word, not saying where they came from, or not from the
     * source the listener prefers.
     */
    fun worthAskingAgain(uri: String, lyrics: Lyrics): Boolean =
        !isWordTimed(lyrics) || lyrics.source == null ||
            preferredFor(uri)?.let { it.name != lyrics.source } == true

    /** Asked in this order when nobody has chosen; the first answer wins. */
    fun sourcesFor(uri: String): List<LyricsSource> =
        if (uri.startsWith("spotify:track:")) {
            // AMLL is keyed on the Spotify id, and Spotify's own words exist
            // only for its own tracks.
            // Spicy Lyrics only for a listener who has entered a key for it.
            listOfNotNull(
                LyricsSource.AMLL, LyricsSource.SPICY_LYRICS.takeIf { SpicyLyrics.enabled },
                LyricsSource.APPLE_MUSIC, LyricsSource.BETTER_LYRICS,
                LyricsSource.SPOTIFY, LyricsSource.LRCLIB, LyricsSource.NETEASE,
                LyricsSource.KUGOU, LyricsSource.LYRICS_OVH,
                LyricsSource.LETRAS_MUS_BR, LyricsSource.GENIUS,
            )
        } else {
            // The phone's own song's own words first: whoever wrote an LRC for
            // it, or tagged it, meant those (#158).
            listOfNotNull(
                LyricsSource.LOCAL_FILE.takeIf { LocalLyrics.handles(uri) },
                LyricsSource.YOUTUBE_MUSIC.takeIf {
                    uri.startsWith("ytmusic:track:") || uri.startsWith("ytmusic:video:")
                },
                LyricsSource.APPLE_MUSIC, LyricsSource.BETTER_LYRICS, LyricsSource.LRCLIB,
                LyricsSource.NETEASE, LyricsSource.KUGOU, LyricsSource.LYRICS_OVH,
                LyricsSource.LETRAS_MUS_BR, LyricsSource.GENIUS,
            )
        }

    /** One source's answer, marked with where it came from. */
    suspend fun fetch(source: LyricsSource, query: LyricsQuery): Lyrics? = runCatching {
        val (_, title, artist, duration) = query
        when (source) {
            LyricsSource.LOCAL_FILE -> LocalLyrics.lyrics(query.uri)
            LyricsSource.YOUTUBE_MUSIC -> YouTubeMusicLyrics.lyrics(query.uri)
            LyricsSource.AMLL -> Amll.lyrics(query.uri)
            LyricsSource.SPICY_LYRICS -> SpicyLyrics.lyrics(query.uri)
            LyricsSource.APPLE_MUSIC -> Lossless.lyrics(title, artist, duration)
            LyricsSource.BETTER_LYRICS -> BetterLyrics.lyrics(title, artist, duration)
            LyricsSource.SPOTIFY -> Catalog.lyrics(query.uri)
            LyricsSource.LRCLIB -> LrcLib.lyrics(title, artist, duration)
            LyricsSource.NETEASE -> NetEase.lyrics(title, artist, duration)
            LyricsSource.KUGOU -> KuGou.lyrics(title, artist, duration)
            LyricsSource.LYRICS_OVH -> LyricsOvh.lyrics(title, artist, duration)
            LyricsSource.LETRAS_MUS_BR -> LetrasMusBr.lyrics(title, artist, duration)
            LyricsSource.GENIUS -> Genius.lyrics(title, artist, duration)
        }
    }.getOrNull()?.let(::clean)?.takeIf { it.lines.isNotEmpty() }?.copy(source = source.name)

    /**
     * Makes providers obey the same model before the answer enters the cache.
     *
     * Providers occasionally return blank rows, repeated timestamps or a
     * trailing duplicate line. Keeping those differences source-by-source made
     * the player highlight empty lines and made a bad answer win over a useful
     * fallback.
     */
    internal fun clean(lyrics: Lyrics): Lyrics {
        val lines = lyrics.lines
            .map { line ->
                line.copy(
                    text = line.text.replace(WHITESPACE, " ").trim(),
                    translation = line.translation?.replace(WHITESPACE, " ")?.trim()
                        ?.takeIf(String::isNotBlank),
                    words = line.words.filter {
                        it.text.isNotBlank() && it.endMs > it.startMs
                    },
                )
            }
            // Keep timestamped empty rows: they represent instrumental gaps,
            // not missing data. Dropping them leaves the previous line active.
            .filter { it.text.isNotBlank() || it.startTimeMs != null || it.words.isNotEmpty() }
            .fold(mutableListOf<dev.shark.dizzer.data.LyricLine>()) { result, line ->
                if (result.lastOrNull() != line) result += line
                result
            }
            .sortedWith(compareBy<dev.shark.dizzer.data.LyricLine> { it.startTimeMs == null }
                .thenBy { it.startTimeMs ?: Long.MAX_VALUE })

        val timed = lines.any { it.startTimeMs != null || it.words.isNotEmpty() }
        return lyrics.copy(lines = lines, synced = lyrics.synced && timed)
    }

    /**
     * Words timed to the word, from any source, are better than words timed
     * to the line from the first one: the order says who to ask first, this
     * says what is worth waiting for.
     */
    private fun rank(lyrics: Lyrics): Int = when {
        lyrics.lines.any { it.words.isNotEmpty() } -> 2
        isSynced(lyrics) -> 1
        else -> 0
    }

    private val rechecked = java.util.Collections.synchronizedSet(HashSet<String>())

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    private val _upgrades = kotlinx.coroutines.flow.MutableSharedFlow<Pair<LyricsIdentity, Lyrics>>(extraBufferCapacity = 4)

    /**
     * Better words found for a song after it was shown some: the complete
     * lyrics identity and the words. The player swaps them in only if that
     * exact song metadata is still the one playing.
     */
    val upgrades: kotlinx.coroutines.flow.SharedFlow<Pair<LyricsIdentity, Lyrics>> = _upgrades

    /**
     * Every source asked about a song, once, together: shared by the choice
     * below and the panel listing the sources, so opening the panel shows what
     * is already known instead of asking all over again. Kept for the last
     * few songs of the session.
     */
    private val surveys =
        object : android.util.LruCache<String, Map<LyricsSource, kotlinx.coroutines.Deferred<Lyrics?>>>(16) {
            // A survey dropped to make room is still asking: its calls live in
            // `scope`, not in whoever opened it, so eviction alone never stopped
            // them and they ran on until ASK_TIMEOUT_MS. Skipping through more
            // songs than this holds then left a tail of requests for songs
            // nobody is listening to any more — and because LrcLib is asked
            // under one global lock with a gap between calls, that tail delayed
            // the words for the song actually playing. Cancelled here so a
            // survey stops the moment it stops being reachable.
            override fun entryRemoved(
                evicted: Boolean,
                key: String,
                oldValue: Map<LyricsSource, kotlinx.coroutines.Deferred<Lyrics?>>,
                newValue: Map<LyricsSource, kotlinx.coroutines.Deferred<Lyrics?>>?,
            ) {
                // Not when put() handed back the very same survey: that is the
                // one still in the cache.
                if (newValue === oldValue) return
                oldValue.values.forEach { it.cancel() }
            }
        }

    private fun surveyKey(query: LyricsQuery): String =
        "${query.uri}\n${same(query.title)}\n${same(query.artist)}\n${query.durationMs.coerceAtLeast(0L) / 1_000L}"

    fun survey(query: LyricsQuery): Map<LyricsSource, kotlinx.coroutines.Deferred<Lyrics?>> = synchronized(surveys) {
        // By the song and the names it was asked by: most sources search by
        // title, and a song asked about under the one before it's title (the
        // two do not always change in the same instant) has a survey of its
        // own rather than the answers for the other song.
        val key = surveyKey(query)
        surveys.get(key) ?: sourcesFor(query.uri).associateWith { source ->
            scope.async { withTimeoutOrNull(ASK_TIMEOUT_MS) { fetch(source, query) } }
        }.also { surveys.put(key, it) }
    }

    /**
     * The words to show, from what the sources have answered so far.
     *
     * The first source in the order with words timed to the word wins, as
     * soon as every source before it has answered without any. With none
     * timed to the word, the first timed to the line, then the first at all.
     * Null while a source further up could still change the answer, unless
     * [final], when the best of what is in is taken.
     */
    internal fun winner(
        order: List<LyricsSource>,
        answered: Map<LyricsSource, Lyrics?>,
        final: Boolean,
        preferred: LyricsSource? = null,
    ): Lyrics? {
        // The listener's own pick, and nothing else: what it has, or nothing.
        if (preferred != null) return answered[preferred]
        // Words the listener put beside their own song win over any archive's,
        // however finely those are timed; and are worth the moment they take.
        if (LyricsSource.LOCAL_FILE in order) {
            if (LyricsSource.LOCAL_FILE !in answered && !final) return null
            answered[LyricsSource.LOCAL_FILE]?.let { return it }
        }
        for (source in order) {
            if (source !in answered) {
                if (final) continue else return null
            }
            val lyrics = answered[source] ?: continue
            if (rank(lyrics) == 2) return lyrics
        }
        val present = order.mapNotNull { answered[it] }
        val best = present.maxOfOrNull(::rank) ?: return null
        return present.first { rank(it) == best }
    }

    private fun answeredSoFar(survey: Map<LyricsSource, kotlinx.coroutines.Deferred<Lyrics?>>): Map<LyricsSource, Lyrics?> =
        survey.filterValues { it.isCompleted }.mapValues { (_, answer) -> runCatching { answer.getCompleted() }.getOrNull() }

    /**
     * The words for a song: what was kept for it, or the best the sources have.
     *
     * Every source is asked at once, and the order decides between them: the
     * first with words timed to the word wins. Waited for up to a few seconds;
     * past that, the best answer in by then is shown, and anything better that
     * arrives later replaces it through [upgrades]. Asking one source at a time
     * and stopping at the first line-timed answer showed a song line by line
     * when a source further down had it word by word.
     */
    suspend fun lyrics(query: LyricsQuery): Lyrics? {
        // Read fresh every time and never kept: the file is the listener's,
        // and an edit to it should show on the next play.
        if (LocalLyrics.handles(query.uri)) {
            fetch(LyricsSource.LOCAL_FILE, query)?.let { return it }
        }
        cached(query.uri, query.title, query.artist, query.durationMs)
            ?.takeIf { it.chosen || shows(query.uri, it.lyrics) }?.let { entry ->
            // Picked by an older rule, or before a source existed: looked at
            // again once a session, unless the listener chose it.
            // Kept with no source named, from before sources were: the same
            // look tells which one it was.
            val unnamed = entry.lyrics.source == null
            val preferred = preferredFor(query.uri)
            val stale = unnamed || (preferred == null && !entry.chosen && rank(entry.lyrics) < 2)
            if (stale && rechecked.add("${query.uri}|${preferred?.name}")) {
                improveLater(query, entry.lyrics)
            }
            return entry.lyrics
        }
        val order = sourcesFor(query.uri)
        val preferred = preferredFor(query.uri)
        val survey = survey(query)
        // One source to wait for, and its answer is the answer.
        if (preferred != null) {
            val found = survey[preferred]?.let { runCatching { it.await() }.getOrNull() }
            found?.let { keep(query.uri, it, chosen = false, query = query) }
            return found
        }
        val decided = withTimeoutOrNull(DECIDE_MS) {
            var found: Lyrics? = null
            var settled = false
            while (!settled) {
                val answered = answeredSoFar(survey)
                val all = answered.size == survey.size
                found = winner(order, answered, final = all, preferred = preferred)
                settled = found != null || all
                if (!settled) kotlinx.coroutines.delay(POLL_MS)
            }
            found
        }
        // Past the wait, the best of what is in; and with nothing in yet, the
        // rest is waited for rather than answering "no lyrics" for a song
        // whose words are still on their way.
        var shown = decided ?: winner(order, answeredSoFar(survey), final = true, preferred = preferred)
        if (shown == null) {
            survey.values.forEach { runCatching { it.await() } }
            shown = winner(order, answeredSoFar(survey), final = true, preferred = preferred)
        }
        val all = answeredSoFar(survey).size == survey.size
        shown?.let { keep(query.uri, it, chosen = false, query = query) }
        if (!all) improveLater(query, shown)
        return shown
    }

    /**
     * Waits for every source and offers something better than [current], if
     * there is one: words timed more finely, or any words where there were
     * none. Never over a choice the listener has made.
     */
    fun improveLater(query: LyricsQuery, current: Lyrics?) {
        scope.launch {
            val survey = survey(query)
            val answered = survey.mapValues { (_, answer) -> runCatching { answer.await() }.getOrNull() }
            val preferred = preferredFor(query.uri)
            val best = winner(sourcesFor(query.uri), answered, final = true, preferred = preferred)
            val free = cached(query.uri, query.title, query.artist, query.durationMs)?.chosen != true
            // The preferred source's words are not replaced by finer ones,
            // and replace anything that is not theirs.
            val holdsPreferred = preferred != null && current?.source == preferred.name
            val bringsPreferred = preferred != null && best?.source == preferred.name && !holdsPreferred
            val better = best != null && free && !holdsPreferred &&
                (current == null || bringsPreferred || rank(best) > rank(current))
            // Words that say nothing of their source, and that no source
            // answers word for word any more: the order picks again, as it
            // would for a song never shown, rather than leaving the source
            // button with nothing to name.
            val named = current?.source != null || current == null || name(query, current, answered)
            if (better || (!named && best != null && free)) {
                keep(query.uri, best!!, chosen = false, query = query)
                // A download's copy too, which is read before anything else:
                // left as it was, it would be the one shown on the next play.
                if (keptForGood(best)) withContext(Dispatchers.IO) {
                    runCatching {
                        val download = dev.shark.dizzer.download.DownloadExtras
                        if (download.lyrics(query.uri) != null) {
                            download.rememberLyrics(query.uri, json.encodeToString(Lyrics.serializer(), best))
                        }
                    }
                }
                android.util.Log.i("LyricsLibrary", "better lyrics for ${query.uri} from ${best.source}")
                _upgrades.tryEmit(LyricsIdentity(query) to best)
            }
        }
    }

    /**
     * Words kept before their source was written down, given its name.
     *
     * A download's copy and the words this phone kept from before sources
     * were recorded say nothing of where they came from, and the player's
     * source button could only read "Sources" for them while it named every
     * other song's. The source is whichever one answers the same lines now;
     * the copies are written again with its name, so this is asked once.
     */
    private suspend fun name(query: LyricsQuery, current: Lyrics, answered: Map<LyricsSource, Lyrics?>): Boolean {
        val uri = query.uri
        val text = lines(current)
        val source = sourcesFor(uri).firstOrNull { answered[it]?.let(::lines) == text } ?: return false
        android.util.Log.i("LyricsLibrary", "kept lyrics for $uri named ${source.name}")
        val named = current.copy(source = source.name)
        cached(uri, query.title, query.artist, query.durationMs)
            ?.takeIf { lines(it.lyrics) == text }
            ?.let { keep(uri, named, it.chosen, query = query) }
        withContext(Dispatchers.IO) {
            runCatching {
                val download = dev.shark.dizzer.download.DownloadExtras
                if (download.lyrics(uri) != null && keptForGood(named)) {
                    download.rememberLyrics(uri, json.encodeToString(Lyrics.serializer(), named))
                }
            }
        }
        _upgrades.tryEmit(LyricsIdentity(query) to named)
        return true
    }

    private fun same(name: String): String = name.trim().lowercase()

    private fun lines(lyrics: Lyrics): List<String> =
        lyrics.lines.map { it.text.trim().lowercase() }.filter { it.isNotEmpty() }

    /** Whether the words are timed to the word, which nothing else here beats. */
    fun isWordTimed(lyrics: Lyrics): Boolean = rank(lyrics) == 2

    /** Whether an answer has usable timestamps, including word-level timing. */
    fun isSynced(lyrics: Lyrics): Boolean =
        lyrics.lines.any { it.startTimeMs != null || it.words.isNotEmpty() }

    /** Human-readable source name for old cached entries and provider names. */
    fun sourceLabel(source: String?): String =
        LyricsSource.entries.firstOrNull { it.name == source }?.label ?: source.orEmpty()

    /** Whether these words may be kept beside a download, with no end date. */
    fun keptForGood(lyrics: Lyrics): Boolean = lyrics.source != LyricsSource.SPICY_LYRICS.name

    /** Only what is kept, asking nobody: for offline, where the network is not there. */
    suspend fun cachedLyrics(uri: String): Lyrics? =
        cached(uri)?.takeIf { it.chosen || shows(uri, it.lyrics) }?.lyrics

    /** What every source has for the song, from the song's one survey, in the usual order. */
    suspend fun everySource(query: LyricsQuery): List<Pair<LyricsSource, Lyrics?>> =
        survey(query).map { (source, answer) -> source to runCatching { answer.await() }.getOrNull() }

    /**
     * The listener's choice for this song, kept for good: here, and beside a
     * download, whose own copy is what is read first for a downloaded song.
     */
    /**
     * Discard a possibly incorrect cached answer and ask every provider again.
     * Only lyric metadata is removed; the downloaded audio and other extras stay.
     */
    fun refresh(query: LyricsQuery) {
        val key = surveyKey(query)
        synchronized(surveys) {
            surveys.remove(key)?.values?.forEach { it.cancel() }
        }
        rechecked.remove("${query.uri}|${preferredFor(query.uri)?.name}")
        memory.remove(query.uri)
        file(query.uri)?.let { runCatching { it.delete() } }
        dev.shark.dizzer.download.DownloadExtras.forgetLyrics(query.uri)
    }

    suspend fun choose(query: LyricsQuery, lyrics: Lyrics) {
        keep(query.uri, lyrics, chosen = true, query = query)
        // Not beside a download, which keeps its words for good; see cached.
        if (!keptForGood(lyrics)) return
        withContext(Dispatchers.IO) {
            runCatching {
                dev.shark.dizzer.download.DownloadExtras.rememberLyrics(query.uri, json.encodeToString(Lyrics.serializer(), lyrics))
            }
        }
    }

    @Serializable
    private data class Entry(
        val savedAt: Long,
        val chosen: Boolean,
        val lyrics: Lyrics,
        /** The title the song was asked by; null for entries kept before this was. */
        val title: String? = null,
        val artist: String? = null,
        val durationMs: Long = 0L,
    )

    private val memory = android.util.LruCache<String, Entry>(64)

    /**
     * What is kept for the song, if it is still to be believed.
     *
     * With [title], words the order picked are only taken when they were
     * found under that title. A song once asked about under the title of the
     * one before it kept that song's words as its own, for a month, and no
     * later answer could replace them; such an entry, and one from before the
     * title was written down, is asked again instead. A listener's choice is
     * theirs, and kept whatever it was asked by.
     */
    private suspend fun cached(
        uri: String,
        title: String? = null,
        artist: String? = null,
        durationMs: Long = 0L,
    ): Entry? {
        val entry = memory.get(uri) ?: withContext(Dispatchers.IO) {
            runCatching { json.decodeFromString<Entry>(file(uri)?.readText() ?: return@withContext null) }.getOrNull()
        } ?: return null
        if (title != null && entry.title != null && same(entry.title) != same(title)) return null
        if (artist != null && entry.artist != null && same(entry.artist) != same(artist)) return null
        if (entry.durationMs > 0L && durationMs > 0L &&
            kotlin.math.abs(entry.durationMs - durationMs) > 8_000L
        ) return null
        // A month at most for anything picked by the order, and for Spicy
        // Lyrics' answers even when chosen: its terms let a copy be kept for
        // thirty days and no longer.
        val expires = !entry.chosen || entry.lyrics.source == LyricsSource.SPICY_LYRICS.name
        if (expires && System.currentTimeMillis() - entry.savedAt !in 0..MAX_AGE_MS) return null
        memory.put(uri, entry)
        return entry
    }

    private suspend fun keep(
        uri: String,
        lyrics: Lyrics,
        chosen: Boolean,
        query: LyricsQuery? = null,
    ) {
        val entry = Entry(
            savedAt = System.currentTimeMillis(),
            chosen = chosen,
            lyrics = lyrics,
            title = query?.title,
            artist = query?.artist,
            durationMs = query?.durationMs ?: 0L,
        )
        memory.put(uri, entry)
        withContext(Dispatchers.IO) {
            runCatching { file(uri)?.writeText(json.encodeToString(Entry.serializer(), entry)) }
        }
    }

    private fun file(uri: String): File? {
        val dir = directory ?: return null
        val digest = MessageDigest.getInstance("SHA-1").digest(uri.toByteArray())
        return File(dir, digest.joinToString("") { "%02x".format(it) } + ".json")
    }

    /** How long the choice waits for the sources further up the order. */
    private const val DECIDE_MS = 4_000L

    /** How often it looks at what has come in meanwhile. */
    private const val POLL_MS = 100L

    /** A source that has not answered by then is shown as having nothing. */
    private const val ASK_TIMEOUT_MS = 12_000L

    private const val MAX_AGE_MS = 30L * 24 * 60 * 60 * 1000
    private val WHITESPACE = Regex("\\s+")
}
