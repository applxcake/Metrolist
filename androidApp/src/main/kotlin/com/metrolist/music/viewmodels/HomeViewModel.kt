/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.viewmodels

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel
    @Inject
    constructor() : ViewModel() {
        private val _uiState = MutableStateFlow(HomeUiState())
        val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

        init {
            loadMockData()
        }

        fun selectFilter(filter: String) {
            _uiState.value = _uiState.value.copy(selectedFilter = filter)
        }

        private fun loadMockData() {
            viewModelScope.launch {
                _uiState.value =
                    HomeUiState(
                        filters = listOf("Podcasts", "Relax", "Workout", "Energize", "Feel good"),
                        selectedFilter = "Podcasts",
                        isLoading = false,
                        // Quick Access items
                        quickAccessItems =
                            listOf(
                                QuickAccessItem("1", "Carré or", "https://via.placeholder.com/100"),
                                QuickAccessItem("2", "Salon", "https://via.placeholder.com/100"),
                                QuickAccessItem("3", "Sugar Talking", "https://via.placeholder.com/100"),
                                QuickAccessItem("4", "After Hours", "https://via.placeholder.com/100"),
                                QuickAccessItem("5", "Dawn FM", "https://via.placeholder.com/100"),
                                QuickAccessItem("6", "The Roman...", "https://via.placeholder.com/100"),
                                QuickAccessItem("7", "Tears", "https://via.placeholder.com/100"),
                                QuickAccessItem("8", "My Man on Will...", "https://via.placeholder.com/100"),
                                QuickAccessItem("9", "Playlists", "https://via.placeholder.com/100"),
                            ),
                        // Keep listening
                        keepListeningItems =
                            listOf(
                                KeepListeningItem("1", "Sugar Talking", "Sabrina Carpenter", "https://via.placeholder.com/160"),
                                KeepListeningItem("2", "After Hours", "The Weeknd", "https://via.placeholder.com/160"),
                                KeepListeningItem("3", "Dawn FM", "The Weeknd", "https://via.placeholder.com/160"),
                                KeepListeningItem("4", "Stateside + Zara L...", "PinkPantheress", "https://via.placeholder.com/160"),
                                KeepListeningItem("5", "PinkPantheress", "PinkPantheress", "https://via.placeholder.com/160"),
                                KeepListeningItem("6", "Sabrina Carpenter", "Sabrina Carpenter", "https://via.placeholder.com/160"),
                            ),
                        // YouTube library
                        youtubeLibraryItems =
                            listOf(
                                LibraryChipItem("1", "Liked Music", "https://via.placeholder.com/24", "Auto playlist • 873 tracks"),
                                LibraryChipItem("2", "Carré or", "https://via.placeholder.com/24", "Showtc • 69 tracks"),
                                LibraryChipItem("3", "Salon", "https://via.placeholder.com/24", "Showtc • 30 tracks"),
                            ),
                        // New releases
                        newReleases =
                            listOf(
                                NewReleaseItem("1", "Kiss All The Time...", "Harry Styles", "Album", "https://via.placeholder.com/300x160"),
                                NewReleaseItem("2", "Midnight", "Zara Larsson", "Album", "https://via.placeholder.com/300x160"),
                                NewReleaseItem("3", "Don't Smile", "Sabrina Carpenter", "Single", "https://via.placeholder.com/300x160"),
                                NewReleaseItem("4", "After Hours", "The Weeknd", "Album", "https://via.placeholder.com/300x160"),
                            ),
                        // Forgotten favorites
                        forgottenFavorites =
                            listOf(
                                SongItem("1", "Read your Mind", "Sabrina Carpenter", "3:28", "https://via.placeholder.com/48"),
                                SongItem("2", "Starboy (feat. Daft Punk)", "The Weeknd", "3:51", "https://via.placeholder.com/48"),
                                SongItem("3", "Love Never Felt So Good", "Michael Jackson", "4:07", "https://via.placeholder.com/48"),
                                SongItem("4", "Espresso", "Sabrina Carpenter", "2:56", "https://via.placeholder.com/48"),
                                SongItem("5", "Blinding Lights", "The Weeknd", "3:20", "https://via.placeholder.com/48"),
                                SongItem("6", "Levitating", "Dua Lipa", "3:23", "https://via.placeholder.com/48"),
                            ),
                        // Podcasts
                        podcasts =
                            listOf(
                                PodcastItem("1", "Captain's Spea...", "Captains Speaking", "https://via.placeholder.com/80"),
                                PodcastItem("2", "Critique d'ap...", "Basti UI", "https://via.placeholder.com/80"),
                                PodcastItem("3", "Les actus Ré...", "Basti Sans MS", "https://via.placeholder.com/80"),
                                PodcastItem("4", "Podcast 4", "Author 4", "https://via.placeholder.com/80"),
                                PodcastItem("5", "Podcast 5", "Author 5", "https://via.placeholder.com/80"),
                            ),
                        // Recap
                        hasRecapPlaylists = true,
                        recapPlaylists =
                            listOf(
                                RecapItem("1", "2025", "2025 Recap", 100, Color(0xFF6750A4)),
                                RecapItem("2", "September-No...", "September Recap", 50, Color(0xFF9C4146)),
                                RecapItem("3", "June-August R...", "Summer Recap", 50, Color(0xFF386A20)),
                            ),
                        // Mood and Genres
                        moodAndGenres =
                            listOf(
                                MoodGenreItem("1", "German hip-hop"),
                                MoodGenreItem("2", "Blues"),
                                MoodGenreItem("3", "French hip-hop"),
                                MoodGenreItem("4", "1980s"),
                                MoodGenreItem("5", "Bollywood & Indian"),
                                MoodGenreItem("6", "Arabic"),
                                MoodGenreItem("7", "Arabic hip-hop"),
                                MoodGenreItem("8", "2010s"),
                            ),
                        // Similar to sections
                        similarToSections =
                            listOf(
                                SimilarToSection(
                                    artistId = "1",
                                    artistName = "Stateside + Zara La...",
                                    artistThumbnail = "https://via.placeholder.com/40",
                                    albums =
                                        listOf(
                                            AlbumItem(
                                                "1",
                                                "to hell with it",
                                                "PinkPantheress",
                                                "Album",
                                                "2021",
                                                "https://via.placeholder.com/140",
                                            ),
                                            AlbumItem(
                                                "2",
                                                "Heaven knows",
                                                "PinkPantheress",
                                                "Album",
                                                "2023",
                                                "https://via.placeholder.com/140",
                                            ),
                                            AlbumItem(
                                                "3",
                                                "In The Rain",
                                                "Addison Rae",
                                                "Single",
                                                "2024",
                                                "https://via.placeholder.com/140",
                                            ),
                                        ),
                                ),
                                SimilarToSection(
                                    artistId = "2",
                                    artistName = "The Weeknd",
                                    artistThumbnail = "https://via.placeholder.com/40",
                                    albums =
                                        listOf(
                                            AlbumItem(
                                                "4",
                                                "Don Toliver",
                                                "Don Toliver",
                                                "Album",
                                                "2023",
                                                "https://via.placeholder.com/140",
                                            ),
                                            AlbumItem("5", "Water", "Tyla", "Single", "2023", "https://via.placeholder.com/140"),
                                            AlbumItem(
                                                "6",
                                                "Majid Jordan",
                                                "Majid Jordan",
                                                "Album",
                                                "2022",
                                                "https://via.placeholder.com/140",
                                            ),
                                        ),
                                ),
                            ),
                    )
            }
        }

        data class HomeUiState(
            val filters: List<String> = emptyList(),
            val selectedFilter: String = "",
            val isLoading: Boolean = true,
            // Sections
            val quickAccessItems: List<QuickAccessItem> = emptyList(),
            val keepListeningItems: List<KeepListeningItem> = emptyList(),
            val youtubeLibraryItems: List<LibraryChipItem> = emptyList(),
            val newReleases: List<NewReleaseItem> = emptyList(),
            val forgottenFavorites: List<SongItem> = emptyList(),
            val podcasts: List<PodcastItem> = emptyList(),
            val hasRecapPlaylists: Boolean = false,
            val recapPlaylists: List<RecapItem> = emptyList(),
            val moodAndGenres: List<MoodGenreItem> = emptyList(),
            val similarToSections: List<SimilarToSection> = emptyList(),
        )

        data class QuickAccessItem(
            val id: String,
            val title: String,
            val thumbnail: String,
        )

        data class KeepListeningItem(
            val id: String,
            val title: String,
            val artist: String,
            val thumbnail: String,
        )

        data class LibraryChipItem(
            val id: String,
            val title: String,
            val thumbnail: String,
            val subtitle: String,
        )

        data class NewReleaseItem(
            val id: String,
            val title: String,
            val artist: String,
            val type: String,
            val thumbnail: String,
        )

        data class SongItem(
            val id: String,
            val title: String,
            val artist: String,
            val duration: String,
            val thumbnail: String,
        )

        data class PodcastItem(
            val id: String,
            val title: String,
            val author: String,
            val thumbnail: String,
        )

        data class RecapItem(
            val id: String,
            val year: String,
            val title: String,
            val trackCount: Int,
            val backgroundColor: Color,
        )

        data class MoodGenreItem(
            val id: String,
            val name: String,
        )

        data class AlbumItem(
            val id: String,
            val title: String,
            val artist: String,
            val type: String,
            val year: String,
            val thumbnail: String,
        )

        data class SimilarToSection(
            val artistId: String,
            val artistName: String,
            val artistThumbnail: String,
            val albums: List<AlbumItem>,
        )
    }
