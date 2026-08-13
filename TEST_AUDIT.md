# Test Audit

This is the post-cleanup retained inventory. Every current `@Test` method is classified KEEP.
Kotlin backtick identifiers are shown with their exact names and count as ordinary test methods.

## Audit Criteria

Retain tests protecting external contracts, security boundaries, parsers, persistence, migrations, IO, state transitions, concurrency, and meaningful algorithms. Exclude placeholders, inventories, direct formulas, trivial mappers, and deletion locks. Descriptions state the behavior or contract under test without copying fixture secrets or URLs.

## Summary

| Source set | File count | Test count |
|---|---:|---:|
| `commonTest` | 64 | 429 |
| `desktopTest` | 33 | 81 |
| `jvmTest` | 9 | 19 |
| `androidTest` | 2 | 8 |
| `test` | 15 | 42 |

## Retained Tests

### Source Set: `commonTest`

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/ArtistPageYearTest.kt`
- **artistAlbumsIncludeReleaseYear**: Parses album and single subtitles so their release years populate the artist page.
- **artistAlbumsWithoutYearStayNull**: Leaves an album year unset when the artist response provides no year.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/BrowseContinuationPagerTest.kt`
- **parsesShelfBeforeSectionListAndActionsInOrder**: Collects shelf, section-list, action, command, and endpoint items in response order while following the action token.
- **stopsOnCycleAndMaximum**: Stops pagination when a token repeats and limits traversal to the configured page count.
- **keepsItemsWhenAnOrdinaryPageFails**: Returns items collected before an ordinary continuation page fails.
- **propagatesCancellation**: Propagates coroutine cancellation from a continuation page source.
- **normalizesInitialAndNextTokensAndPreservesActionTokenPrecedence**: Trims the initial and next tokens and follows an action token before lower-priority continuation tokens.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/BrowsePageSectionsTest.kt`
- **browsePageFollowsShelfContinuationWhenFirstPageIsEmpty**: Loads an empty first shelf's continuation so playlist tracks are not lost.
- **accountBrowseShelfContinuationKeepsLoginContext**: Sends the account synchronization context on both the initial browse request and its shelf continuation.
- **publicBrowseShelfContinuationStaysAnonymous**: Omits account synchronization context when loading a public browse page and its continuation.
- **browsePageParsesListShelfDirectlyWhenContentsPresent**: Reads tracks directly from a populated playlist shelf without requesting a continuation.
- **browsePageFollowsActionBasedShelfContinuation**: Reads playlist tracks returned through an action-based continuation response.
- **browsePageWithoutShelfContinuationStaysSinglePage**: Does not issue another request when an empty browse page has no shelf continuation.
- **browsePageUsesSecondaryContentsOverHeaderOnlyTabs**: Uses populated secondary contents instead of a header-only tab when building browse sections.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/ContinuationPagerTest.kt`
- **findsTokensInCommandsAndNestedShelves**: Finds a continuation token nested inside a command's continuation item.
- **doesNotGuessWhenResponseContainsMultipleContinuationBranches**: Returns no single token when a response contains multiple continuation branches.
- **ignoresSuggestionReloadTokens**: Excludes suggestion reload tokens from forward pagination.
- **ambiguousContinuationMarksPageIncomplete**: Marks the collected result incomplete when the current page has ambiguous continuation data.
- **repeatedTokenMarksResultIncomplete**: Stops on a repeated continuation token and marks the result incomplete after retaining its items.
- **failedPageMarksResultIncompleteWithoutLosingCollectedItems**: Marks a result incomplete after a page failure without discarding previously collected items.
- **cancellationIsNeverConvertedToPartialSuccess**: Propagates coroutine cancellation instead of returning collected pages as a successful partial result.
- **finalPageMarksResultComplete**: Marks the result complete after collecting a page with no continuation token.
- **collectsMoreThanFiveHundredItemsInSourceOrder**: Collects all six hundred items in page order rather than imposing a five-hundred-item cap.
- **collectsEveryContinuationBranch**: Traverses track and suggestion branches and preserves their breadth-first item order.
- **repeatedBranchTokenMarksResultIncomplete**: Stops a branch that repeats its token and marks the combined result incomplete.
- **convergingBranchesReuseAlreadyLoadedPage**: Reuses a page reached by two branches instead of loading the shared token twice.
- **cycleBetweenInitialBranchesMarksResultIncomplete**: Detects a cycle between initial branches and marks the result incomplete after collecting each branch once.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/HomePageParsingTest.kt`
- **exploreKeepsMoodAndGenresShelfSeparateFromCategoryChips**: Separates explore category chips from the mood-and-genre shelf and preserves both their titles and browse IDs.
- **homeContinuationKeepsShelvesAndNextToken**: Parses continuation shelves with their row styles and returns the next page token.
- **browseContinuationMarksListShelvesAsPersonalOnlyWhenRequested**: Marks list shelves personal only when the caller requests personal browse sections.
- **userPlaylistsIncludesEveryPlaylistInLibraryGrid**: Extracts every playlist entry from the library grid, including system and user playlists.
- **homeMarksPlaylistShelvesAsPersonalWithoutDependingOnLocalizedTitle**: Identifies personal playlist shelves by renderer type rather than by localized titles.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/PlaylistBrowseIdTest.kt`
- **failedBrowseDoesNotCreateGenericPlaylist**: Returns no playlist when the browse request fails instead of fabricating a generic entry.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/PlaylistSectionsTest.kt`
- **playlistSongsExcludesSuggestions**: Separates track sections from suggestions so playlist songs omit suggested items.
- **sectionListContinuationKeepsSuggestionsSeparate**: Stores suggestions from a section-list continuation separately from playlist songs.
- **playlistReadsEveryContinuationActionAndCommand**: Collects playlist tracks from continuation actions and commands across successive responses.
- **playlistReadsTrackAndSuggestionContinuationBranches**: Traverses track and suggestion branches, including nested and titleless suggestion shelves.
- **suggestionReloadTokenDoesNotBecomeForwardPagination**: Ignores a suggestion reload token while following the actual forward continuation.
- **contextOnlyResponseDoesNotCreatePlaceholderPlaylist**: Returns an empty playlist for a context-only response without a usable playlist payload.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/ScrobblingApiTest.kt`
- **lastFmTreatsHttpAndApiErrorsAsFailures**: Reports both HTTP failures and Last.fm API errors, classifying them as retryable or authentication failures.
- **lastFmRejectsIgnoredScrobble**: Rejects a Last.fm scrobble response that reports the track as ignored.
- **listenBrainzValidatesTokenAndSubmissionFailures**: Accepts a valid ListenBrainz token response and reports failed submissions as failures.
- **transientStatusesAndRetryAfterArePreserved**: Preserves retry classification and converts a Retry-After header from seconds to milliseconds.
- **cancellationIsNotConvertedToFailure**: Propagates cancellation from both scrobbling clients instead of wrapping it as a failure result.
- **listenBrainzRequiresServerUsername**: Rejects a ListenBrainz token response that lacks the server-provided username.
- **getFriends_parsesFriendList**: Parses friend names, profile fields, and available image data from a Last.fm friend list.
- **getRecentTrack_parsesNowPlayingTrack**: Parses a Last.fm now-playing track and retains its now-playing marker without a played date.
- **getRecentTrack_parsesLastPlayedTrack**: Parses a previously played track with its artist and timestamp while leaving now-playing data absent.
- **getRecentTrack_returnsNullWhenNoTracks**: Returns null when the Last.fm recent-track response contains no track entries.
- **getRecentTrack_returnsFailureOnApiError**: Returns a failure when Last.fm reports an API error for recent tracks.
- **getFriends_handlesSingleFriendObject**: Normalizes a single Last.fm friend object into a one-item friend list.
- **getFriends_returnsEmptyWhenNoFriends**: Returns an empty friend list when Last.fm reports no users.
- **getFriends_returnsFailureOnApiError**: Returns a failure when Last.fm reports an API error for friends.
- **getFriends_skipsNonObjectFriendEntries**: Ignores malformed non-object entries while retaining valid Last.fm friends.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/SearchContinuationTest.kt`
- **continuationShelfReturnsItemsAndNextToken**: Parses search continuation items together with the shelf's next-page token.
- **continuationRendererProvidesTokenAndIsNotAnItem**: Extracts a token from a continuation renderer without counting that renderer as a search item.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/YouTubeAccountParserTest.kt`
- **accountMenuFallbackParsesProfileFields**: Extracts the active account's name, email, handle, and largest thumbnail from the fallback menu shape.
- **accountsListFallbackFindsPopupAndPageItems**: Combines account items from a popup menu and channel-switcher page, including selection and page ID data.
- **accountMenuFallbackReturnsNullWithoutActiveHeader**: Returns null when the fallback account menu has no active account header.
- **accountMenuUsesFallbackWhenTypedShapeDoesNotContainHeader**: Falls back to relocated account data when the typed response has no usable header.
- **accountsListMergesTypedAndRelocatedShapes**: Merges account entries from typed and relocated response shapes in source order.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/YouTubeItemParserTest.kt`
- **parsesResponsiveSongDurationAndPlaylistIdentity**: Parses a responsive song's clock duration, playlist-set identity, artist link, and absent album.
- **parsesAlbumYearWithoutTreatingItAsDuration**: Reads a four-digit album year as metadata rather than as a duration.
- **treatsFirstAmbiguousSongLinkAsArtistAndSecondAsAlbum**: Assigns the first ambiguous linked subtitle to the artist and the second to the album.
- **keepsUnlinkedArtistWhenOnlyAmbiguousLinkIsAlbum**: Retains an unlinked artist name when the only linked subtitle identifies the album.
- **parsesQuickPickArtwork**: Normalizes quick-pick thumbnail dimensions to the artwork URL used by the song item.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/YouTubeMetadataParsingTest.kt`
- **parsesClockDurationsButNotYears**: Converts valid minute-second and hour-minute-second strings to seconds while rejecting years and invalid fields.
- **extractsOnlyListQueryParameterFromCanonicalUrl**: Extracts only the `list` query parameter from a canonical playlist URL and rejects watch URLs.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/YouTubeRepositoryFailureTest.kt`
- **episodeSaveRejectsHttpFailure**: Returns false when saving an episode receives an HTTP service failure.
- **repositoryDoesNotSwallowCancellation**: Propagates cancellation raised during repository retry handling.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/YouTubeVoteAuthenticationTest.kt`
- **loggedOutVotesStayLocal**: Performs like, dislike, and unlike operations locally without sending requests when logged out.
- **rejectedVoteClearsStaleSession**: Clears stale cookie authentication after a vote request is rejected as unauthorized.
- **delayedRejectionDoesNotClearNewSession**: Leaves a newly replaced session intact when an earlier vote request later receives unauthorized.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/artwork/AnimatedArtworkServiceTest.kt`
- **propagatesRequestCancellation**: Propagates request cancellation from the artwork lookup instead of converting it to a missing cover.
- **singleSongWithoutAlbumPrefersSelfTitledSingleOverAlbum**: Chooses a self-titled single's animated cover when a song has no album.
- **singleSongWithExplicitSingleAlbumPrefersSingle**: Chooses the explicitly named single cover over another matching album.
- **albumTrackWithMatchingAlbumKeepsAlbumCover**: Chooses the matching album cover for a song belonging to that album.
- **videoResultsAreSkipped**: Ignores music-video search results while selecting an animated song cover.
- **onlyVideoResultsReturnNull**: Returns null and avoids album lookups when search results contain only videos.
- **albumlessSongWithOnlyAlbumMatchReturnsNull**: Returns null when an albumless song has no valid single match.
- **staleOldVersionCacheEntryIsBypassed**: Ignores a cache entry from an obsolete cache version and performs a fresh lookup.
- **untrustedCachedUrlIsDroppedAndNotServed**: Rejects an untrusted cached URL and serves a newly resolved trusted cover instead.
- **freshCacheEntryIsServedWithoutRefetch**: Serves a fresh trusted cache entry without contacting the artwork APIs.
- **expiredCacheEntryIsRefetched**: Refetches artwork after the cached entry expires.
- **untrustedUserInfoUrlIsDroppedAndNotServed**: Rejects a user-info URL that disguises an untrusted host and resolves a trusted cover.
- **untrustedMasterUrlIsNotFetchedOrResolved**: Refuses to fetch or resolve a master playlist hosted on an untrusted domain.
- **portAndSuffixVariantsAreEnforcedOnCacheLoad**: Accepts only cache URLs with approved ports and file suffixes.
- **albumKeyAndTitleKeyForSameComponentDoNotAlias**: Keeps album-based and title-based lookups distinct when their names overlap.
- **pipeInArtistAndAlbumDoesNotAliasCacheKey**: Encodes artist and album components safely so pipe characters cannot create colliding cache keys.
- **liveVariantTitleDoesNotResolveToAnotherAlbumsAnimatedCover**: Avoids using another album's cover for a live song variant.
- **variantTitleResolvesToItsOwnSelfTitledSingleCover**: Resolves a live variant to its own self-titled single cover rather than related releases.
- **variantAndBaseTitleWithSameAlbumDoNotAliasCacheKey**: Keeps variant and base song titles separate in the cache even when their album matches.
- **liveAlbumTrackWithPlainTitleDoesNotResolveToBaseAlbumsAnimatedCover**: Does not assign a base album cover to a plain-title track from a live album.
- **variantWithoutOwnReleaseInSearchResultsReturnsNullNotBaseCover**: Returns null when a variant has no matching release instead of using a base cover.
- **albumLessVariantDoesNotResolveToMislabeledCollectionCover**: Rejects a mislabeled collection match for an albumless variant.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/innertube/InnerTubeRetryTest.kt`
- **retriesTransientHttpStatuses**: Retries a browse request after transient HTTP failures and returns the successful response.
- **doesNotRetryPermanentHttpStatuses**: Fails an unauthorized browse request immediately without retrying the permanent HTTP status.
- **neverRetriesMutations**: Returns a mutation's transient HTTP failure after its single request instead of retrying the side effect.
- **neverRetriesMutationTransportFailures**: Propagates a mutation transport exception after one attempt rather than replaying the mutation.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/innertube/InnerTubeSessionTest.kt`
- **concurrentMissingVisitorDataRequestsShareOneFetch**: Coalesces concurrent visitor-data misses for one session snapshot into a single service-worker request.
- **publicFreshVisitorDataRequestReplacesExistingValue**: Stores freshly fetched public visitor data over the session's previous visitor value.
- **concurrentMissingVisitorDataRequestsShareFailedFetch**: Shares a failed visitor-data fetch and retries it once before returning null to all callers.
- **serviceWorkerFailureFallsBackToHomepageVisitorData**: Retries service-worker visitor lookup and then extracts visitor data from the homepage response after service-worker failure.
- **cancellingFirstVisitorDataCallerDoesNotCancelSharedFetch**: Keeps the shared visitor-data fetch alive when its first awaiting caller is cancelled.
- **cancellingVisitorDataWaiterDoesNotCancelSharedFetch**: Keeps a shared visitor-data fetch alive when a later waiter is cancelled.
- **sessionChangeCancelsPinnedPlaybackRegistration**: Cancels playback registration pinned to an old session when the cookie identity changes.
- **bulkSessionReplacementNeverPublishesMixedIdentity**: Publishes session fields atomically so snapshots contain one complete identity rather than mixed replacement values.
- **browseSendsVisitorDataWhenRegionOverrideInactive**: Adds visitor data to browse headers and the request context while no region override is active.
- **searchSendsVisitorData**: Adds visitor data to search headers and the request context during normal region handling.
- **browseSuppressesVisitorDataWhenRegionOverrideActive**: Removes visitor data from browse headers and the request context while a region override is active.
- **searchSuppressesVisitorDataWhenRegionOverrideActive**: Removes visitor data from search headers and the request context while a region override is active.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/innertube/models/body/EditPlaylistBodyTest.kt`
- **setPlaylistDescriptionActionUsesExpectedMutationPayload**: Serializes a playlist-description mutation with the `ACTION_SET_PLAYLIST_DESCRIPTION` action code and supplied description.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/innertube/models/response/BrowseResponseTest.kt`
- **decodesResponsivePlaylistHeaderAndMicroformatDescription**: Decodes playlist descriptions from both the responsive header runs and the microformat data renderer.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/innertube/sabr/SabrAudioStreamTest.kt`
- **emitsCompleteInitializationAndMediaSequence**: Emits initialization bytes followed by media bytes from a complete UMP response.
- **emitsInitializationBeforeSabrResponseCompletes**: Delivers the initialization chunk before the streaming HTTP response has finished producing its media tail.
- **rejectsEndOfTrackBeforeInitializationMetadataEndSegment**: Rejects an end-of-track marker that arrives before the initialization metadata's declared final segment.
- **retriesTransientSabrHttpFailureBeforePlaybackStarts**: Retries a transient SABR HTTP failure before emitting playback data.
- **followupRequestUsesDownloadedBoundaryInsteadOfPlaybackPosition**: Encodes the downloaded media boundary as the follow-up player time instead of the current playback position.
- **waitsForPlaybackBeforeExceedingServerReadaheadTarget**: Delays a follow-up request until playback reaches the server's audio readahead target.
- **initialMediaTimeStartsNearSeekTargetAndAcceptsNonzeroFirstSegment**: Starts a seek request at the target time and accepts the server's nonzero first media sequence and timestamp.
- **protectionPendingWithoutMediaIsTypedAsAttestationFailure**: Converts a protection-pending response with no media into an attestation-required failure.
- **protectionPendingPersistsUntilLaterMediaStarvation**: Retains pending protection after buffered media and reports attestation failure only when the later request starves.
- **repeatedPendingStatusHonorsServerRetryBudgetEvenWithMedia**: Stops after the server-declared protection retry budget is exhausted even when each response contains media.
- **zeroProtectionRetryBudgetFailsOnFirstPendingResponse**: Fails the first protection-pending response when the server grants zero retries.
- **protectionRequiredIsImmediateEvenWhenResponseContainsMedia**: Fails immediately for protection-required status without consuming media in the same response.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/innertube/sabr/SabrCoreTest.kt`
- **mobileWebSabrUsesMobileRequestOrigin**: Builds mobile-web SABR bootstrap data with `https://m.youtube.com` as the request origin.
- **umpReaderHandlesEveryPossibleChunkBoundary**: Reassembles UMP parts correctly when encoded data is fed in every tested chunk size.
- **processorJoinsMediaPartsByHeaderId**: Accumulates media fragments under their header ID and emits one segment at the declared content length.
- **processorRejectsContentLengthMismatch**: Raises a protocol error when media-end arrives before the bytes declared by its media header.
- **processorRejectsCompressedSelectedMedia**: Rejects compression metadata for a media format selected for collection.
- **processorDoesNotCollectDiscardedVideo**: Ignores media whose format fails the collection predicate for discarded video.
- **formatInitializationPreservesCompletenessMetadata**: Decodes format initialization duration and end-segment metadata alongside the selected format.
- **processorDecodesPackedContextSendingPolicy**: Decodes packed start, stop, and discard context IDs into the corresponding policy sets.
- **nextRequestPolicyPreservesPacingFields**: Decodes SABR readahead, elapsed-time, backoff, minimum-readahead, and playback-cookie fields.
- **formatIdentityUsesLastModifiedAndXtags**: Treats itag, last-modified value, and xtags as the complete identity of a SABR format.
- **firstAudioOnlyRequestMatchesReferenceEncoder**: Encodes the initial audio-only SABR request with the expected protobuf wire fields and no playback cookie.
- **followupRequestWritesPlayerTimeOnlyInsideClientAbrState**: Places follow-up player time inside client ABR state while keeping onesie start time absent and preserving the po token.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/lyrics/BetterLyricsProviderTest.kt`
- **getLyricsDoesNotSwallowCancellation**: Propagates cancellation from the lyrics HTTP request instead of returning an empty result.
- **ttmlParserRejectsDoctypeAndExternalEntities**: Rejects TTML containing a doctype and external entity rather than resolving unsafe XML.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/lyrics/LyricsMultipleSpacesTest.kt`
- **testMlxParserPreservesMultipleSpaces**: Preserves repeated spaces and trailing-space metadata when parsing MLX word timings.
- **testTtmlPreservesMultipleSpaces**: Preserves repeated spaces and trailing-space metadata when converting TTML spans to MLX.
- **testLyricsPlusPreservesMultipleSpaces**: Preserves repeated spaces from Lyrics Plus word entries during MLX conversion.
- **testTtmlInterSpanSpacePreservation**: Retains the space between adjacent TTML spans without adding an extra rendered word.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/lyrics/LyricsTranslationClientTest.kt`
- **keylessDeepLUsesAnonymousOneshotEndpoint**: Sends keyless DeepL translations to the anonymous oneshot host and maps the returned lines.
- **googleTranslationPreservesLineMarkers**: Uses line markers to reconstruct separate translated lines from Google's combined response.
- **geminiRequestStripsAdditionalProperties**: Omits unsupported `additionalProperties` fields from Gemini's generated schema request.
- **anthropicRequestUsesToolSchemaAndAnthropicHeaders**: Sends Anthropic credentials and version headers with a named translation tool schema.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/lyrics/romanizer/LyricsRomanizerTest.kt`
- **romanizesChineseAsToneMarkedPinyin**: Converts Chinese lyrics to tone-marked pinyin with word spacing.
- **preservesPunctuationAroundPinyin**: Keeps Chinese punctuation in place while romanizing surrounding text to pinyin.
- **romanizesJapaneseKanjiAndKanaWithKuromoji**: Converts mixed Japanese kanji and kana to spaced Kuromoji romanization.
- **romanizesJapaneseKanaOnlyWithKuromoji**: Converts kana-only Japanese lyrics to their Kuromoji romanization.
- **romanizesArabicCommonWordsAndMultiWord**: Romanizes common Arabic words and phrases with appropriate word boundaries.
- **romanizesArabicSunAndMoonLetters**: Applies Arabic definite-article pronunciation for sun and moon letters.
- **romanizesArabicTaMarbutaAndPrepositions**: Handles Arabic ta marbuta endings and attached prepositions in romanized output.
- **romanizesUnvoweledArabicWordsAndPhrases**: Resolves unvoweled Arabic words and phrases into readable romanization.
- **romanizesArabicMultiWordIdiomsAndProperNames**: Handles Arabic idioms, dialectal phrases, and proper names across multiple words.
- **romanizesArabicMorphologicalPatternsAndDialects**: Applies morphological reconstruction to Arabic patterns and dialect-specific vocabulary.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/musicvideo/MusicVideoCounterpartTest.kt`
- **parsesSongToVideoCounterpartAndSegments**: Extracts the authoritative video ID and maps a song position through the wrapper's segment offset.
- **reversesVideoToSongCounterpartAndSegments**: Reverses the wrapper mapping from a counterpart video position back to the song position.
- **findsWrapperAfterOrdinaryQueueItem**: Scans past ordinary queue renderers to locate the authoritative counterpart wrapper.
- **malformedSegmentsKeepAuthoritativePairWithoutMap**: Retains the authoritative counterpart IDs while omitting the position map when segment duration data is malformed.
- **ordinaryQueueHasNoAuthoritativeCounterpart**: Returns no counterpart for an ordinary queue video renderer without a wrapper relationship.
- **mapsMultipleSegmentsAndClampsUnmappedPositions**: Maps positions within each segment and clamps gaps or out-of-range positions to the nearest segment boundary.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/musicvideo/MusicVideoMatcherTest.kt`
- **findsOfficialVideo_overOtherVariants**: Ranks an official music video above lyric, bass-boosted, and other variant types.
- **prefersExactTitleMatch**: Gives an exact title match priority over a title with an appended year.
- **prefersArtistMatchingCandidate_overTitleOnlyMatch**: Ranks a title-and-artist match above an otherwise identical title from a cover band.
- **fallsBackToTitleOnly_whenNoArtistMatches**: Rejects title-only candidates when none has a matching artist.
- **penalizesNonOfficialVariants**: Penalizes karaoke, slowed, and remix title variants below the plain official candidate.
- **penalizesExtendedAndAiVariants**: Penalizes extended and AI-cover titles below a plain video candidate.
- **extendedAiCoverLosesToUgcOfficialWhenPenalized**: Allows a penalized extended cover to lose to an official UGC candidate with the stronger variant score.
- **skipsTitleScoringWhenTrackTitleIsBlank**: Avoids title scoring for a blank track title and returns no unrelated candidate.
- **treatsNullAndZeroDurationsAsNonMatching**: Treats null and zero candidate durations as unavailable for duration matching.
- **durationBoundaryAtThirtySeconds**: Treats a duration difference of exactly thirty seconds as a matching boundary.
- **prefersArtistIdMatch_overSameNameCoverBand**: Prefers an artist-ID match over a same-name candidate with a different artist ID.
- **fallsBackToNameMatching_whenNoArtistIdMatches**: Does not use artist names when the track has IDs but no candidate ID matches.
- **fallsBackToNameMatching_whenTrackHasNoArtistIds**: Uses artist-name matching when the track has no artist IDs.
- **fallsBackToTitleScoring_whenStudioArtistHasNoMatches**: Rejects title matches when the studio artist has no candidate artist match.
- **ignoresTheTrackItself**: Excludes the source track ID before selecting a music-video candidate.
- **returnsNullWhenNoCandidateIsAVideoSong**: Returns null when all candidates lack a music-video type.
- **titleMatchingIgnoresPunctuationAndCase**: Normalizes punctuation and case before comparing titles.
- **matchesExtendedTitleWhenExactUnavailable**: Accepts an official-video title extension when no exact title is available.
- **durationClosenessBreaksTies**: Uses duration closeness to break otherwise equal title-and-artist matches.
- **prefersCandidateWhoseArtistNameMatchesTrackArtist**: Prefers the candidate whose artist name matches the track artist over a cover artist.
- **nameMatchingUsesContains_notExactMatch**: Accepts an artist name containing the track artist name rather than requiring exact equality.
- **artistMatchBonusBreaksTies_inAllVideosFallback**: Uses an artist-match bonus to break ties in the all-videos fallback tier.
- **matchesTrackWithMultipleArtists**: Matches a candidate when any one of the track's artist IDs matches.
- **matchesCandidateWithMultipleArtists**: Matches a candidate when any one of its multiple artist IDs matches the track.
- **handlesEmptyArtistListOnTrack**: Falls back to title scoring when the source track has no artists.
- **shortCandidateTitleDoesNotFalseMatch**: Rejects a short candidate title that would otherwise be a substring false match.
- **shortArtistNameDoesNotFalseMatch**: Rejects a short artist name that would otherwise be a substring false match.
- **artistBonusOnlyAppliedInFallbackTier**: Applies the artist bonus only in the fallback tier, preserving the primary exact candidate order.
- **rejectsTitleMatchFromUnrelatedArtist**: Rejects a title match from an unrelated artist even when its video type is eligible.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/api/musicvideo/MusicVideoResolverTest.kt`
- **searchesWithTitleArtistAndVideoFilter**: Searches with the title, artist, official-video suffix, and `SearchFilter.VIDEO` before applying matcher selection.
- **authoritativeCounterpartWinsWithoutSearch**: Returns an authoritative counterpart result and skips search when the lookup provides one.
- **missingAuthoritativeCounterpartFallsBackToSearch**: Runs the video search when authoritative counterpart lookup returns null.
- **authoritativeTrackCounterpartReturnsMetadataAndReverseMap**: Returns the looked-up track metadata with its counterpart position map for reverse resolution.
- **authoritativeLookupFailureFallsBackToSearch**: Treats an ordinary counterpart lookup failure as a search fallback.
- **authoritativeLookupPropagatesCancellation**: Propagates cancellation from counterpart lookup instead of converting it to a search result.
- **authoritativeHitCachesBySourceVideoId**: Caches an authoritative hit by source video ID even when the track title later changes.
- **cachesResultWithoutSearchingAgain**: Reuses a found result from the in-memory cache without issuing a second search.
- **cachesNegativeResultAfterSuccessfulEmptySearch**: Caches `NotFound` after a successful empty search and reuses it on the next lookup.
- **doesNotCacheWhenSearchThrows**: Returns `Error` for a thrown search and retries the search on the next lookup.
- **usesTitleOnlyQueryWhenNoArtist**: Omits the artist portion while retaining the official-video suffix when artist names are blank.
- **propagatesCancellation**: Propagates cancellation from the search operation rather than returning an error result.
- **persistsCacheAcrossInstances**: Stores cache entries in settings so a new resolver instance can reuse them.
- **reSearchesAfterCacheEntryExpires**: Performs a fresh search after a found cache entry exceeds its TTL.
- **negativeCacheExpiresBeforeFoundCache**: Expires a negative cache entry sooner than a found entry and searches again.
- **evictsOldestEntriesBeyondCapacity**: Evicts the oldest cache entry when adding an entry beyond the configured capacity.
- **evictMappingForcesReSearch**: Removes a track's mapping so its next resolution performs another search.
- **cacheKeyIgnoresArtistOrder**: Uses an order-independent artist component while keeping a single-artist key distinct.
- **deduplicatesConcurrentLookupsForSameKey**: Shares one in-flight lookup among concurrent requests for the same cache key.
- **clearCacheCancelsInFlightLookups**: Cancels in-flight lookups when the resolver cache is cleared.
- **cacheKeyWithBlankArtistNames**: Normalizes blank artist names so repeated lookups share one cache key.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/backup/BackupFormatTest.kt`
 - **currentAndOlderFormatsAreSupported**: Accepts the current backup format and the supported older format for Android and desktop manifests.
 - **newerFormatIsRejected**: Rejects a backup manifest whose format version is newer than the application supports.
 - **databaseCompatibilityUsesVersionAndRoomIdentity**: Requests database conversion when the restored version or Room identity differs and skips conversion for an identical database.
 - **newerDatabaseVersionIsRejected**: Rejects database conversion when the restored version is newer than the current schema.
 - **legacySpeedDialIndexAvoidsWindowFunctionsAndEscapesTheTable**: Builds legacy speed-dial SQL without window functions while escaping quoted table names and preserving the expected alias.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/content/AiSlopBlocklistTest.kt`
 - **parsesOnlySupportedChannelEntries**: Parses comments, channel handles, and channel IDs while excluding malformed blocklist entries.
 - **matchesSongArtistByChannelIdOrExactHandle**: Blocks a song when its artist matches a listed channel ID or exact handle, but not a spaced near-match.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/db/entities/SpeedDialItemTest.kt`
 - **supportedItemsRoundTripToTheirOriginalType**: Restores each supported speed-dial item as its original YTItem subtype and preserves podcast author metadata.
 - **artistNamesAndNullableIdsRoundTripWithoutDelimiterLoss**: Restores artist names containing delimiters and nullable artist IDs without changing the serialized song metadata.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/deviceconnect/DeviceConnectCryptoTest.kt`
 - **ecdhSharedSecretMatches**: Derives the same non-empty ECDH secret from either participant's private key and the other participant's public key.
 - **hkdfIsDeterministic**: Produces identical 32-byte HKDF-SHA256 output for repeated calls with the same inputs.
 - **aesGcmRoundTrip**: Encrypts and decrypts a payload with AES-GCM while producing ciphertext larger than the plaintext.
 - **aesGcmFailsWithWrongKey**: Rejects AES-GCM decryption when the ciphertext is opened with a different derived key.
 - **accountProofVerifiesForSameSecret**: Accepts an account proof for its original secret and rejects it for a different secret.
 - **fingerprintsMatchForSameSecret**: Generates equal account fingerprints for equal secrets and different fingerprints for different secrets.
 - **protocolSerializationRoundTrip**: Serializes and decodes wire and authentication-proof payloads without losing their protocol fields.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/deviceconnect/DeviceConnectUrlTest.kt`
 - **formatsIpv4Host**: Builds a device-connect WebSocket URL with an IPv4 host, port, and connect path.
 - **bracketsIpv6Host**: Brackets an IPv6 host when building the device-connect WebSocket URL.
 - **encodesIpv6ScopeZone**: Percent-encodes an IPv6 scope zone in the device-connect WebSocket URL.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/listentogether/network/ListenTogetherServerUrlPolicyTest.kt`
 - **allowsEncryptedRemoteServers**: Allows encrypted Listen Together connections to remote servers.
 - **allowsCleartextOnlyForLocalNetworks**: Allows cleartext Listen Together connections for local addresses but rejects public hosts.
 - **rejectsInvalidPortsAndSchemes**: Rejects unsupported URL schemes and out-of-range server ports.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/listentogether/network/ServerClockTest.kt`
 - **sampleMapsServerTimeToMonotonicTime**: Maps server timestamps onto monotonic time and advances the estimate with elapsed local time.
 - **playingPositionAgesUsingServerClockAndClampsToDuration**: Advances a playing position by server-clock time, clamps it to duration, and leaves paused positions unchanged.
 - **invalidSamplesAreRejected**: Rejects samples with invalid timing and leaves the clock without a usable mapping.
 - **delayedAndHighLatencySamplesDoNotMoveClock**: Ignores delayed or high-latency samples without disturbing the existing clock estimate.
 - **resetClearsClockMapping**: Clears recorded samples and the current server-time mapping when the clock resets.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/model/CollectionSortTest.kt`
 - **filtersAndSortsUsingCollectionMeta**: Filters a named collection and orders the remaining songs by collection date or size metadata.
 - **newestAndOldestSortRespectsNullMeta**: Keeps songs with missing collection metadata in a stable position for newest and oldest ordering.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/model/ContentFiltersTest.kt`
 - **explicitFilterOnlyRemovesSongs**: Removes explicit songs when requested while retaining explicit non-song items and all items when filtering is disabled.
 - **explicitOnlyFilterKeepsExplicitSongsAndNonSongItems**: Keeps only explicit items when requested, including explicit albums, and otherwise returns the original list.
 - **shortSongFilterUsesExclusiveThresholdAndKeepsUnknownDurations**: Hides songs shorter than the duration threshold while retaining songs at the threshold, unknown durations, and non-song items.
 - **videoFilterRemovesMusicVideoTypesAndKeepsArtistVideos**: Hides official music-video types while retaining artist videos, podcast episodes, and non-song items.
 - **isVideoSongRecognizesOfficialUgcAndPlainVideoTypes**: Classifies official, UGC, and plain video types as video songs while excluding artist videos, clean songs, and podcast episodes.
 - **musicVideoSwitchAllowsArtistTracksButNotOfficialVideos**: Allows switching artist-track variants to music video playback but not official videos or non-video songs.
 - **podcastFilterOnlyRemovesPodcastItemsAndMarkedSongs**: Removes podcast items, episodes, and podcast-marked songs while retaining ordinary songs and albums.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/model/HistorySortTest.kt`
 - **filtersAndSortsStably**: Filters history by artist and applies newest, title, and play-time ordering without disturbing expected ties.
 - **albumFilterMatch**: Matches history entries by album name while excluding entries without that album.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/model/PlaylistSongSortingTest.kt`
 - **supportsEveryPlaylistSortWithoutMutatingInput**: Applies ascending date, title, artist, album, duration, and year ordering without changing the source list.
 - **descendingSupportsEveryPlaylistSortAndKeepsTiesStable**: Applies descending ordering for every playlist sort while preserving the input order of equal values.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/model/SongItemSerializationTest.kt`
 - **olderPersistedQueueItemsUseMetadataDefaults**: Decodes queue JSON from before newer metadata fields existed with null defaults for those fields.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/playback/MusicQueueTest.kt`
 - **duplicatesArePreservedUnlessPreventionIsRequested**: Adds duplicate queue occurrences by default and removes them when duplicate prevention is requested.
 - **removeAndRestorePreservesDuplicateOccurrencesAndCurrentIndex**: Restores removed duplicate occurrences and the previously selected index after queue edits.
 - **restoreKeepsPlaybackAdvanceMadeAfterRemoval**: Retains playback advancement made while an item was removed before restoring the queue.
 - **removeAndRestoreWhileShuffledPreservesCanonicalOrder**: Restores removed items while shuffled and recovers the original canonical order after unshuffling.
 - **snapshotPreservesDisplayedCanonicalOrderIndexShuffleAndDuplicates**: Restores displayed items, canonical items, index, shuffle state, and duplicate occurrences from a snapshot.
 - **emptyAndOutOfRangeSnapshotsAreSafe**: Safely restores empty and out-of-range snapshots with valid empty-queue indexes and navigation results.
 - **snapshotRoundTripKeepsExactOccurrenceOrder**: Preserves the exact order and identity of duplicate occurrences across a snapshot round trip.
 - **restoreFallsBackToDisplayedOrderWhenCanonicalOrderIsMissing**: Uses displayed order when a shuffled snapshot has no canonical item list.
 - **restoreRejectsCanonicalOrderWithDifferentSongs**: Ignores a canonical snapshot list containing different songs and retains the displayed queue.
 - **playNextKeepsCanonicalOrderWhenShuffleIsToggled**: Inserts a next song into canonical order without losing its position when shuffle is toggled.
 - **removingAnotherSongKeepsTheExactDuplicateOccurrenceCurrent**: Keeps the selected duplicate occurrence current after removing another song with the same queue context.
 - **removingDuplicateIdsWhileShuffledKeepsTheCurrentOccurrence**: Removes duplicate IDs while shuffled without losing the requested current occurrence.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/repository/LyricsRepositoryTest.kt`
 - **automaticSelectionPrefersSyncQualityOverProviderOrder**: Selects line-synced lyrics from a lower-priority provider over unsynced lyrics from the preferred provider.
 - **providerResultsPreserveOrderAndSkipFailures**: Returns successful provider results in requested order while skipping empty, duplicate, and failed providers.
 - **timingKindRanksWordLineAndUnsyncedLyrics**: Classifies lyrics as word-synced, line-synced, or unsynced from their timestamp structure.
 - **romanizeWordsPreservesWordTimestampsAndTiming**: Romanizes timed words without changing their timestamps, boundaries, or trailing-space metadata.
 - **mlxParserParsesRomanLyricsSection**: Parses original and romanized MLX sections with their line and word timing data.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/settings/BlockedContentTest.kt`
 - **snapshotKeepsBulkFilteringConsistent**: Applies one captured blocked-content configuration consistently even after live settings and the AI blocklist change.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/settings/HiddenLibraryItemsTest.kt`
 - **typedKeysPreventIdCollisions**: Distinguishes hidden albums and artists that share the same raw ID by including the item type in each key.
 - **legacyPlaylistJsonDecodesAndNormalizesId**: Reads legacy playlist JSON, normalizes its prefixed ID, and preserves its metadata.
 - **autoItemCanBeHidden**: Stores an automatic library item with its subtitle and reports it as hidden.
 - **restoreRemovesOnlyMatchingTypedItem**: Restores the requested typed item without removing another type that has the same raw ID.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/settings/LegacySettingsMigrationTest.kt`
 - **convertsEnumsAndLegacyNumericTypesBeforeDelegatesRead**: Converts legacy enum and numeric representations before settings delegates expose their typed values.
 - **migratesExactLegacyPreferenceKeyFamilies**: Migrates the tested legacy preference keys into their current settings, including player, lyrics, account, and integration values.
 - **preservesCurrentSensitivityAndDoesNotRetireFailedConversion**: Keeps an existing current sensitivity and leaves an unconvertible legacy value available for later migration.
 - **currentDestinationWinsAndMalformedValuesDoNotAbortMigration**: Prefers current destination values and continues migration with defaults when legacy values are malformed.
 - **combinesAndRetiresSimilarContentIdempotently**: Combines related legacy content settings, retires the obsolete key, and leaves a repeat migration harmless.
 - **portableLegacyConversionUsesCanonicalDestinationAndSkipsRemovedSettings**: Converts legacy portable settings to canonical keys while omitting removed settings and preserving provider choices.
 - **absentLegacyProviderFlagsRetainTheirEnabledDefaults**: Retains the enabled provider defaults when legacy provider flags are absent.
 - **explicitlyEmptyCurrentProviderListWinsOverLegacyFlags**: Preserves an explicitly empty current provider list and removes the superseded legacy flags.
 - **portableConversionPreservesExplicitlyEmptyProviderList**: Exports an explicitly empty current provider list instead of reconstructing it from legacy flags.
 - **retiredProxyValuesAreRemovedInsteadOfMigrated**: Removes retired proxy settings without copying their values into the current configuration.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/settings/LegacyV13AccountSettingsTest.kt`
 - **migratesLegacyLastFmAccountKeys**: Copies legacy Last.fm username and session keys into the current account settings.
 - **keepsExistingKmpAccountValues**: Leaves existing current Last.fm account values unchanged when legacy aliases are also present.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/settings/PortableSettingsTest.kt`
 - **hiddenLibraryItemsRemainPortableUnderLegacySettingKey**: Exports hidden library data under the legacy key without changing its stored JSON.
 - **exportIncludesCredentialsAndPrivateIntegrationData**: Includes configured credentials and private integration values in the portable export.
 - **importRestoresSensitiveEntries**: Restores imported country, cookie, and ListenBrainz token values into a new settings instance.
 - **stringBackedDesktopSettingsKeepDeclaredTypes**: Round-trips desktop settings stored as strings while restoring their declared boolean, integer, and float types.
 - **importPreservesDestinationOnlySettingsMissingFromBackup**: Imports backup entries without overwriting destination-only settings absent from the backup.
 - **desktopOnboardingCompletionIsInstallLocal**: Excludes desktop onboarding state from portable exports so completion remains installation-local.
 - **discordOAuthTokensAreNotPortable**: Omits Discord OAuth access and refresh tokens from portable exports.
 - **malformedPortableSettingsAreRejectedBeforeMutation**: Rejects malformed imported values before changing any existing settings.
 - **legacySettingsMapAliasesAndKeepSecrets**: Converts legacy setting aliases to current keys while retaining private cookie and username values.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/settings/SettingsCatalogTest.kt`
 - **buildersCreateTypedMetadataAndSearchRespectsVisibility**: Builds typed catalog metadata, searches searchable settings, and filters visibility from the supplied context.
 - **duplicateIdsAreRejectedWithinEachScope**: Rejects duplicate setting IDs declared within one catalog group.
 - **rangesAndEnabledConditionsAreUsable**: Retains slider range metadata and evaluates its enabled condition from catalog context.
 - **boundSettingWritesHolderAndNavigationCarriesRoute**: Writes a bound setting value, exposes a navigation route, invokes its action, and resolves display text.
 - **duplicateIdsAreRejectedAcrossCatalogScopes**: Rejects duplicate IDs shared by different catalog scopes.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/state/ContentRegionLocaleTest.kt`
 - **systemLanguageAndCountryResolvesToSystemLocale**: Resolves both language and country from the supplied system locale when both settings use SYSTEM.
 - **explicitLanguageOnlySetsLocaleNotRegion**: Applies an explicit language while retaining the system country.
 - **explicitLanguageAndCountryUsesBoth**: Applies explicit language and country values to the InnerTube locale.
 - **explicitLanguageDoesNotChangeSystemCountry**: Changes only the language when the country remains set to SYSTEM.
 - **explicitCountryOverridesSystemCountry**: Uses the explicit country while applying the selected language.
 - **systemSettingsClearVisitorDataOnRegionChange**: Clears stale visitor data when applying a region different from the persisted country.
 - **sameRegionDoesNotClearVisitorData**: Retains visitor data when the resolved country is unchanged.
 - **regionOverrideAlwaysActiveAfterApply**: Activates the region override after applying content-region settings.
 - **lastHomePageJsonClearedOnRegionApply**: Clears the cached home-page JSON whenever content-region settings are applied.
 - **lastResolvedContentCountryIsPersisted**: Persists the country resolved from the applied content-region settings.
 - **browseRequestCarriesHlAndGlInAcceptLanguageHeader**: Sends the configured language and country in the browse request's Accept-Language header.
 - **browseRequestCarriesHlAndGlInPrefCookie**: Sends the configured language and country in the browse request's PREF cookie.
 - **browseRequestCarriesHlAndGlInContextBody**: Sends the configured language and country in the browse request context body.
 - **browseRequestWithExistingCookieInjectsHlAndGl**: Injects the configured language and country into an existing cookie while preserving unrelated preferences.
 - **searchRequestCarriesCorrectLocale**: Sends the configured language and country in search headers and the request context.
 - **systemLocaleValuesAreAppliedIndependently**: Applies the system language and country independently to the InnerTube locale.
 - **sessionSnapshotReflectsAppliedLocale**: Includes the applied language and country in the InnerTube session snapshot.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/ui/TokenLoginParsingTest.kt`
 - **parsesCookieHeaderWithoutTreatingOtherHeadersAsCookieData**: Parses authentication cookies and the account index while ignoring unrelated token headers.
 - **parsesBrowserCookieJsonExport**: Extracts valid YouTube cookies from a browser JSON export and builds the authentication cookie header.
 - **parsesWrappedBrowserCookieExport**: Extracts valid YouTube cookies from a browser export wrapped in a cookies object.
 - **rejectsApiSidWithoutASapisidHashCookie**: Requires a valid SAPISID-family authentication cookie instead of accepting an API SID alone or a case-mismatched name.
 - **browserExportsKeepOnlyValidYouTubeCookies**: Excludes cookies from other domains and cookie names that could inject delimiters.
 - **netscapeExportsKeepOnlyYouTubeDomains**: Extracts cookies from YouTube Netscape-cookie rows while excluding unrelated domains.
 - **parsesHttpOnlyNetscapeYouTubeCookies**: Parses HttpOnly YouTube Netscape-cookie rows and recognizes the resulting authentication cookies.
 - **parsesMultipleSetCookieHeadersAndRejectsEmptyAuthCookie**: Combines multiple Set-Cookie headers and rejects an authentication cookie with an empty value.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/utils/ArtworkUrlTest.kt`
 - **rewritesGoogleArtworkSizeAndCapsLargeRequests**: Rewrites Google artwork dimensions to the requested capped size while preserving other transforms.
 - **addsDefaultSizeWhenArtworkSizeIsAbsent**: Adds the default artwork size before the existing query parameters when the URL has no size transform.
 - **replacesGoogleCropTransformInsteadOfAppendingAnotherSize**: Replaces an existing Google crop transform with the requested size instead of appending another transform.
 - **leavesLocalAndUnrelatedRemoteArtworkUntouched**: Leaves local file URLs and unrelated remote artwork URLs unchanged.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/utils/ScrobbleManagerTest.kt`
 - **pausedTimeIsNotCountedWhenSongStops**: Counts only active playback time when a paused song is stopped.
 - **repeatedPlaybackCreatesFreshInstance**: Resets the playback start and accumulated time when the same song starts a new playback instance.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/viewmodels/FriendsViewModelTest.kt`
- **toFriendEntry_mapsNowPlayingFriend**: Maps a friend with a now-playing track to an entry containing the account, real name, track, artist, and now-playing state without a played timestamp.
- **toFriendEntry_mapsRecentlyPlayedFriend**: Maps a previously played track to an entry with its artist and timestamp while leaving now-playing false.
- **toFriendEntry_keepsLargestAvatarAtOriginalResolution**: Selects the largest supplied avatar URL without rewriting its original resolution path.
- **toFriendEntry_leavesIdleFriendEmpty**: Leaves track and artist unset and now-playing false when a friend has no recent track.
- **toDisplayEntries_ordersNowPlayingFirstThenRecency**: Orders display entries with now-playing friends first and then sorts played friends by recency.
- **toDisplayEntries_dropsFriendsOutsideActivityWindow**: Removes friends whose played activity is outside the display window.
- **relativeTimeText_formatsElapsedDurations**: Formats elapsed seconds as now, minutes, hours, or days at the tested boundaries.
- **shouldRestartPolling_noActiveJobReturnsTrue**: Requests a polling restart when no polling job is active.
- **shouldRestartPolling_sameActiveIntervalReturnsFalse**: Keeps an active polling job when its interval matches the requested interval.
- **shouldRestartPolling_changedIntervalReturnsTrue**: Requests a polling restart when the requested interval differs from the active interval.
- **shouldRestartPolling_cancelledJobReturnsTrue**: Requests a polling restart when the existing polling job has been cancelled.
- **encodeFriendsCache_roundTripsAllFields**: Preserves account, identity, playback, now-playing, timestamp, and self-entry fields through friends-cache encoding and decoding.
- **decodeFriendsCache_returnsEmptyForMalformedInput**: Returns an empty friends list for invalid, empty, or non-array cache data.
- **decodeFriendsCache_ignoresMissingOptionalFields**: Decodes an entry with only a name and supplies empty or null values for omitted optional fields.
- **toDisplayEntries_deduplicatesFriendsByName**: Collapses duplicate friend names to one entry while retaining the more current now-playing data.
- **toDisplayEntries_capsAtMaxDisplayed**: Limits the displayed friend list to twenty entries.
- **toDisplayEntries_includesSelfEntryAtFirstPosition**: Places the self entry first while retaining other eligible friends.
- **toDisplayEntries_keepsNowPlayingEvenOutsideWindow**: Retains a now-playing friend even when its last-played timestamp is outside the activity window.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/viewmodels/HomeSectionCategorizationTest.kt`
- **mixedSpecializedSectionsKeepUnrepresentedItems**: Removes items represented by specialized home sections while retaining unrepresented items in their original sections.
- **fullyRepresentedSectionsAreNotRenderedTwice**: Omits sections whose items are fully represented by specialized sections so they are not rendered twice.
- **uncategorizedArtistAndLocalizedFavoritesRemainVisible**: Keeps artist, localized-favorites, and ordinary uncategorized sections visible while removing only represented items.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/viewmodels/SearchPresentationTest.kt`
- **historyRoundTripsDelimiterCharactersAsJson**: Preserves commas and vertical bars in search-history entries through JSON encoding and decoding.
- **historyMigratesCommaAndPipeFormats**: Decodes legacy comma-separated and pipe-separated search-history values into the same ordered entries.
- **presentationClearsSuggestionsBelowThresholdAndAfterSubmission**: Shows idle state for a one-character query, suggestions for a longer query, and results after submission.
- **requestKeyIncludesQueryFilterAndSubmission**: Matches a search request only when its query, filter, and submitted state all equal the current UI state.
- **queryChangeReturnsSearchingResultsToIdleOrSuggestions**: Clears submitted and searching state after a query change and selects idle or suggestions based on query length.
- **continuationPagesAppendWithoutDuplicates**: Appends new search results by ID without duplicating existing items and advances the continuation token.
- **repeatedContinuationTokenStopsPagination**: Clears the continuation when the next page repeats the requested token.
- **paginationRequiresIdleFilteredStateWithContinuation**: Allows loading more only for an idle filtered result with a continuation and no competing request.
- **routedYouTubeUrlsAreNotSearchHistoryEntries**: Excludes routed YouTube URLs and paused input from search history while retaining ordinary unpaused queries.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/youtube/extraction/AudioFormatSelectorTest.kt`
- **prefersStereoOverMono**: Selects stereo audio over mono audio even when the mono format has the higher bitrate.
- **prefersHigherSampleRateWithinSameCodec**: Selects the higher sample rate when audio formats use the same codec and bitrate.
- **lowQualityPrefersLowestBitrateMp4**: Selects the lowest-bitrate MP4 format for low quality when an MP4 format is available.
- **lowQualityFallsBackToLowestBitrateWhenNoMp4**: Selects the lowest-bitrate format for low quality when no MP4 format is available.
- **requireUrlFiltersMissingUrls**: Excludes formats without URLs when URL availability is required.
- **requireUrlFalseIncludesUrlLessFormats**: Allows a URL-less format to win when URL availability is not required.
- **returnsNullForEmptyList**: Returns no audio format when the candidate list is empty.
- **autoQualityMatchesHighPrefersOpus**: Gives automatic quality the same Opus preference as high quality for the tested AAC and Opus candidates.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/youtube/extraction/InnerTubeExtractorTest.kt`
- **concurrentExtractionsSharePlayerConfigFetch**: Shares one player-config fetch among concurrent extractions while returning a stream for each video.
- **authenticatedExtractionReusesAnonymousPlayerMetadataWithoutLeakingVisitorData**: Reuses anonymous player metadata for authenticated extraction while sending the authenticated visitor data and not the anonymous page visitor.
- **wantVideoHintsReturnVideoFieldsInExtractedStream**: Includes the selected video URL, dimensions, MIME type, codec, itag, and bitrate when video extraction is requested.
- **wantVideoFalseLeavesVideoFieldsNull**: Leaves video fields null while still returning audio when video extraction is disabled.
- **sabrPlayerResponseProducesSabrBootstrap**: Converts a SABR player response into a stream with bootstrap format, duration, content length, PO token, and server URL metadata.
- **manualEmbeddedPlaybackUsesPerVideoEmbeddedConfig**: Uses the per-video embedded configuration for a manual embedded override and sends its encrypted host flags.
- **ageRestrictedPlaybackDoesNotAutomaticallyUseEmbeddedProfile**: Uses the regular configuration for age-restricted playback unless the embedded profile is explicitly selected.
- **manualEmbeddedProfileUsesEmbeddedConfig**: Selects the embedded client and configuration for an explicit embedded playback override.
- **unknownContentGetsFinalWebKidsFallback**: Uses the Web Kids no-PO profile as the final fallback when content type is unknown and earlier playback is unplayable.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/youtube/extraction/PlayerClientDirectorTest.kt`
- **requiredPoTokenClientIsSkippedWhenProviderHasNoToken**: Skips a client requiring a PO token when its provider cannot supply one without issuing a player request.
- **webSabrDoesNotAcceptPlayableResponseWithoutRequiredGvsToken**: Rejects a playable Web SABR response when the required GVS token is unavailable.
- **unresolvedNUrlDoesNotStopClientFallback**: Continues to the next client when resolving an n-parameter fails and accepts both fallback responses.
- **sessionChangeCancelsTokenizedRequestBeforeItCanUseOldCredentials**: Cancels a tokenized request after the session changes before it can send stale credentials.
- **hlsOnlyResponseRemainsPlayableForLiveFallback**: Retains an HLS-only response as playable for live content fallback.
- **noCookieManifestMintsTokenWithoutCurrentLoginCookie**: Requests a token without passing the current login cookie when the selected manifest does not use cookies.
- **embeddedPlayerReceivesEncryptedHostFlags**: Sends the embedded client version and encrypted host flags in the player request body and headers.
- **coldTokenlessFastPathDoesNotFetchVisitorDataFirst**: Sends the cold tokenless player request without fetching visitor data first.
- **visitorDataFetchIsBoundedBeforeTokenFallback**: Stops waiting for visitor data at the configured timeout before attempting token fallback.
- **stalledClientIsBoundedAndFallsThroughToTheNextProfile**: Times out a stalled client profile and returns the next profile's playable response.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/youtube/extraction/VideoFormatSelectorTest.kt`
- **prefersHighestHeightWithinCap**: Selects the highest-height video format that does not exceed the configured cap.
- **aboveCapOnlyDegradesToLowestResolution**: Chooses the lowest available resolution when every candidate exceeds the configured height cap.
- **unavailableManualResolutionUsesLowestAvailableFormat**: Falls back to the lowest available format when the requested manual resolution is unavailable.
- **prefersWebmOverMp4AtSameHeight**: Prefers WebM over MP4 when video height is equal.
- **prefersHigherBitrateAtSameHeightAndCodec**: Prefers the higher bitrate when height and codec are equal.
- **requireUrlFiltersMissingUrls**: Excludes video formats without URLs when URL availability is required.
- **requireUrlFalseIncludesUrlLessFormats**: Allows a URL-less video format to be selected when URL availability is not required.
- **ignoresFormatsWithoutDimensions**: Excludes video formats lacking width or height from dimensional selection.
- **returnsNullForEmptyList**: Returns no video format when the candidate list is empty.
- **returnsNullWhenRequireUrlAndAllMissingUrls**: Returns no video format when URL availability is required and every candidate lacks a URL.
- **adaptiveVideoWinsOverLowerCombinedFormat**: Prefers a higher-quality adaptive video format over a lower-resolution combined audio-video format.
- **manual2160SelectionDoesNotOverflowScore**: Selects the 2160p candidate without integer score overflow.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/youtube/extraction/YtConfigParserTest.kt`
- **extractsEscapedPlayerUrl**: Decodes an escaped `PLAYER_JS_URL` into the absolute YouTube player script URL.
- **extractsPlayerIdFromIframeApi**: Extracts the player ID from an escaped iframe API script URL.
- **extractsEmbeddedPlayerContextFields**: Extracts the embedded client version and encrypted host flags from player context data.
- **extractsSignatureTimestampFromMinifiedPlayerJs**: Extracts the signature timestamp from minified player JavaScript.
- **fetchesPerVideoEmbeddedConfigWithThirdPartyReferer**: Fetches the per-video embed page with its required URL and third-party Referer and parses the returned player configuration fields.
- **iframePlayerUrlFallbackPreservesCancellation**: Propagates timeout cancellation while the iframe API fallback is waiting for a player URL.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/youtube/playback/DefaultStreamResolverTest.kt`
- **cacheSeparatesQualitySessionAndPlaybackFailures**: Separates cached streams by audio quality, refreshes them after session changes, and invalidates them after reported playback failure.
- **concurrentIdenticalRequestsShareOneExtraction**: Shares one in-flight extraction and URL among eight concurrent identical resolutions.
- **failedProfilesRemainExcludedForTheNextResolution**: Carries a reported failed profile into the next resolution and raises when no alternative stream remains.
- **resourceCacheIsBoundedAndRetainsRecentlyUsedEntries**: Bounds the resource cache at 64 entries while retaining a recently accessed entry.
- **visitorDataInitializationDoesNotDiscardResolvedResource**: Keeps a resolved resource cached when extraction initializes visitor data.
- **streamResolveFailuresKeepAttemptDiagnostics**: Preserves failed-attempt user-agent and authenticated-watch-page diagnostics on the thrown resolution error.
- **cancellingFirstCallerDoesNotCancelJoinedCallers**: Cancels the first waiter without cancelling a joined resolution or causing a second extraction.
- **closingResolverCancelsFlightsAndRejectsNewResolution**: Cancels in-flight resolutions on close and rejects subsequent resolution requests.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/youtube/playback/PlaybackReportingPolicyTest.kt`
- **expectedAvailabilityFailuresAreNotReported**: Suppresses reporting for unavailable and age-restricted stream failures, including when an unavailable failure is wrapped.
- **operationalAndCancellationFailuresAreClassified**: Reports no-playable-stream and decoder failures, reports network failures, and suppresses coroutine cancellation.
- **transientConnectivityFailuresAreNotReported**: Suppresses reporting for host lookup, socket timeout, and HTTP request timeout failures.
- **playabilityResponsesMapToExpectedAvailabilityReasons**: Maps age-login and unplayable responses to availability reasons while leaving unrelated login-required responses unclassified.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/youtube/playback/WebPageAttestationChallengeTest.kt`
- **extractsObjectCallAfterQuotedCall**: Extracts the attestation challenge object from a spaced object call after an earlier quoted call.
- **extractsChallengeAndEventIdFromTheSamePage**: Extracts the attestation program and matching event ID from one page's configuration and challenge calls.
- **rejectsUnpairedChallengeOrConfig**: Rejects pages missing a challenge, an event ID, or a usable event configuration pairing.
- **extractsLegacyAssignment**: Extracts the challenge JSON assigned through the legacy `ytAtR` page variable.

#### `shared/src/commonTest/kotlin/com/metrolist/shared/youtube/strategy/PlaybackClientStrategyTest.kt`
- **overrideCanProbeWithoutDeclaredTokenProvider**: Selects an overridden client for probing without a declared provider while recording the unavailable GVS PO-token reason.
- **excludedOverrideFallsBackToAutomaticCandidates**: Rejects an excluded playback override and selects automatic candidates instead.
- **legacyProfileExclusionFallsBackFromOverride**: Rejects an override when its legacy no-PO profile is excluded and selects another candidate.
- **repeatedMediaFailuresPutAClientOnCooldown**: Moves a client behind another candidate after repeated media failures and restores its score after the cooldown expires.
- **clientFailuresStayScopedToContentAndAuthenticationState**: Applies client failure penalties only to the matching content and authentication scope.

### Source Set: `desktopTest`

#### `shared/src/desktopTest/kotlin/com/metrolist/listentogether/codec/MessageCodecTest.kt`
 - **unknownMessageTypeFailsExplicitly**: Rejects envelopes and payloads whose wire type is not registered.
 - **rejectsPayloadWrappedUnderWrongMessageType**: Prevents a payload class from being encoded under an incompatible protocol type.
 - **allClientAndServerMessagesRoundTripSymmetrically**: Preserves every client and server payload through protobuf encode/decode.
 - **playbackDefaultsFollowProto3WireDefaults**: Keeps omitted playback fields distinct from explicit mute, seek, and empty-queue values.
 - **emptySyncStateHasNoCurrentTrackAndPreservesMute**: Decodes an empty sync state without inventing a track or losing zero volume.
 - **emptyJoinedRoomHasNoCurrentTrack**: Decodes a joined room with no current track as a null playback selection.
 - **compressedLargeQueueIsNotTruncated**: Retains all queue entries when a large playback payload is gzip-compressed.
 - **rejectsOversizedEnvelope**: Enforces the maximum encoded envelope size before protobuf decoding.
 - **rejectsOversizedOutgoingPayload**: Blocks outgoing message payloads that exceed the protocol size limit.
 - **rejectsOversizedDirectPayloadDecode**: Blocks oversized direct payload bytes before message deserialization.
 - **rejectsCompressedPayloadBomb**: Applies the decompressed-size limit to hostile compressed input.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/InnerTubeParsingRegressionTest.kt`
 - **musicYoutubePlaylistUrlsAreNotAlwaysAlbums**: Classifies ordinary Music playlist IDs as playlists rather than treating every `list` parameter as an album.
 - **musicYoutubeAlbumUrlsUseAlbumIds**: Extracts album identity from both Music album playlist IDs and album browse IDs.
 - **partialPlayerFormatsDoNotDropWholeResponse**: Keeps usable stream URLs when an adaptive format omits optional metadata.
 - **tokenParserKeepsBrowserAuthUserIndex**: Preserves the browser account index from both request headers and configuration JSON.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/LiveHttpArchiveTest.kt`
 - **sanitizerRemovesSignedUrlsSessionDataAndTitles**: Removes expiring signatures, session data, and identifying titles before an HTTP archive is retained.
 - **archiveUsesHarShapeAndDocumentsSanitization**: Writes sanitized InnerTube traffic in the expected HAR structure for reproducible diagnostics.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/LiveInnerTubeClientBenchmarkTest.kt`
 - **benchmarkEveryDeclaredYouTubeClientPlayerRequest**: Measures player-request latency and outcomes for every declared YouTube client when live benchmarking is enabled.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/LiveInnerTubeClientMatrixTest.kt`
 - **everyDeclaredDirectYouTubeClientIsProbedAcrossContentMatrix**: Probes each direct YouTube client against the normal, explicit, and kids content matrix under the live-test gate.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/LiveInnerTubePlaybackMatrixTest.kt`
 - **everyPlaybackClientPlaysThreeUrlsAndSeeksBothDirections**: Verifies live playback clients can resolve three representative URLs and seek forward and backward.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/LivePlaybackResolutionBenchmarkTest.kt`
 - **benchmarkFocusedPlaybackResolutionAndMediaFetch**: Records live timing for focused playback resolution and subsequent media fetching.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/LivePodcastParserTest.kt`
 - **parsesRSlashTwoColumnEpisodeShelf**: Parses the live two-column episode shelf shape returned by the referenced podcast browse page.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/LiveSabrAudioStreamTest.kt`
 - **selectedSabrClientsReceiveSubsequentMediaBytes**: Confirms selected live SABR clients deliver media beyond initialization rather than stalling after the first response.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/LiveSignedOutPlaybackMatrixTest.kt`
 - **probesEveryAuthNoneOrOptionalClientThroughRealMedia**: Exercises every signed-out or optionally authenticated client through real media resolution and reading.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/LiveYouTubeRepositorySmokeTest.kt`
 - **signedInReadOnlyRepositoryEndpointsParseResponses**: Checks that live signed-in read-only repository endpoints return responses the production parsers can consume.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/cipher/RemotePlayerConfigParserTest.kt`
 - **parsesZemerEntryAndAlias**: Builds one cipher configuration shared by its declared player hash and alias, including signature metadata.
 - **rejectsFutureSchema**: Rejects remote player configuration schemas newer than the parser understands.
 - **buildsFaradayCanonicalCipherPlayerUrl**: Normalizes a player script URL to the canonical Faraday cipher resource path.
 - **parsesLegacyNestedSignatureTimestamp**: Reads the legacy nested signature timestamp only when the player hash matches.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/cipher/ZemerCipherSolverTest.kt`
 - **evaluatesFaradayExpressionsInsidePlayerIife**: Evaluates the supported Faraday cipher expressions embedded in a player IIFE.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/api/lyrics/LiveLyricsProviderParserTest.kt`
 - **liveProviderLyricsCanBeParsed**: Confirms every concrete lyrics provider that returns live data yields ordered, visible, validly timed entries.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/auth/YouTubeSessionTest.kt`
 - **onlyUnauthorizedAccountResponseExpiresSession**: Expires the YouTube session only for an explicit unauthorized account response, not ordinary failures.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/db/JdbcSQLiteDriverTest.kt`
 - **supportsRoomStyleTransactionsAndBindings**: Executes Room-style transactions and typed integer, text, and blob bindings through the desktop SQLite driver.
 - **preservesMetadataWhenAStatementIsResetAndReused**: Retains result-column metadata when a JDBC statement is reset and executed again.
 - **opensRoomAndPersistsPlaylist**: Opens the Room database over native SQLite and applies playlist upsert conflict replacement.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/db/LyricsPersistenceTest.kt`
 - **offsetSurvivesLyricsProviderReplacement**: Retains the stored timing offset when lyrics are replaced by another provider or custom text.
 - **migrationCopiesLegacySongOffset**: Migrates the legacy song offset into lyrics rows and converts legacy podcast speed-dial typing.
 - **firstLyricsFetchPreservesLegacyOffsetWithoutCachedLyrics**: Carries a legacy song offset into the first newly fetched lyrics row.
 - **cachedUnsynchronizedLyricsReturnWithoutWaitingForProviders**: Serves cached plain lyrics immediately without invoking a provider.
 - **explicitCacheRefreshCanUpgradeUnsynchronizedLyrics**: Bypasses the lyrics cache to replace plain cached text with synchronized provider output.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/db/PlaylistMigrationTest.kt`
 - **migrationRemovesOnlyCorruptedLocalPlaylistPlaceholders**: Removes only empty, non-editable local playlist placeholders while preserving valid and populated rows.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/db/SpeedDialDaoTest.kt`
 - **mutationsKeepAContiguousDeterministicOrder**: Keeps pin, move, update, unpin, and clear operations in contiguous indexed order.
 - **flowEmitsAfterPin**: Emits the newly pinned item through the DAO flow after the database mutation commits.
 - **pinNormalizesDuplicateLegacyIndexesInDeterministicOrder**: Repairs duplicate legacy indexes using stable creation ordering when another item is pinned.
 - **pinRejectsItemsBeyondVisibleCapacity**: Enforces the visible speed-dial capacity instead of storing excess pinned items.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/listentogether/ListenTogetherManagerLifecycleTest.kt`
 - **`close leaves caller scope and injected client alive`**: Closes manager-owned work without cancelling the caller coroutine scope or injected HTTP client.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/listentogether/ListenTogetherPoliciesTest.kt`
 - **`revision filter accepts legacy and equal revisions but rejects stale revisions`**: Accepts legacy and current-or-newer room revisions while rejecting stale playback actions.
 - **`versioned queue action uses canonical server snapshot`**: Replaces the queue with the versioned server snapshot rather than applying its stale delta fields.
 - **`legacy queue action applies its delta`**: Applies an unversioned queue-add action using its insertion direction and track payload.
 - **`moderation is trimmed and case insensitive`**: Matches blocked users after trimming and case folding while preserving set identity for no-op updates.
 - **`canonical upcoming queue preserves server order and duplicate occurrences`**: Builds upcoming playback from the server queue without collapsing repeated track occurrences.
 - **`drift policy ignores jitter soft corrects bounded drift and seeks large drift`**: Chooses no correction for jitter, rate correction for bounded drift, and seeking for large or unavailable drift.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/playback/MusicPlayerRestoreTest.kt`
 - **failedPausedLoadRetainsCurrentSongForRetry**: Keeps the selected song after a failed paused load without exposing a spurious playback failure state.
 - **failedRecoveryKeepsPreparedPlaybackResource**: Retains the working prepared resource when recovery with a replacement resource fails.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/playback/ffmpeg/AudioPlayerTest.kt`
 - **pausedPreparationInitializesMediaWithoutStartingWorkers**: Prepares valid media and decoder state while paused without starting playback workers.
 - **failedPreparationLeavesNoPreparedPlayerOrWorkers**: Cleans up player and worker state when media preparation fails.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/playback/ffmpeg/LiveDesktopSabrPlaybackTest.kt`
 - **visionOsSabrDecodesAndSeeksThroughFfmpeg**: Verifies the gated live SABR stream can be decoded and seeked through FFmpeg on the target client.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/playback/ffmpeg/LiveHttpRangeInputStreamTest.kt`
 - **readsAndSeeksThroughBoundedHttpRanges**: Reads media through bounded HTTP range requests and repositions the stream through seek operations.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/playback/ffmpeg/SabrInputStreamTest.kt`
 - **readsAndSeeksThroughGrowingCache**: Reads sequential SABR chunks from the growing cache and maintains playback-time state across seeks.
 - **closeUnblocksPendingReadAndDeletesCache**: Unblocks a pending read and removes the temporary cache when the stream closes.
 - **streamFailureIsNotReportedAsEndOfFile**: Surfaces producer transport failure as an I/O error instead of silently reporting EOF.
 - **ffmpegDecodesSeekableSabrInput**: Supplies a seekable SABR cache to FFmpeg for decoding and post-seek frame reads.
 - **uncachedSeekRestartsProducerAtPlaybackTargetAndWritesAbsoluteRange**: Restarts production at an uncached playback target and writes chunks at their absolute byte range.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/playlistimport/PlaylistImportManagerTest.kt`
 - **parsesQuotedCsvAndYouTubeLinks**: Parses quoted CSV fields and extracts YouTube video IDs while retaining track metadata.
 - **parsesPlaylistUrlAndBrowseId**: Extracts the same playlist identity from a YouTube URL and a browse ID.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/spotifyimport/SpotifyImportTest.kt`
 - **`session cookie parser returns only sp dc`**: Extracts a non-empty `sp_dc` session cookie without accepting unrelated cookie values.
 - **`spotify tracks become metadata import tracks`**: Converts playable Spotify tracks to trimmed title-and-artist imports while excluding episodes, local, blank, and unplayable entries.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/utils/WebCookieUtilsTest.kt`
 - **deletesProfileInsideUserHome**: Deletes a WebView profile only when it is contained within the supplied user-home directory.
 - **rejectsProfilePathThroughSymlink**: Refuses a profile path that escapes the user home through a symlink, preserving the external sentinel.

#### `shared/src/desktopTest/kotlin/com/metrolist/shared/youtube/playback/DesktopTokenProviderTest.kt`
 - **defaultEndpointIsManagedLoopbackProvider**: Resolves the absent desktop token endpoint to the managed loopback service and its fixed port.
 - **configuredLoopbackProviderIsExternal**: Treats an explicitly configured loopback endpoint as external and exposes its requested web capabilities.
 - **managedProviderCannotClaimExternalAttestationCapabilities**: Limits the managed provider to native capabilities rather than allowing external attestation claims.
 - **externalProviderRejectsMissingOrNativeCapabilities**: Rejects external providers with no capability declaration or with desktop-incompatible native capabilities.
 - **rejectsNonLoopbackOrAmbiguousProviderUrls**: Rejects HTTPS, hostname, path-bearing, and non-loopback token service URLs.
 - **managedProviderAdvertisesPageAttestationOnlyWhileRuntimeIsReady**: Publishes page attestation capability only after the managed JavaScript runtime becomes available.
 - **attestationInvalidationResetsMountedRuntime**: Resets the mounted attestation runtime when its token state is invalidated.
 - **interpreterMustUseGoogleHttpsHost**: Allows interpreter scripts only from the trusted Google HTTPS host without alternate ports.
 - **managedPageBoundProviderMintsSeparateTokensAndRemintsAfterInvalidation**: Mints distinct player and streaming tokens per request context and remints both after invalidation.

#### `shared/src/desktopTest/kotlin/dev/nyx/spotlib/ExportFormatTest.kt`
 - **`csv escapes playlist and track metadata`**: Quotes CSV fields containing commas and doubles embedded quotes in playlist and track metadata.

#### `shared/src/desktopTest/kotlin/dev/nyx/spotlib/HarTest.kt`
 - **`credentials use exact hosts and newest API tokens`**: Extracts cookies only from the exact Spotify web host and selects the newest API bearer and client tokens.

#### `shared/src/desktopTest/kotlin/dev/nyx/spotlib/SpotifyIntegrationTest.kt`
 - **`current web session exports the complete library`**: Under the live gate, logs in with captured web credentials and verifies playlist, track, and liked-song totals are complete.

### Source Set: `jvmTest`

#### `desktopApp/src/jvmTest/kotlin/com/metrolist/desktop/auth/DesktopWebViewAbiTest.kt`
- **composeWebViewSwingPanelSymbolExistsOnRuntimeClasspath**: Verifies the resolved desktop runtime exposes the Compose WebView class and the SwingPanel ABI expected by the integration.

#### `desktopApp/src/jvmTest/kotlin/com/metrolist/desktop/backup/LegacyBackupSqlTest.kt`
- **speedDialIndexesPreserveLegacyOrdering**: Verifies legacy speed-dial rows receive deterministic indexes ordered by creation time and ID when timestamps tie.

#### `desktopApp/src/jvmTest/kotlin/com/metrolist/desktop/state/DesktopLocaleManagerTest.kt`
- **normalizesLegacyAndBcp47Values**: Verifies desktop locale settings map the system marker and underscore-separated language tags to their canonical forms.

#### `desktopApp/src/jvmTest/kotlin/com/metrolist/desktop/state/PersistedPlaybackStateTest.kt`
- **emptyQueueStateHasSafeDefaults**: Verifies partially serialized playback state decodes to an empty queue, no current item, and repeat mode off.
- **restoreWithoutRememberingShuffleReturnsCanonicalOrderAndOccurrence**: Verifies restoring a shuffled queue without shuffle memory uses canonical order while retaining the selected duplicate occurrence.
- **restoreRejectsMismatchedCanonicalItemsBeforeDisablingShuffle**: Verifies a mismatched canonical queue does not lose the displayed queue or current occurrence during shuffle normalization.

#### `desktopApp/src/jvmTest/kotlin/com/metrolist/desktop/state/PlaybackStatePersistenceTest.kt`
- **unchangedStateIsWrittenOnlyOnce**: Verifies persistence suppresses duplicate writes when queue position and repeat state have not changed.
- **disabledPersistenceClearsStoredState**: Verifies disabling queue persistence removes stored playback data and prevents restoration.
- **invalidAndEmptyStatesAreCleared**: Verifies malformed or empty persisted playback state is discarded from storage rather than returned.
- **restoreNormalizesQueueAndRememberedMetadata**: Verifies restoration honors disabled shuffle/repeat memory, canonicalizes queue order, and preserves position.

#### `desktopApp/src/jvmTest/kotlin/com/metrolist/desktop/update/DesktopUpdateManagerTest.kt`
- **parsesRequiredGitHubDigest**: Verifies update metadata accepts a SHA-256 digest with the required prefix and rejects missing or unsupported digests.

#### `desktopApp/src/jvmTest/kotlin/com/metrolist/desktop/utils/DesktopWebViewStorageTest.kt`
- **rejectsProfilePathThroughSymlinkWhenSupported**: Verifies desktop WebView storage refuses an app profile directory that escapes the data root through a symbolic link.

#### `desktopApp/src/jvmTest/kotlin/com/metrolist/desktop/utils/DownloadStorageTest.kt`
- **songIdsAllowOnlySafeFileNameCharacters**: Verifies download identifiers accept safe filename characters while rejecting traversal, separators, and blank values.
- **promotionReplacesDestinationAndRemovesTempFile**: Verifies a complete temporary download atomically replaces the destination and removes the temporary file.
- **promotionRejectsIncompleteTempFile**: Verifies promotion refuses a temporary file below the minimum size and leaves no destination behind.

#### `desktopApp/src/jvmTest/kotlin/com/metrolist/desktop/utils/LinuxWebKitSupportTest.kt`
- **nonLinuxIsAlwaysAvailable**: Verifies WebKit availability checks do not gate non-Linux desktop platforms.
- **linuxDetectsLibrariesOnSearchPath**: Verifies Linux WebKit support is detected when both required libraries exist on a configured search path.
- **linuxRequiresBothWebKitAndJavaScriptCore**: Verifies Linux support requires both WebKit and JavaScriptCore, whether discovered on disk or through `ldconfig`.
- **linuxAcceptsLibrariesFromDifferentSearchPaths**: Verifies Linux support can combine the required libraries from separate configured directories.

### Source Set: `androidTest`

#### `androidApp/src/androidTest/kotlin/com/metrolist/android/playback/LargeQueuePlaybackTest.kt`
- **unresolvedItemInLargeQueueStaysPendingWithoutSourceError**: Verifies a 3,710-item queue can advance to an unresolved item while remaining buffering without reporting a playback source error.

#### `androidApp/src/androidTest/kotlin/com/metrolist/android/ui/tv/TvFocusTest.kt`
- **dpadMovesBetweenFocusableControls**: Verifies a right D-pad event moves TV focus from the first button to the second button.
- **bigSeekBarRespondsToDpad**: Verifies the TV seek bar advances its progress when focused and given a right D-pad event.
- **tvMenuFocusesFirstAction**: Verifies opening a TV bottom-sheet menu focuses its first action.
- **artistTopBarFocusesBackOnEntry**: Verifies entering the TV artist screen initially focuses the top-bar back action.
- **miniPlayerElementsAreIndependentTvTargets**: Verifies the TV mini-player card, play control, and like control are independently focusable and activate separately.
- **downFromLibraryFocusesMiniPlayerAndEnterExpandsIt**: Verifies D-pad navigation down the TV rail reaches the mini-player and center expands it.
- **collapsedPlayerContentCannotReceiveFocus**: Verifies collapsed bottom-sheet content is excluded from focus until expansion and restored to exclusion after collapsing.

### Source Set: `test`

#### `androidApp/src/test/kotlin/com/metrolist/android/NetworkInspectorBypassTest.kt`
- **bypassesSignedMediaHosts**: Verifies the network inspector bypass applies to Google video playback hosts but not lookalike domains.

#### `androidApp/src/test/kotlin/com/metrolist/android/onboarding/LegacyInstallMigrationTest.kt`
- **recognizesEverySupportedKmpIdentity**: Verifies migration recognizes all shipped KMP installation identities and rejects an unrelated legacy identity.

#### `androidApp/src/test/kotlin/com/metrolist/android/playback/AutomotiveMediaIdsTest.kt`
- **encodedIdsRoundTripReservedCharacters**: Verifies every automotive media-ID type preserves reserved characters through encoding and decoding.
- **decoderRejectsWrongOrMalformedType**: Verifies automotive ID decoders return null for the wrong entity type and malformed encoded data.
- **pagingHandlesBoundsAndOverflow**: Verifies automotive paging returns bounded slices and safely rejects invalid or overflowing page calculations.

#### `androidApp/src/test/kotlin/com/metrolist/android/playback/PlaybackMediaUriTest.kt`
- **boundResourcesHaveDistinctMediaSourceIdentities**: Verifies distinct bound resource keys produce distinct media URIs and recover the exact resource key.
- **videoQualityChangeHasDistinctMediaSourceIdentity**: Verifies changing video quality changes the media source identity.
- **placeholdersAreNotResourceBindings**: Verifies placeholder, file, malformed, and external URIs do not parse as bound playback resources.
- **mediaItemRefreshUsesExactBoundResource**: Verifies a media item is refreshed when its URI is bound to a different resource key.
- **audioFallbackRequiresOneVideoAttempt**: Verifies video-required playback is unready before, and ready after, an accepted audio fallback attempt.

#### `androidApp/src/test/kotlin/com/metrolist/android/playback/PlaybackResourceTargetTest.kt`
- **exactQueueOccurrenceAndResourceCanCommit**: Verifies a playback commit is accepted only when queue index, resource key, and song ID all match.
- **replacedResourceRejectsStaleCommit**: Verifies a commit for a replaced resource is rejected even when queue index and song ID still match.
- **duplicateSongAtDifferentQueueIndexRejectsCommit**: Verifies duplicate song IDs at another queue occurrence cannot accept a stale commit.
- **removedOrChangedSongRejectsCommit**: Verifies a commit is rejected when the expected queue song has been removed or changed.

#### `androidApp/src/test/kotlin/com/metrolist/android/playback/PlaybackServiceStartPolicyTest.kt`
- **ignoresBlockedMediaButtonForegroundStart**: Verifies only blocked foreground-service starts caused by media-button handling are classified as ignorable.
- **doesNotHideUnrelatedSecurityFailures**: Verifies unrelated actions, messages, and exception types remain reported rather than being suppressed.

#### `androidApp/src/test/kotlin/com/metrolist/android/playback/QueuePlaybackPlanTest.kt`
- **resolvedSeedDoesNotRotateLargeSourceQueue**: Verifies resolving an item in a large source queue replaces its placeholder without rotating the source order.

#### `androidApp/src/test/kotlin/com/metrolist/android/playback/QueueSongSynchronizationTest.kt`
- **updatesExternalSongsWithoutChangingQueueOrder**: Verifies external timeline metadata updates matching songs without changing the existing queue order.
- **insertsSongsOwnedByMediaSessionInTimelineOrder**: Verifies songs known only through the media session are inserted according to timeline order.
- **waitsWhenTimelineContainsAnUnknownSong**: Verifies synchronization returns no result while the timeline contains an unresolved song.
- **preservesDuplicateSongOccurrences**: Verifies repeated timeline entries for one song ID preserve distinct queue occurrences and metadata.

#### `androidApp/src/test/kotlin/com/metrolist/android/playback/SleepTimerControllerTest.kt`
- **startTimerPublishesStateAndReplacesPreviousTimer**: Verifies starting a new sleep timer replaces the previous deadline and publishes the new fade-out state.
- **elapsedTimerPausesAndCompletesAtDeadline**: Verifies an elapsed timer pauses playback and clears its state when its deadline is reached.
- **stopAfterCurrentSongCancelsCrossfadeAndSetsPauseAtEnd**: Verifies stop-after-current cancels crossfade, enables pause-at-end, tracks remaining duration, and applies gain reduction.
- **endOfMediaFinishesStopAfterCurrentSongAndRestoresGain**: Verifies end of the current item completes stop-after-current, clears pause-at-end, and restores gain.
- **cancelClearsTimerAndRestoresPlayerPolicy**: Verifies cancellation clears timer state, restores playback policy, and resets gain.
- **destroyUsesSameCleanupAsCancellation**: Verifies controller destruction performs the same state and gain cleanup as cancellation.

#### `androidApp/src/test/kotlin/com/metrolist/android/playback/sabr/SabrDataSourceTest.kt`
- **finiteOpenSkipsPositionAndStopsAtRequestedLength**: Verifies finite reads seek into SABR chunks, return exactly the requested length, and then report end of input.
- **rejectsPositionBeyondKnownContentLength**: Verifies opening beyond known content length fails with an I/O error.
- **interruptedReadIsReportedAsDataSourceCancellation**: Verifies interrupting a blocked read produces Media3's cancellation-compatible interrupted I/O error.
- **protocolSeekUsesAbsoluteChunkRangesInsteadOfDiscardingFromZero**: Verifies protocol seeks request the absolute chunk range and return bytes from that range without replaying earlier data.
- **rejectsGapAfterFirstChunk**: Verifies a non-contiguous forward chunk range is rejected after the first chunk.
- **rejectsOverlapAfterFirstChunk**: Verifies an overlapping chunk range is rejected after the first chunk.

#### `androidApp/src/test/kotlin/com/metrolist/android/playback/sabr/SabrLoadErrorHandlingPolicyTest.kt`
- **terminalSabrFailureIsNotRetried**: Verifies terminal SABR protocol failures return no retry delay.
- **ordinaryIoFailureUsesDefaultRetryPolicy**: Verifies ordinary I/O failures continue to use Media3's retry policy.

#### `androidApp/src/test/kotlin/com/metrolist/android/playback/sabr/SabrPlaybackDiagnosticsTest.kt`
- **recoveryPreservesCountersAndRecordsTokenRefresh**: Verifies SABR recovery retains prior request, byte, and segment counters while recording token refresh and the new token source.
- **newCaseReplacesPriorTelemetryAndClearRemovesIt**: Verifies starting a new diagnostics case resets prior telemetry and clearing removes the snapshot.

#### `androidApp/src/test/kotlin/com/metrolist/android/playback/sabr/SabrSeekCoordinatorTest.kt`
- **seekToZeroDoesNotLeakIntoLaterDataSourceOpen**: Verifies a zero-position open consumes and clears a previously requested seek time.
- **knownByteRangeMapsToProtocolPreroll**: Verifies a recorded byte range maps a later byte position to the corresponding protocol preroll time.
- **clearRemovesAllProfileIndependentByteMappings**: Verifies clearing the seek coordinator removes byte mappings used by later opens.

#### `androidApp/src/test/kotlin/com/metrolist/android/ui/player/QueueDurationTest.kt`
- **durationUpdatesPreservePendingReorder**: Verifies duration updates refresh queue tracks without overriding a pending user reorder.

#### `androidApp/src/test/kotlin/com/metrolist/android/utils/CrashLogUploaderTest.kt`
- **uploadsCrashLogAndBuildsPasteLink**: Verifies crash upload posts the log content to the API, parses its ID into a paste URL, and formats the resulting crash message.

## Standalone Helper and Fixture Files

These current files contain no `@Test` methods and are not counted: `androidApp/src/test/java/android/net/TestUri.java`, `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/LiveHttpArchive.kt`, `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/LiveInnerTubeSuite.kt`, `shared/src/desktopTest/kotlin/com/metrolist/shared/api/innertube/SignedOutPlaybackProbePlan.kt`, and `shared/src/desktopTest/kotlin/com/metrolist/shared/playback/ffmpeg/LiveHttpRangeInputStream.kt`.

## Opt-In and Live Test Gating

Opt-in suites use these gates:

- InnerTube client tests: `runLiveInnerTubeClientTests` or `RUN_LIVE_INNERTUBE_CLIENT_TESTS`.
- InnerTube client benchmarks: `runLiveInnerTubeClientBenchmarks` or `RUN_LIVE_INNERTUBE_CLIENT_BENCHMARKS`.
- Signed-out playback matrix: `runLiveSignedOutPlaybackMatrix` or `RUN_LIVE_SIGNED_OUT_PLAYBACK_MATRIX`.
- Full playback matrix: `runLiveInnerTubePlaybackMatrix` or `RUN_LIVE_INNERTUBE_PLAYBACK_MATRIX`.
- Strict per-client failures: `failLiveInnerTubeClientFailures`.
- InnerTube credentials: `innerTubeTokenBase64`, `INNERTUBE_TOKEN_BASE64`, `METROLIST_INNERTUBE_TOKEN_BASE64`, or the local `innertube_cookie.txt` fallback file.
- Live lyrics parser: `runLiveLyricsTests` or `RUN_LIVE_LYRICS_TESTS`.
- Live podcast parser: `runLivePodcastParserTest`.
- Desktop SABR playback: `runLiveDesktopSabrPlaybackTest`.
- Spotify export: `runLiveSpotifyTests` or `RUN_LIVE_SPOTIFY_TESTS`, with the HAR path in `SPOTLIB_HAR`.

Disabled gates do not remove these retained inventory entries.

Total @Test methods: 579
