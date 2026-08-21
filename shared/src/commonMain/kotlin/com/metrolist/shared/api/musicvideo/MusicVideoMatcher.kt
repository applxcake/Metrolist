package com.metrolist.shared.api.musicvideo

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.MUSIC_VIDEO_TYPE_VIDEO
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.isVideoSong
import kotlin.math.abs

object MusicVideoMatcher {
    fun findBestTrackMatch(
        video: SongItem,
        candidates: List<YTItem>,
    ): SongItem? {
        val tracks = candidates.filterIsInstance<SongItem>().filterNot { it.isVideoSong }.filter { it.id != video.id }
        val artistIds = video.artists.mapNotNull { it.id }.toSet()
        val artistNames = video.artists.map { normalizeName(it.name) }.toSet()
        val titleMatches = tracks.filter { candidate -> titleMatches(video.title, candidate.title) }
        val eligibleTracks = titleMatches.ifEmpty { return null }
        val artistMatches =
            if (artistIds.isNotEmpty()) {
                eligibleTracks.filter { it.sharesArtistId(artistIds) }.ifEmpty { nameMatching(eligibleTracks, artistNames) }
            } else {
                nameMatching(eligibleTracks, artistNames)
            }
        return artistMatches.ifEmpty { eligibleTracks }.maxByOrNull { candidate ->
            scoreCandidate(video, candidate, artistNames) +
                if (candidate.musicVideoType?.contains("ATV", ignoreCase = true) == true) SCORE_AUDIO_TRACK else 0
        }
    }

    fun findBestMatch(
        track: SongItem,
        candidates: List<YTItem>,
    ): SongItem? {
        val videos =
            candidates
                .filterIsInstance<SongItem>()
                .filter { it.isVideoSong }
                .filter { it.id != track.id }
                .filter { durationCompatible(track.duration, it.duration) }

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
        val trackArtistNames =
            track.artists
                .map { normalizeName(it.name) }
                .filter { it.isNotBlank() }
                .toSet()

        val highConfidence =
            candidates.filter { candidate ->
                val titleMatches = titleMatches(candidate.title, track.title)
                val artistMetadataMatches =
                    if (trackArtistIds.isNotEmpty()) {
                        candidate.sharesArtistId(trackArtistIds)
                    } else if (trackArtistNames.isNotEmpty()) {
                        candidateMatchesTrackArtist(candidate.artists, trackArtistNames)
                    } else {
                        true
                    }
                val artistInTitle =
                    trackArtistNames.any { artist ->
                        artist.length >= MIN_ARTIST_NAME_LENGTH && normalizeTitle(candidate.title).contains(artist)
                    }
                val isOfficial = candidate.musicVideoType?.contains("OMV", ignoreCase = true) == true
                titleMatches &&
                    (
                        (
                            artistMetadataMatches &&
                                (isOfficial || normalizeTitle(candidate.title) == normalizeTitle(track.title))
                        ) ||
                            artistInTitle
                    )
            }

        return highConfidence.maxByOrNull { candidate ->
            scoreCandidate(track, candidate, trackArtistNames, applyArtistBonus = false)
        }
    }

    private val BRACKET_PATTERN = Regex("""\([^)]*\)|\[[^\]]*\]|\{[^}]*\}""")

    internal fun cleanCoreTitle(title: String): String {
        val withoutBrackets = title.replace(BRACKET_PATTERN, " ").trim()
        val cleaned = if (withoutBrackets.isNotBlank()) withoutBrackets else title
        return normalizeTitle(cleaned)
    }

    private fun titleMatches(
        videoTitle: String,
        trackTitle: String,
    ): Boolean {
        val normVideo = normalizeTitle(videoTitle)
        val normTrack = normalizeTitle(trackTitle)
        if (normVideo.isBlank() || normTrack.length < MIN_TITLE_COMPARE_LENGTH) return false
        if (normVideo == normTrack) return true

        val coreTrack = cleanCoreTitle(trackTitle)
        val coreVideo = cleanCoreTitle(videoTitle)

        if (coreTrack.isNotBlank() && coreVideo.isNotBlank()) {
            if (coreTrack == coreVideo) return true
            if (coreTrack.length >= MIN_TITLE_COMPARE_LENGTH && normVideo.contains(coreTrack)) return true
            if (coreVideo.length >= MIN_TITLE_COMPARE_LENGTH && normTrack.contains(coreVideo)) return true
        }

        return false
    }

    private fun nameMatching(
        videos: List<SongItem>,
        trackArtistNames: Set<String>,
    ): List<SongItem> =
        videos.filter { candidate ->
            candidateMatchesTrackArtist(candidate.artists, trackArtistNames) ||
                trackArtistNames.any { artist ->
                    artist.length >= MIN_ARTIST_NAME_LENGTH && normalizeTitle(candidate.title).contains(artist)
                }
        }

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

    internal fun normalizeTitle(title: String): String = title.lowercase().replace(NON_WORD_PATTERN, " ").trim()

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
            type.contains("OMV") -> {
                score += SCORE_OFFICIAL_VIDEO
            }

            type.contains("ATV") -> {
                // If we're looking for a real music video, a static art track is a poor match.
                // If we're looking for a "song" release from a video, an art track is perfect.
                score += if (isLookingForVideo) SCORE_STATIC_ART_TRACK_PENALTY else SCORE_GENERIC_VIDEO
            }

            type == MUSIC_VIDEO_TYPE_VIDEO || type.contains("UGC") -> {
                score += SCORE_GENERIC_VIDEO
            }
        }

        val trackTitle = normalizeTitle(track.title)
        val candidateTitle = normalizeTitle(candidate.title)
        if (trackTitle.isNotBlank()) {
            when {
                candidateTitle == trackTitle -> {
                    score += SCORE_EXACT_TITLE
                }

                candidateTitle.contains(trackTitle) -> {
                    score += SCORE_TITLE_CONTAINS_TRACK
                }

                candidateTitle.length >= MIN_TITLE_COMPARE_LENGTH && trackTitle.contains(candidateTitle) -> {
                    score +=
                        SCORE_TRACK_CONTAINS_TITLE
                }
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

    private const val SCORE_OFFICIAL_VIDEO = 4
    private const val SCORE_AUDIO_TRACK = 4
    private const val SCORE_GENERIC_VIDEO = 1
    private const val SCORE_STATIC_ART_TRACK_PENALTY = -5
    private const val SCORE_EXACT_TITLE = 3
    private const val SCORE_TITLE_CONTAINS_TRACK = 2
    private const val SCORE_TRACK_CONTAINS_TITLE = 1
    private const val SCORE_DURATION_CLOSE = 2
    private const val SCORE_CANDIDATE_ARTIST_MATCHES_TRACK = 3
    private const val SCORE_NON_OFFICIAL_PENALTY = -10
    private const val DURATION_TOLERANCE_SECONDS = 30L

    private const val MAX_VIDEO_DURATION_RATIO = 2L
    private const val MAX_VIDEO_DURATION_DELTA_SECONDS = 90L

    private fun durationCompatible(
        trackDuration: Long?,
        candidateDuration: Long?,
    ): Boolean {
        if (trackDuration == null || candidateDuration == null || trackDuration <= 0L || candidateDuration <= 0L) return true
        return candidateDuration <= trackDuration * MAX_VIDEO_DURATION_RATIO ||
            candidateDuration - trackDuration <= MAX_VIDEO_DURATION_DELTA_SECONDS
    }

    private const val MIN_TITLE_COMPARE_LENGTH = 3
    private const val MIN_ARTIST_NAME_LENGTH = 3

    private val NON_WORD_PATTERN = Regex("[^\\p{L}\\p{N}]+")

    private val NON_OFFICIAL_VARIANT_PATTERN =
        Regex(
            """\b(remix|remaster|cover|karaoke|instrumental|acapella|a cappella|reverb|slowed|sped[ -_]?up|bass[ -_]?boosted|nightcore|tutorial|lyrics?|lyric[ -]?video|lyrics[ -]?video|loop|8d|8d audio|extended|ai|live|live[ -]?performance|live[ -]?session|acoustic|visuali[sz]er|audio|audio[ -]?only|hq|hd|fan[ -]?made|reaction|behind[ -]?the[ -]?scenes|trailer|teaser|from[ -]?the[ -]?album|10[ -]?hours|1[ -]?hour|compilation|mashup|mega[ -]?mix|medley)\b""",
            RegexOption.IGNORE_CASE,
        )
}
