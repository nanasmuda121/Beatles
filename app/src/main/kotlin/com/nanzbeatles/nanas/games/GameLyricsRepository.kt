/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.games

import com.nanzbeatles.nanas.db.MusicDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

enum class LyricsQuizSource {
    NOW_PLAYING,
    USER_LIBRARY,
    BUILTIN_BANK,
}

data class MissingLyricsQuestion(
    val songId: String?,
    val songTitle: String,
    val artistName: String,
    val thumbnailUrl: String?,
    val previousLine: String?,
    val maskedLine: String,
    val targetWord: String,
    val choices: List<String>,
    val nextLine: String?,
    val source: LyricsQuizSource,
)

private data class BuiltInSongLyricSample(
    val title: String,
    val artist: String,
    val lines: List<String>,
)

/**
 * Loads playable Missing Lyrics quiz decks from:
 * 1) The currently playing song (when cached lyrics exist)
 * 2) User's saved library / played songs with cached lyrics in [MusicDatabase]
 * 3) Curated multi-genre fallback song bank when offline or library has no lyrics yet
 */
object GameLyricsRepository {

    private val lrcTagRegex = Regex("""\[[^\]]*]""")
    private val inlineTimeRegex = Regex("""<[^>]*>""")
    private val wordTokenRegex = Regex("""[\p{L}\p{N}']+""")

    private val commonDistractorPool = listOf(
        "malam", "hati", "rindu", "cinta", "cahaya", "bintang", "langit", "hujan",
        "waktu", "mimpi", "suara", "bayang", "langkah", "janji", "tenang", "abadi",
        "night", "heart", "light", "dream", "shadow", "silence", "forever", "memory",
        "shine", "falling", "broken", "melody", "starlight", "rhythm", "golden", "echoes",
    )

    private val builtInBank = listOf(
        BuiltInSongLyricSample(
            title = "Hey Jude",
            artist = "The Beatles",
            lines = listOf(
                "Hey Jude, don't make it bad",
                "Take a sad song and make it better",
                "Remember to let her into your heart",
                "Then you can start to make it better",
            ),
        ),
        BuiltInSongLyricSample(
            title = "Let It Be",
            artist = "The Beatles",
            lines = listOf(
                "When I find myself in times of trouble",
                "Mother Mary comes to me",
                "Speaking words of wisdom, let it be",
                "And in my hour of darkness she is standing right in front of me",
            ),
        ),
        BuiltInSongLyricSample(
            title = "Yellow",
            artist = "Coldplay",
            lines = listOf(
                "Look at the stars",
                "Look how they shine for you",
                "And everything you do",
                "Yeah they were all yellow",
            ),
        ),
        BuiltInSongLyricSample(
            title = "Hati-Hati di Jalan",
            artist = "Tulus",
            lines = listOf(
                "Perjalanan membawamu bertemu denganku",
                "Ku bertemu kamu sepertimu yang kucari",
                "Kukira kita akan bersama selama-lamanya",
                "Banyak hal yang tak terduga terjadi di hidup ini",
            ),
        ),
        BuiltInSongLyricSample(
            title = "Monokrom",
            artist = "Tulus",
            lines = listOf(
                "Lembaran foto hitam putih",
                "Aku coba ingat lagi warna bajumu saat itu",
                "Di mana pun kalian berada",
                "Kukirimkan terima kasih untuk warna dalam hidupku",
            ),
        ),
        BuiltInSongLyricSample(
            title = "Komang",
            artist = "Raim Laode",
            lines = listOf(
                "Sebab kau terlalu indah dari sekadar kata",
                "Dunia berhenti sejenak menikmati indahmu",
                "Dan apabila tak bersamamu kunyatakan hidupku",
                "Tetap tenang di dalam doa paling sunyi",
            ),
        ),
        BuiltInSongLyricSample(
            title = "Viva La Vida",
            artist = "Coldplay",
            lines = listOf(
                "I used to rule the world",
                "Seas would rise when I gave the word",
                "Now in the morning I sleep alone",
                "Sweep the streets I used to own",
            ),
        ),
        BuiltInSongLyricSample(
            title = "Here Comes The Sun",
            artist = "The Beatles",
            lines = listOf(
                "Little darling, it's been a long cold lonely winter",
                "Little darling, it feels like years since it's been here",
                "Here comes the sun, and I say it's all right",
                "Little darling, the smiles returning to the faces",
            ),
        ),
        BuiltInSongLyricSample(
            title = "Bohemian Rhapsody",
            artist = "Queen",
            lines = listOf(
                "Is this the real life, is this just fantasy",
                "Caught in a landslide, no escape from reality",
                "Open your eyes, look up to the skies and see",
                "Easy come, easy go, little high, little low",
            ),
        ),
        BuiltInSongLyricSample(
            title = "Nina",
            artist = ".Feast",
            lines = listOf(
                "Saat engkau tertidur di malam yang panjang",
                "Aku akan selalu menjagamu di setiap mimpi",
                "Tumbuh lebih baik cari panggilanmu",
                "Jadi lebih baik dibanding diriku",
            ),
        ),
    )

    fun parseCleanLines(rawLyrics: String): List<String> {
        if (rawLyrics.isBlank() || rawLyrics == "LYRICS_NOT_FOUND") return emptyList()
        val out = mutableListOf<String>()
        val seen = HashSet<String>()
        rawLyrics.lineSequence().forEach { rawLine ->
            val noTags = rawLine
                .replace(lrcTagRegex, " ")
                .replace(inlineTimeRegex, " ")
                .replace("♪", " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            if (noTags.length < 12) return@forEach
            val lower = noTags.lowercase()
            if (lower.startsWith("ti:") || lower.startsWith("ar:") || lower.startsWith("al:") ||
                lower == "instrumental" || lower.contains("synced by") || lower.contains("lyrics by")
            ) {
                return@forEach
            }
            val words = wordTokenRegex.findAll(noTags).toList()
            if (words.size >= 4 && seen.add(lower)) {
                out.add(noTags)
            }
        }
        return out
    }

    fun buildQuestionFromLines(
        songId: String?,
        songTitle: String,
        artistName: String,
        thumbnailUrl: String?,
        lines: List<String>,
        allSongVocab: List<String>,
        source: LyricsQuizSource,
        random: Random = Random.Default,
    ): MissingLyricsQuestion? {
        val candidates = lines.indices.filter { idx ->
            wordTokenRegex.findAll(lines[idx]).any { it.value.length >= 4 }
        }
        if (candidates.isEmpty()) return null
        val chosenIdx = candidates[random.nextInt(candidates.size)]
        val line = lines[chosenIdx]
        val matches = wordTokenRegex.findAll(line).toList()
        val eligibleTokens = matches.filter { it.value.length >= 4 }.ifEmpty { matches }
        if (eligibleTokens.isEmpty()) return null

        val targetMatch = eligibleTokens[random.nextInt(eligibleTokens.size)]
        val targetWord = targetMatch.value
        val maskedLine = buildString {
            append(line.substring(0, targetMatch.range.first))
            append("_____")
            append(line.substring(targetMatch.range.last + 1))
        }

        val vocabLowerExcluded = targetWord.lowercase()
        val songDistractors = allSongVocab
            .asSequence()
            .map { it.trim() }
            .filter { it.length >= 3 && it.lowercase() != vocabLowerExcluded }
            .distinctBy { it.lowercase() }
            .toMutableList()
        songDistractors.shuffle(random)

        val pickedDistractors = mutableListOf<String>()
        for (w in songDistractors) {
            if (pickedDistractors.size >= 3) break
            pickedDistractors.add(w)
        }
        if (pickedDistractors.size < 3) {
            val fallbackShuffled = commonDistractorPool.shuffled(random)
            for (w in fallbackShuffled) {
                if (pickedDistractors.size >= 3) break
                if (w.lowercase() != vocabLowerExcluded && pickedDistractors.none { it.equals(w, ignoreCase = true) }) {
                    pickedDistractors.add(w)
                }
            }
        }

        val normalizedTarget = targetWord.replaceFirstChar {
            if (it.isLowerCase() && line.startsWith(targetWord)) it.titlecase() else it.toString()
        }
        val choices = (pickedDistractors.map { it.lowercase() } + normalizedTarget.lowercase())
            .distinct()
            .take(4)
            .shuffled(random)

        if (choices.size < 2) return null

        return MissingLyricsQuestion(
            songId = songId,
            songTitle = songTitle,
            artistName = artistName,
            thumbnailUrl = thumbnailUrl,
            previousLine = lines.getOrNull(chosenIdx - 1),
            maskedLine = maskedLine,
            targetWord = normalizedTarget.lowercase(),
            choices = choices,
            nextLine = lines.getOrNull(chosenIdx + 1),
            source = source,
        )
    }

    suspend fun loadQuestionDeck(
        database: MusicDatabase,
        currentSongId: String?,
        currentSongTitle: String?,
        currentArtistName: String?,
        currentThumbUrl: String?,
        targetCount: Int = 8,
    ): List<MissingLyricsQuestion> = withContext(Dispatchers.IO) {
        val deck = mutableListOf<MissingLyricsQuestion>()
        val usedSignatures = HashSet<String>()

        // 1. Prioritize currently playing song if it has saved lyrics in DB
        if (!currentSongId.isNullOrBlank()) {
            val playingLyrics = runCatching { database.getLyricsById(currentSongId) }.getOrNull()
            val lines = playingLyrics?.lyrics?.let(::parseCleanLines).orEmpty()
            if (lines.isNotEmpty()) {
                val vocab = lines.flatMap { wordTokenRegex.findAll(it).map { m -> m.value } }
                repeat(2) {
                    buildQuestionFromLines(
                        songId = currentSongId,
                        songTitle = currentSongTitle ?: "Lagu Aktif",
                        artistName = currentArtistName ?: "",
                        thumbnailUrl = currentThumbUrl,
                        lines = lines,
                        allSongVocab = vocab,
                        source = LyricsQuizSource.NOW_PLAYING,
                    )?.let { q ->
                        if (usedSignatures.add("${q.songTitle}|${q.maskedLine}")) {
                            deck.add(q)
                        }
                    }
                }
            }
        }

        // 2. Sample user library / played songs that have cached lyrics
        val librarySongs = runCatching { database.getSongsWithLyrics(limit = 45) }.getOrNull().orEmpty().shuffled()
        for (song in librarySongs) {
            if (deck.size >= targetCount) break
            val entity = runCatching { database.getLyricsById(song.id) }.getOrNull() ?: continue
            val lines = parseCleanLines(entity.lyrics)
            if (lines.isEmpty()) continue
            val vocab = lines.flatMap { wordTokenRegex.findAll(it).map { m -> m.value } }
            buildQuestionFromLines(
                songId = song.id,
                songTitle = song.title,
                artistName = song.artists.joinToString { it.name }.ifBlank { "Artis" },
                thumbnailUrl = song.thumbnailUrl,
                lines = lines,
                allSongVocab = vocab,
                source = LyricsQuizSource.USER_LIBRARY,
            )?.let { q ->
                if (usedSignatures.add("${q.songTitle}|${q.maskedLine}")) {
                    deck.add(q)
                }
            }
        }

        // 3. Fallback curated built-in song lyrics deck when offline or library lyrics are sparse
        if (deck.size < targetCount) {
            for (sample in builtInBank.shuffled()) {
                if (deck.size >= targetCount) break
                val vocab = sample.lines.flatMap { wordTokenRegex.findAll(it).map { m -> m.value } }
                buildQuestionFromLines(
                    songId = null,
                    songTitle = sample.title,
                    artistName = sample.artist,
                    thumbnailUrl = null,
                    lines = sample.lines,
                    allSongVocab = vocab,
                    source = LyricsQuizSource.BUILTIN_BANK,
                )?.let { q ->
                    if (usedSignatures.add("${q.songTitle}|${q.maskedLine}")) {
                        deck.add(q)
                    }
                }
            }
        }

        deck.shuffled().take(targetCount)
    }
}
