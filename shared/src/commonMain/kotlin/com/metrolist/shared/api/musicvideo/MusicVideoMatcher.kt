package com.metrolist.shared.api.musicvideo

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.MUSIC_VIDEO_TYPE_VIDEO
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.isVideoSong
import kotlin.math.abs

object MusicVideoMatcher {

    fun findBestMatch(
        track: SongItem,
        candidates: List<YTItem>,
    ): SongItem? {
        val videos =
            candidates
                .filterIsInstance<SongItem>()
                .filter { it.id != track.id }

        return findBestInPool(track, videos)
    }

    fun findBestSongMatch(
        video: SongItem,
        candidates: List<YTItem>,
    ): SongItem? {
        val songs =
            candidates
                .filterIsInstance<SongItem>()
                .filter { !it.isVideoSong }
                .filter { it.id != video.id }

        return findBestInPool(video, songs)
    }

    private fun findBestInPool(
        track: SongItem,
        candidates: List<SongItem>,
    ): SongItem? {
        if (candidates.isEmpty()) return null

        val trackArtistIds = track.artists.mapNotNull { it.id }.toSet()
        val trackArtistNames = track.artists.map { normalizeName(it.name) }.toSet()

        val narrowed: Boolean
        val pool =
            if (trackArtistIds.isNotEmpty()) {
                val idMatching = candidates.filter { candidate -> candidate.sharesArtistId(trackArtistIds) }
                if (idMatching.isNotEmpty()) {
                    narrowed = true
                    idMatching
                } else {
                    val nameMatched = nameMatching(candidates, trackArtistNames)
                    narrowed = nameMatched.isNotEmpty()
                    nameMatched.ifEmpty { candidates }
                }
            } else {
                val nameMatched = nameMatching(candidates, trackArtistNames)
                narrowed = nameMatched.isNotEmpty()
                nameMatched.ifEmpty { candidates }
            }

        return pool.maxByOrNull { candidate -> scoreCandidate(track, candidate, trackArtistNames, applyArtistBonus = !narrowed) }
    }

    private fun nameMatching(
        videos: List<SongItem>,
        trackArtistNames: Set<String>,
    ): List<SongItem> =
        videos.filter { candidate -> candidateMatchesTrackArtist(candidate.artists, trackArtistNames) }

    private fun candidateMatchesTrackArtist(
        candidateArtists: List<ArtistTiny>,
        trackArtistNames: Set<String>,
    ): Boolean =
        candidateArtists.any { artist ->
            val normalized = normalizeName(artist.name)
            trackArtistNames.any { trackName ->
                val shorter = minOf(normalized.length, trackName.length)
                shorter >= MIN_ARTIST_NAME_LENGTH &&
                    (normalized.contains(trackName) || trackName.contains(normalized))
            }
        }

    private fun SongItem.sharesArtistId(trackArtistIds: Set<String>): Boolean =
        artists.any { artist -> artist.id != null && artist.id in trackArtistIds }

    internal fun normalizeTitle(title: String): String =
        title.lowercase().replace(NON_WORD_PATTERN, " ").trim()

    internal fun normalizeName(name: String): String = normalizeTitle(name)

    private fun scoreCandidate(
        track: SongItem,
        candidate: SongItem,
        trackArtistNames: Set<String>,
        applyArtistBonus: Boolean = true,
    ): Int {
        var score = 0

        val type = candidate.musicVideoType?.uppercase().orEmpty()
        val isLookingForVideo = track.isVideoSong == false && candidate.isVideoSong

        when {
            type.contains("OMV") -> score += SCORE_OFFICIAL_VIDEO
            type.contains("ATV") -> {
                // If we're looking for a real music video, a static art track is a poor match.
                // If we're looking for a "song" release from a video, an art track is perfect.
                score += if (isLookingForVideo) SCORE_STATIC_ART_TRACK_PENALTY else SCORE_GENERIC_VIDEO
            }

            type == MUSIC_VIDEO_TYPE_VIDEO || type.contains("UGC") -> score += SCORE_GENERIC_VIDEO
        }

        val trackTitle = normalizeTitle(track.title)
        val candidateTitle = normalizeTitle(candidate.title)
        if (trackTitle.isNotBlank()) {
            when {
                candidateTitle == trackTitle -> score += SCORE_EXACT_TITLE
                candidateTitle.contains(trackTitle) -> score += SCORE_TITLE_CONTAINS_TRACK
                candidateTitle.length >= MIN_TITLE_COMPARE_LENGTH && trackTitle.contains(candidateTitle) -> score += SCORE_TRACK_CONTAINS_TITLE
            }
        }

        if (durationCloseEnough(track.duration, candidate.duration)) {
            score += SCORE_DURATION_CLOSE
        }

        if (applyArtistBonus && candidateMatchesTrackArtist(candidate.artists, trackArtistNames)) {
            score += SCORE_CANDIDATE_ARTIST_MATCHES_TRACK
        }

        if (NON_OFFICIAL_VARIANT_PATTERN.containsMatchIn(candidate.title)) {
            score += SCORE_NON_OFFICIAL_PENALTY
        }

        return score
    }

    private fun durationCloseEnough(
        trackDuration: Long?,
        candidateDuration: Long?,
    ): Boolean {
        if (trackDuration == null || candidateDuration == null || trackDuration <= 0L || candidateDuration <= 0L) {
            return false
        }
        return abs(trackDuration - candidateDuration) <= DURATION_TOLERANCE_SECONDS
    }

    private const val SCORE_OFFICIAL_VIDEO = 10
    private const val SCORE_GENERIC_VIDEO = 2
    private const val SCORE_STATIC_ART_TRACK_PENALTY = -5
    private const val SCORE_EXACT_TITLE = 3
    private const val SCORE_TITLE_CONTAINS_TRACK = 2
    private const val SCORE_TRACK_CONTAINS_TITLE = 1
    private const val SCORE_DURATION_CLOSE = 2
    private const val SCORE_CANDIDATE_ARTIST_MATCHES_TRACK = 3
    private const val SCORE_NON_OFFICIAL_PENALTY = -10
    private const val DURATION_TOLERANCE_SECONDS = 30L
    private const val MIN_TITLE_COMPARE_LENGTH = 3
    private const val MIN_ARTIST_NAME_LENGTH = 3

    private val NON_WORD_PATTERN = Regex("[^\\p{L}\\p{N}]+")

    private val NON_OFFICIAL_VARIANT_PATTERN =
        Regex(
            """\b(remix|remaster|cover|karaoke|instrumental|acapella|a cappella|reverb|slowed|sped[ _]?up|bass[ _]?boosted|nightcore|tutorial|lyrics|loop|8d|8d audio|extended|ai)\b""",
            RegexOption.IGNORE_CASE,
        )
}
