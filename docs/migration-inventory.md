# Euthopiar migration inventory

Baseline `TheARCreactorGUY/Euthopiar@93c6361cbebd1d2791b4d06746df1d336d02ff9b`. Counted 577 tracked files and 416 Kotlin/Java compilation units, including tests. No tracked AI_RULES.md, AGENTS.md, root licence, C/C++, Go, Rust or native build project. The baseline ignores docs/ and scripts/. No separate desktop or TV server module. Target mappings below describe work, not completion. See conversion-ledger.md for evidence.

Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user.

> Euthopiar does **not** host or store any media. Content is provided by third-party plugins/sources added by the user. Please respect copyright laws in your country.

## Build and boundaries

* `:app` is an Android application (1.9.2, code 23, SDK 26/35/36 minimum/target/compile). Keep the root Gradle 8.10.2 / AGP 8.7.3 / Kotlin 2.0.21 / Java 17 build. Desktop gets isolated Gradle settings and JVM 21 bytecode. Share Kotlin sources by explicit file selection. EuthopiarApp and MainActivity manually assemble managers and singletons. Use typed desktop dependencies.
* `:core` is an Android library. Keep BuildConfig and local.properties on Android. Move model, network, sync and addon logic to shared modules. Keep the official gift vault isolated. No secrets in desktop resources.
* AndroidManifest.xml declares singleTop, PiP, download job and foreground services, FileProvider, video player queries, Trakt, Simkl, localhost, TV and gift intents. Desktop needs a lock, mini-player window, persistent jobs, executable discovery, protocol handlers, ephemeral OAuth loopback and portal integration. Keep Android R8 rules including serializer companions, Room, Nuvio, QuickJS, credentials and official reflection targets. Desktop needs its own class/resource retention checks.
* app/schemas/com.euthopiar.data.local.AppDatabase exports v6, v7 (+ download_auth_context) and v8 (05d95d5ec411e58942b2891295424783). Preserve euthopiar_database, four entity keys, DAO Flow and suspend queries, markCleanExact and 7→8 dirty, deleted and client clock columns. Never apply the Android destructive fallback to desktop. Protect download headers as credentials.
* core/libs contains lib-nuvio-engine-android-0.1.6.aar with libnuvio_engine.so for four Android ABIs, quickjs-kt-android-1.0.5-nuvio.aar and quickjs-kt.jar. core/src/main/jniLibs provides libquickjs.so for Android only. Desktop needs auditable native builds. JsRuntime has ten plugin threads and a 25 s evaluation budget. Preserve JsBindings storage, timer, fetch, abort, encoding, URL, crypto, Cheerio, require, browser and extractor host contracts across IPC.
* SupabaseSyncManager and MediaSyncManager serialize through SyncCoordinator. Preserve is_deleted, client_updated_at_ms, max server updated_at per collection, pull_sync_bundle, exact dirty acknowledgement and TrackerReconciliationPolicy. SupabaseRestClient.upsertPlaylistsBatch posts user_playlists?on_conflict=user_id,profile_id,playlist_id with merge-duplicates. Only CHANGELOG mentions sync_user_playlists_v2. No RPC signature is supplied. Do not guess parameters or change the backend. TraktClient and SimklClient need browser, token and scrobble adapters.
* TvCompanionProtocol v2 uses _euthopiar._tcp., TCP 47831, UDP discovery 47832 and euthopiar-tv://pair. Preserve pairing, remote messages, headers and loopback suppression. CastController uses a separate SSDP/AVTransport path.
* AppCacheManager owns metadata/temp, video, P2P and image accounting. Preserve managed Coil/OkHttp journal ownership and isolate DownloadEngine storage. Desktop must keep cache roots distinct from the database, credentials and offline files.

## Source map

Paths below are relative to app/src/{main,test}/java/com/euthopiar or core/src/{main,test}/java/com/euthopiar/core. Each file ID refers to its original path before extraction.

| ID | Module / tree | File | Desktop owner |
|---|---|---|---|
| 1 | app/main | `EuthopiarApp.kt` | desktop |
| 2 | app/main | `MainActivity.kt` | desktop |
| 3 | app/main | `app/plugin/PluginRepositoryService.kt` | core-addons |
| 4 | app/main | `data/backup/ConfigurationBackupManager.kt` | core-backup |
| 5 | app/main | `data/cache/AppCacheManager.kt` | core-cache |
| 6 | app/main | `data/common/DonationConfig.kt` | core-common |
| 7 | app/main | `data/gifts/GiftManager.kt` | core-gifts |
| 8 | app/main | `data/gifts/OfficialVaultBootstrap.kt` | core-gifts |
| 9 | app/main | `data/gifts/PixelArtCatalog.kt` | core-gifts |
| 10 | app/main | `data/local/AppDatabase.kt` | core-storage |
| 11 | app/main | `data/local/AtomicJsonStore.kt` | core-storage |
| 12 | app/main | `data/local/DownloadAuthContextDao.kt` | core-storage |
| 13 | app/main | `data/local/DownloadAuthContextEntity.kt` | core-storage |
| 14 | app/main | `data/local/PlaybackHistoryDao.kt` | core-storage |
| 15 | app/main | `data/local/PlaybackHistoryEntity.kt` | core-storage |
| 16 | app/main | `data/local/TopTenDao.kt` | core-storage |
| 17 | app/main | `data/local/TopTenEntity.kt` | core-storage |
| 18 | app/main | `data/local/WatchlistDao.kt` | core-storage |
| 19 | app/main | `data/local/WatchlistEntity.kt` | core-storage |
| 20 | app/main | `data/preferences/AppLocaleManager.kt` | core-preferences |
| 21 | app/main | `data/preferences/PreferencesRepository.kt` | core-preferences |
| 22 | app/main | `data/profile/CustomAvatarRepository.kt` | core-profile |
| 23 | app/main | `data/profile/UserProfile.kt` | core-profile |
| 24 | app/main | `data/recommender/GeminiApiClient.kt` | core-recommender |
| 25 | app/main | `data/recommender/GeminiKeyVault.kt` | core-recommender |
| 26 | app/main | `data/recommender/GeminiModelCatalog.kt` | core-recommender |
| 27 | app/main | `data/recommender/GeminiModels.kt` | core-recommender |
| 28 | app/main | `data/recommender/RecommenderLaunchIntent.kt` | core-recommender |
| 29 | app/main | `data/recommender/RecommenderRepository.kt` | core-recommender |
| 30 | app/main | `data/repository/LibraryRepository.kt` | core-storage |
| 31 | app/main | `data/repository/PlaylistRepository.kt` | core-storage |
| 32 | app/main | `data/repository/TopTenRepository.kt` | core-storage |
| 33 | app/main | `data/sync/MediaSyncManager.kt` | core-sync |
| 34 | app/main | `data/sync/SyncCoordinator.kt` | core-sync |
| 35 | app/main | `data/sync/TrackerReconciliationPolicy.kt` | core-sync |
| 36 | app/main | `data/sync/supabase/PlaybackSyncCoordinator.kt` | core-sync |
| 37 | app/main | `data/sync/supabase/SupabaseSyncManager.kt` | core-sync |
| 38 | app/main | `data/tv/TvCompanionManager.kt` | core-tv |
| 39 | app/main | `data/tv/TvCompanionProtocol.kt` | core-tv |
| 40 | app/main | `data/update/AppUpdateManager.kt` | core-update |
| 41 | app/main | `download/DownloadEngine.kt` | feature-downloads |
| 42 | app/main | `download/DownloadItem.kt` | feature-downloads |
| 43 | app/main | `download/DownloadManagerHelper.kt` | feature-downloads |
| 44 | app/main | `download/DownloadRepository.kt` | feature-downloads |
| 45 | app/main | `download/EuthopiarDownloadJobService.kt` | feature-downloads |
| 46 | app/main | `download/EuthopiarDownloadService.kt` | feature-downloads |
| 47 | app/main | `ui/components/AppAsyncImage.kt` | core-designsystem |
| 48 | app/main | `ui/components/AppBottomSheet.kt` | core-designsystem |
| 49 | app/main | `ui/components/AppSnackbar.kt` | core-designsystem |
| 50 | app/main | `ui/components/AppTabRow.kt` | core-designsystem |
| 51 | app/main | `ui/components/CardScale.kt` | core-designsystem |
| 52 | app/main | `ui/components/ContentRow.kt` | core-designsystem |
| 53 | app/main | `ui/components/ContinueWatchingRow.kt` | core-designsystem |
| 54 | app/main | `ui/components/DonationReminderDialog.kt` | core-designsystem |
| 55 | app/main | `ui/components/EmptyState.kt` | core-designsystem |
| 56 | app/main | `ui/components/ErrorState.kt` | core-designsystem |
| 57 | app/main | `ui/components/EuthopiarGlassDialog.kt` | core-designsystem |
| 58 | app/main | `ui/components/GlassOverlayHost.kt` | core-designsystem |
| 59 | app/main | `ui/components/HeroCarousel.kt` | core-designsystem |
| 60 | app/main | `ui/components/HeroFrostedMetadataBar.kt` | core-designsystem |
| 61 | app/main | `ui/components/HeroStretchOverscroll.kt` | core-designsystem |
| 62 | app/main | `ui/components/HomeUpdateBanner.kt` | core-designsystem |
| 63 | app/main | `ui/components/MediaCard.kt` | core-designsystem |
| 64 | app/main | `ui/components/MetaLine.kt` | core-designsystem |
| 65 | app/main | `ui/components/MetadataBadges.kt` | core-designsystem |
| 66 | app/main | `ui/components/OfflineBanner.kt` | core-designsystem |
| 67 | app/main | `ui/components/PosterCard.kt` | core-designsystem |
| 68 | app/main | `ui/components/PrimaryButton.kt` | core-designsystem |
| 69 | app/main | `ui/components/ProgressBarThin.kt` | core-designsystem |
| 70 | app/main | `ui/components/SecondaryButton.kt` | core-designsystem |
| 71 | app/main | `ui/components/SectionHeader.kt` | core-designsystem |
| 72 | app/main | `ui/components/SnapWheelSelector.kt` | core-designsystem |
| 73 | app/main | `ui/components/TopHeaderBar.kt` | core-designsystem |
| 74 | app/main | `ui/components/TopTenRow.kt` | core-designsystem |
| 75 | app/main | `ui/components/TrailerPlayerSurface.kt` | core-designsystem |
| 76 | app/main | `ui/components/TvFocus.kt` | core-designsystem |
| 77 | app/main | `ui/components/UpdateInfoDialog.kt` | core-designsystem |
| 78 | app/main | `ui/components/VelvetAlertDialog.kt` | core-designsystem |
| 79 | app/main | `ui/details/AmbientBackdropPlayer.kt` | feature-details |
| 80 | app/main | `ui/details/DownloadQualitySheet.kt` | feature-details |
| 81 | app/main | `ui/details/LetterboxDetector.kt` | feature-details |
| 82 | app/main | `ui/details/LetterboxSampler.kt` | feature-details |
| 83 | app/main | `ui/details/MediaDetailsScreen.kt` | feature-details |
| 84 | app/main | `ui/details/MediaDetailsViewModel.kt` | feature-details |
| 85 | app/main | `ui/details/NoStreamingEngineDialog.kt` | feature-details |
| 86 | app/main | `ui/details/PlaybackTarget.kt` | feature-details |
| 87 | app/main | `ui/details/SeasonSheet.kt` | feature-details |
| 88 | app/main | `ui/details/YoutubeChunkedDataSourceFactory.kt` | feature-details |
| 89 | app/main | `ui/details/downloads/BatchDownloadCoordinator.kt` | feature-details |
| 90 | app/main | `ui/details/downloads/DownloadHeroCard.kt` | feature-details |
| 91 | app/main | `ui/details/downloads/DownloadSkeleton.kt` | feature-details |
| 92 | app/main | `ui/details/downloads/DownloadSourceRow.kt` | feature-details |
| 93 | app/main | `ui/details/downloads/DownloadSourcesSheet.kt` | feature-details |
| 94 | app/main | `ui/details/downloads/DownloadStreamResolver.kt` | feature-details |
| 95 | app/main | `ui/details/downloads/DownloadTabs.kt` | feature-details |
| 96 | app/main | `ui/details/downloads/DownloadTokens.kt` | feature-details |
| 97 | app/main | `ui/details/downloads/MultiEpisodeDownloadPlanner.kt` | feature-details |
| 98 | app/main | `ui/details/downloads/MultiEpisodeDownloadSheet.kt` | feature-details |
| 99 | app/main | `ui/details/sheets/MediaDetailsActionSheets.kt` | feature-details |
| 100 | app/main | `ui/gifts/CreatorGiftDialogs.kt` | feature-gifts |
| 101 | app/main | `ui/gifts/GiftBoxScreen.kt` | feature-gifts |
| 102 | app/main | `ui/gifts/HomeGiftBanner.kt` | feature-gifts |
| 103 | app/main | `ui/gifts/PixelArtBannerBackdrop.kt` | feature-gifts |
| 104 | app/main | `ui/gifts/SupportProviderChooserDialog.kt` | feature-gifts |
| 105 | app/main | `ui/gifts/SupporterPreviewTease.kt` | feature-gifts |
| 106 | app/main | `ui/gifts/SupportersWallScreen.kt` | feature-gifts |
| 107 | app/main | `ui/gifts/TierChoicePickerDialog.kt` | feature-gifts |
| 108 | app/main | `ui/home/HomeScreen.kt` | feature-home |
| 109 | app/main | `ui/home/HomeViewModel.kt` | feature-home |
| 110 | app/main | `ui/icons/EuthopiarIcons.kt` | core-designsystem |
| 111 | app/main | `ui/icons/LucideIcons.kt` | core-designsystem |
| 112 | app/main | `ui/library/LibraryScreen.kt` | feature-library |
| 113 | app/main | `ui/library/LibraryTokens.kt` | feature-library |
| 114 | app/main | `ui/library/LibraryViewModel.kt` | feature-library |
| 115 | app/main | `ui/library/components/AddToPlaylistSheet.kt` | feature-library |
| 116 | app/main | `ui/library/components/ContinueWatchingCard.kt` | feature-library |
| 117 | app/main | `ui/library/components/CreatePlaylistDialog.kt` | feature-library |
| 118 | app/main | `ui/library/components/LibrarySharedComponents.kt` | feature-library |
| 119 | app/main | `ui/library/components/OfflineBadge.kt` | feature-library |
| 120 | app/main | `ui/library/components/PlaylistMosaic.kt` | feature-library |
| 121 | app/main | `ui/library/components/SelectionIndicator.kt` | feature-library |
| 122 | app/main | `ui/library/tabs/DownloadsLedgerTab.kt` | feature-library |
| 123 | app/main | `ui/library/tabs/PlaylistDetailView.kt` | feature-library |
| 124 | app/main | `ui/library/tabs/PlaylistsTab.kt` | feature-library |
| 125 | app/main | `ui/library/tabs/SavedWallTab.kt` | feature-library |
| 126 | app/main | `ui/longpress/GlassMenuSheet.kt` | feature-longpress |
| 127 | app/main | `ui/longpress/LongPressHost.kt` | feature-longpress |
| 128 | app/main | `ui/longpress/LongPressStyle.kt` | feature-longpress |
| 129 | app/main | `ui/longpress/SharedParts.kt` | feature-longpress |
| 130 | app/main | `ui/longpress/SheetActions.kt` | feature-longpress |
| 131 | app/main | `ui/longpress/SheetItem.kt` | feature-longpress |
| 132 | app/main | `ui/longpress/TrailerCardSheet.kt` | feature-longpress |
| 133 | app/main | `ui/navigation/AppNavHost.kt` | feature-navigation |
| 134 | app/main | `ui/navigation/FloatingNavbar.kt` | feature-navigation |
| 135 | app/main | `ui/navigation/NavigationEvents.kt` | feature-navigation |
| 136 | app/main | `ui/onboarding/OnboardingAtmosphere.kt` | feature-onboarding |
| 137 | app/main | `ui/onboarding/OnboardingComponents.kt` | feature-onboarding |
| 138 | app/main | `ui/onboarding/OnboardingPosterMarquee.kt` | feature-onboarding |
| 139 | app/main | `ui/onboarding/OnboardingScreen.kt` | feature-onboarding |
| 140 | app/main | `ui/onboarding/OnboardingViewModel.kt` | feature-onboarding |
| 141 | app/main | `ui/player/AudioDspManager.kt` | feature-player |
| 142 | app/main | `ui/player/CastController.kt` | feature-player |
| 143 | app/main | `ui/player/CastPickerSheet.kt` | feature-player |
| 144 | app/main | `ui/player/DisguisedHlsDataSource.kt` | feature-player |
| 145 | app/main | `ui/player/EpisodeSelectorPanel.kt` | feature-player |
| 146 | app/main | `ui/player/ExternalPlaybackHelper.kt` | feature-player |
| 147 | app/main | `ui/player/ExternalSubtitleEngine.kt` | feature-player |
| 148 | app/main | `ui/player/FailoverPill.kt` | feature-player |
| 149 | app/main | `ui/player/PipController.kt` | feature-player |
| 150 | app/main | `ui/player/PlayerBrightnessHelper.kt` | feature-player |
| 151 | app/main | `ui/player/PlayerControls.kt` | feature-player |
| 152 | app/main | `ui/player/PlayerGestures.kt` | feature-player |
| 153 | app/main | `ui/player/PlayerMotionMath.kt` | feature-player |
| 154 | app/main | `ui/player/PlayerScreen.kt` | feature-player |
| 155 | app/main | `ui/player/PlayerSheets.kt` | feature-player |
| 156 | app/main | `ui/player/PlayerSidePanel.kt` | feature-player |
| 157 | app/main | `ui/player/PlayerTokens.kt` | feature-player |
| 158 | app/main | `ui/player/PlayerViewModel.kt` | feature-player |
| 159 | app/main | `ui/player/QualityPreference.kt` | feature-player |
| 160 | app/main | `ui/player/ResponseHeaderOverridingDataSource.kt` | feature-player |
| 161 | app/main | `ui/player/SanitizingDashManifestParser.kt` | feature-player |
| 162 | app/main | `ui/player/SeekableExtractorsFactory.kt` | feature-player |
| 163 | app/main | `ui/player/SkipIntroOverlay.kt` | feature-player |
| 164 | app/main | `ui/player/StreamingPlaybackCacheManager.kt` | feature-player |
| 165 | app/main | `ui/player/SubtitleParser.kt` | feature-player |
| 166 | app/main | `ui/player/VideoDecoderMode.kt` | feature-player |
| 167 | app/main | `ui/player/sequential/DynamicClusterSeekMap.kt` | feature-player |
| 168 | app/main | `ui/player/sequential/EbmlClusterStreamScanner.kt` | feature-player |
| 169 | app/main | `ui/player/sequential/LoopbackMatroskaExtractorsFactory.kt` | feature-player |
| 170 | app/main | `ui/player/sequential/MatroskaClusterIndex.kt` | feature-player |
| 171 | app/main | `ui/player/sequential/SequentialMatroskaExtractorsFactory.kt` | feature-player |
| 172 | app/main | `ui/player/sequential/SequentialStreamDataSource.kt` | feature-player |
| 173 | app/main | `ui/player/sequential/SequentialStreamManager.kt` | feature-player |
| 174 | app/main | `ui/player/sequential/SequentialStreamSession.kt` | feature-player |
| 175 | app/main | `ui/player/subtitles/AssSubtitleParser.kt` | feature-player |
| 176 | app/main | `ui/player/subtitles/StyledCaptionView.kt` | feature-player |
| 177 | app/main | `ui/player/subtitles/SubtitlePreset.kt` | feature-player |
| 178 | app/main | `ui/player/subtitles/SubtitleStyleModels.kt` | feature-player |
| 179 | app/main | `ui/profile/DetroitCircleCropDialog.kt` | feature-profile |
| 180 | app/main | `ui/profile/DetroitProfileUnlockDialog.kt` | feature-profile |
| 181 | app/main | `ui/profile/ImageCropUtils.kt` | feature-profile |
| 182 | app/main | `ui/profile/PinComponents.kt` | feature-profile |
| 183 | app/main | `ui/profile/ProfileAvatarImage.kt` | feature-profile |
| 184 | app/main | `ui/profile/ProfileGlassComponents.kt` | feature-profile |
| 185 | app/main | `ui/profile/ProfileManagementSheet.kt` | feature-profile |
| 186 | app/main | `ui/profile/ProfileScreen.kt` | feature-profile |
| 187 | app/main | `ui/profile/ProfileStudioSheet.kt` | feature-profile |
| 188 | app/main | `ui/profile/QuickProfileSwitcherDialog.kt` | feature-profile |
| 189 | app/main | `ui/recommender/GeminiKeySetupSheet.kt` | feature-recommender |
| 190 | app/main | `ui/recommender/OrganicMotionBackground.kt` | feature-recommender |
| 191 | app/main | `ui/recommender/OrganicNoise.kt` | feature-recommender |
| 192 | app/main | `ui/recommender/RecommenderGlassPrimitives.kt` | feature-recommender |
| 193 | app/main | `ui/recommender/RecommenderScreen.kt` | feature-recommender |
| 194 | app/main | `ui/recommender/RecommenderViewModel.kt` | feature-recommender |
| 195 | app/main | `ui/recommender/SeasonalBotanicalAtlas.kt` | feature-recommender |
| 196 | app/main | `ui/recommender/SeedPickerSheet.kt` | feature-recommender |
| 197 | app/main | `ui/search/SearchComponents.kt` | feature-search |
| 198 | app/main | `ui/search/SearchRanking.kt` | feature-search |
| 199 | app/main | `ui/search/SearchScreen.kt` | feature-search |
| 200 | app/main | `ui/search/SearchViewModel.kt` | feature-search |
| 201 | app/main | `ui/settings/PluginManagerViewModel.kt` | feature-settings |
| 202 | app/main | `ui/settings/SettingsRootScreen.kt` | feature-settings |
| 203 | app/main | `ui/settings/components/AppLanguagePickerDialog.kt` | feature-settings |
| 204 | app/main | `ui/settings/components/GoogleCloudAccountCard.kt` | feature-settings |
| 205 | app/main | `ui/settings/components/IntegrationConnectDialogs.kt` | feature-settings |
| 206 | app/main | `ui/settings/components/SettingsOverhaulComponents.kt` | feature-settings |
| 207 | app/main | `ui/settings/models/SettingsModels.kt` | feature-settings |
| 208 | app/main | `ui/settings/pages/AboutSettingsPage.kt` | feature-settings |
| 209 | app/main | `ui/settings/pages/AppearanceSettingsPage.kt` | feature-settings |
| 210 | app/main | `ui/settings/pages/AppearanceSettingsViewModel.kt` | feature-settings |
| 211 | app/main | `ui/settings/pages/CatalogRegionsSettingsPage.kt` | feature-settings |
| 212 | app/main | `ui/settings/pages/IntegrationsSettingsPage.kt` | feature-settings |
| 213 | app/main | `ui/settings/pages/IntegrationsSettingsViewModel.kt` | feature-settings |
| 214 | app/main | `ui/settings/pages/PlaybackSettingsPage.kt` | feature-settings |
| 215 | app/main | `ui/settings/pages/PlaybackSettingsViewModel.kt` | feature-settings |
| 216 | app/main | `ui/settings/pages/PluginsSettingsPage.kt` | feature-settings |
| 217 | app/main | `ui/settings/pages/RepoPluginsScreen.kt` | feature-settings |
| 218 | app/main | `ui/settings/pages/StorageSettingsPage.kt` | feature-settings |
| 219 | app/main | `ui/settings/pages/StorageSettingsViewModel.kt` | feature-settings |
| 220 | app/main | `ui/settings/pages/SupportEuthopiarSheet.kt` | feature-settings |
| 221 | app/main | `ui/settings/pages/TvCompanionSettingsPage.kt` | feature-settings |
| 222 | app/main | `ui/settings/pages/UpdateSettingsPage.kt` | feature-settings |
| 223 | app/main | `ui/settings/plugins/PluginsGlassComponents.kt` | feature-settings |
| 224 | app/main | `ui/settings/plugins/ProviderDetailSheet.kt` | feature-settings |
| 225 | app/main | `ui/settings/search/SettingsSearch.kt` | feature-settings |
| 226 | app/main | `ui/splash/AppIgnitionSequence.kt` | feature-splash |
| 227 | app/main | `ui/splash/AppLaunchCoordinator.kt` | feature-splash |
| 228 | app/main | `ui/theme/Adaptive.kt` | core-designsystem |
| 229 | app/main | `ui/theme/Color.kt` | core-designsystem |
| 230 | app/main | `ui/theme/Dimens.kt` | core-designsystem |
| 231 | app/main | `ui/theme/EuthopiarGlassTokens.kt` | core-designsystem |
| 232 | app/main | `ui/theme/EuthopiarHeaderTokens.kt` | core-designsystem |
| 233 | app/main | `ui/theme/GlassDefaults.kt` | core-designsystem |
| 234 | app/main | `ui/theme/ItemRemovalMotion.kt` | core-designsystem |
| 235 | app/main | `ui/theme/LiquidGlass.kt` | core-designsystem |
| 236 | app/main | `ui/theme/LiquidGlassEffects.kt` | core-designsystem |
| 237 | app/main | `ui/theme/LiquidGlassTokens.kt` | core-designsystem |
| 238 | app/main | `ui/theme/Motion.kt` | core-designsystem |
| 239 | app/main | `ui/theme/Scrims.kt` | core-designsystem |
| 240 | app/main | `ui/theme/Shape.kt` | core-designsystem |
| 241 | app/main | `ui/theme/SubtitleColors.kt` | core-designsystem |
| 242 | app/main | `ui/theme/Theme.kt` | core-designsystem |
| 243 | app/main | `ui/theme/Type.kt` | core-designsystem |
| 244 | app/main | `ui/tv/TvCompanionSheet.kt` | feature-tv |
| 245 | app/main | `ui/tv/TvRemotePadComponents.kt` | feature-tv |
| 246 | app/main | `ui/util/ActivityExtensions.kt` | feature-util |
| 247 | app/main | `ui/util/ConnectivityObserver.kt` | feature-util |
| 248 | app/main | `ui/util/TrimTransparentTransformation.kt` | feature-util |
| 249 | app/main | `ui/util/UserMessages.kt` | feature-util |
| 250 | app/main | `ui/walkthrough/SpotlightWalkthroughOverlay.kt` | feature-walkthrough |
| 251 | app/main | `ui/walkthrough/WalkthroughCoordinator.kt` | feature-walkthrough |
| 252 | app/test | `Android10CompatibilityTest.kt` | desktop |
| 253 | app/test | `data/cache/AppCacheManagerTest.kt` | core-cache |
| 254 | app/test | `data/gifts/GiftBoxAndFeatureGateTest.kt` | core-gifts |
| 255 | app/test | `data/gifts/GiftExclusivityAndPreferencesTest.kt` | core-gifts |
| 256 | app/test | `data/local/AtomicJsonStoreTest.kt` | core-storage |
| 257 | app/test | `data/local/ContinueWatchingDeduplicationTest.kt` | core-storage |
| 258 | app/test | `data/preferences/AppLocaleManagerTest.kt` | core-preferences |
| 259 | app/test | `data/preferences/LocalizationIntegrityTest.kt` | core-preferences |
| 260 | app/test | `data/preferences/PreferencesKeyMappingTest.kt` | core-preferences |
| 261 | app/test | `data/recommender/GeminiModelCatalogTest.kt` | core-recommender |
| 262 | app/test | `data/repository/PlaylistRepositoryIntegrityTest.kt` | core-storage |
| 263 | app/test | `data/repository/TopTenRepositoryTest.kt` | core-storage |
| 264 | app/test | `data/sync/SupabaseSyncOptimizationTest.kt` | core-sync |
| 265 | app/test | `data/sync/TrackerSyncOverlapTest.kt` | core-sync |
| 266 | app/test | `data/tv/TvCompanionPersistenceTest.kt` | core-tv |
| 267 | app/test | `data/tv/TvCompanionProtocolTest.kt` | core-tv |
| 268 | app/test | `download/BatchDownloadCoordinatorTest.kt` | feature-downloads |
| 269 | app/test | `download/DownloadBatch1IntegrityTest.kt` | feature-downloads |
| 270 | app/test | `download/DownloadRegressionV111Test.kt` | feature-downloads |
| 271 | app/test | `download/DownloadStoragePreflightAndOrphanCleanupTest.kt` | feature-downloads |
| 272 | app/test | `download/MultiEpisodeBatchDownloadTest.kt` | feature-downloads |
| 273 | app/test | `ui/components/ReleaseChangelogParserTest.kt` | core-designsystem |
| 274 | app/test | `ui/details/PlaybackTargetLiveTvTest.kt` | feature-details |
| 275 | app/test | `ui/details/TrailerLetterboxAndExtractorTest.kt` | feature-details |
| 276 | app/test | `ui/home/HomeAnimeTabTest.kt` | feature-home |
| 277 | app/test | `ui/library/LibraryUndoRestorationTest.kt` | feature-library |
| 278 | app/test | `ui/navigation/NavigationRoutingTest.kt` | feature-navigation |
| 279 | app/test | `ui/onboarding/OnboardingDefaultsTest.kt` | feature-onboarding |
| 280 | app/test | `ui/onboarding/OnboardingViewModelTest.kt` | feature-onboarding |
| 281 | app/test | `ui/player/AdaptiveStreamQualitySelectionTest.kt` | feature-player |
| 282 | app/test | `ui/player/AudioDspAndMotionTest.kt` | feature-player |
| 283 | app/test | `ui/player/DisguisedHlsDataSourceTest.kt` | feature-player |
| 284 | app/test | `ui/player/LocalSeekableExtractorsTest.kt` | feature-player |
| 285 | app/test | `ui/player/PlayerBrightnessHelperTest.kt` | feature-player |
| 286 | app/test | `ui/player/PlayerPlaybackSeekingTest.kt` | feature-player |
| 287 | app/test | `ui/player/PlayerResolutionAndHudTest.kt` | feature-player |
| 288 | app/test | `ui/player/PlayerSmartFailoverTest.kt` | feature-player |
| 289 | app/test | `ui/player/QualityPreferenceTest.kt` | feature-player |
| 290 | app/test | `ui/player/SanitizingDashManifestParserTest.kt` | feature-player |
| 291 | app/test | `ui/player/StreamingPlaybackRegressionTest.kt` | feature-player |
| 292 | app/test | `ui/player/SubtitleParserTest.kt` | feature-player |
| 293 | app/test | `ui/player/TieredStreamSelectionTest.kt` | feature-player |
| 294 | app/test | `ui/player/VideoDecoderSelectorPolicyTest.kt` | feature-player |
| 295 | app/test | `ui/player/sequential/EbmlClusterStreamScannerTest.kt` | feature-player |
| 296 | app/test | `ui/player/sequential/LoopbackMatroskaExtractorsFactoryTest.kt` | feature-player |
| 297 | app/test | `ui/player/sequential/SequentialMatroskaExtractorsFactoryTest.kt` | feature-player |
| 298 | app/test | `ui/player/sequential/SequentialStreamManagerTest.kt` | feature-player |
| 299 | app/test | `ui/player/subtitles/AssSubtitleParserTest.kt` | feature-player |
| 300 | app/test | `ui/player/subtitles/CaptionStyleConfigTest.kt` | feature-player |
| 301 | app/test | `ui/profile/ProfileLockSessionTest.kt` | feature-profile |
| 302 | app/test | `ui/recommender/OrganicCanopyOptimizationTest.kt` | feature-recommender |
| 303 | app/test | `ui/search/SearchViewModelTest.kt` | feature-search |
| 304 | app/test | `ui/settings/StorageSettingsCacheCalculationTest.kt` | feature-settings |
| 305 | app/test | `ui/theme/AdaptiveLayoutTest.kt` | core-designsystem |
| 306 | app/test | `ui/tv/TvRemotePadMathTest.kt` | feature-tv |
| 307 | app/test | `ui/walkthrough/WalkthroughCoordinatorTest.kt` | feature-walkthrough |
| 308 | core/main | `addons/AddonManifestParser.kt` | core-addons |
| 309 | core/main | `addons/AddonMetaParser.kt` | core-addons |
| 310 | core/main | `addons/AddonModels.kt` | core-addons |
| 311 | core/main | `addons/AddonRepository.kt` | core-addons |
| 312 | core/main | `addons/AddonTransportUrls.kt` | core-addons |
| 313 | core/main | `addons/CatalogMetadataMediator.kt` | core-addons |
| 314 | core/main | `addons/HomeCatalogDefinitions.kt` | core-addons |
| 315 | core/main | `addons/HomeCatalogParser.kt` | core-addons |
| 316 | core/main | `aniskip/AniSkipClient.kt` | core-aniskip |
| 317 | core/main | `browser/BrowserResolver.kt` | core-addons |
| 318 | core/main | `browser/HeadlessWebResolver.kt` | core-addons |
| 319 | core/main | `debrid/AllDebridAndTorBoxClients.kt` | core-addons |
| 320 | core/main | `debrid/DebridManager.kt` | core-addons |
| 321 | core/main | `debrid/DebridModels.kt` | core-addons |
| 322 | core/main | `debrid/RealDebridClient.kt` | core-addons |
| 323 | core/main | `gifts/CosmeticSanitizer.kt` | core-gifts |
| 324 | core/main | `gifts/Es256ReceiptVerifier.kt` | core-gifts |
| 325 | core/main | `gifts/GiftClockGuard.kt` | core-gifts |
| 326 | core/main | `gifts/GiftEntitlementResolver.kt` | core-gifts |
| 327 | core/main | `gifts/GiftModels.kt` | core-gifts |
| 328 | core/main | `gifts/SupabaseGiftClient.kt` | core-gifts |
| 329 | core/main | `gifts/SupporterVaultBridge.kt` | core-gifts |
| 330 | core/main | `js/JsBindings.kt` | core-addons |
| 331 | core/main | `js/JsPluginStorage.kt` | core-addons |
| 332 | core/main | `js/JsRuntime.kt` | core-addons |
| 333 | core/main | `js/JsUniversalPlugin.kt` | core-addons |
| 334 | core/main | `js/PluginModels.kt` | core-addons |
| 335 | core/main | `js/PluginRuntime.kt` | core-addons |
| 336 | core/main | `js/crypto/CryptoBridge.kt` | core-addons |
| 337 | core/main | `js/crypto/PluginCrypto.kt` | core-addons |
| 338 | core/main | `js/dom/DomBridge.kt` | core-addons |
| 339 | core/main | `js/host/HostFunctions.kt` | core-addons |
| 340 | core/main | `js/host/HostModule.kt` | core-addons |
| 341 | core/main | `js/network/FetchBridge.kt` | core-addons |
| 342 | core/main | `js/network/HttpRequestRaw.kt` | core-addons |
| 343 | core/main | `js/network/UrlBridge.kt` | core-addons |
| 344 | core/main | `js/wasm/WasmBridge.kt` | core-addons |
| 345 | core/main | `matcher/MatchScorer.kt` | core-matcher |
| 346 | core/main | `model/ContentRegionPreset.kt` | core-model |
| 347 | core/main | `model/HostApi.kt` | core-model |
| 348 | core/main | `model/MatchHints.kt` | core-model |
| 349 | core/main | `model/MediaModels.kt` | core-model |
| 350 | core/main | `model/PluginModels.kt` | core-model |
| 351 | core/main | `model/StreamEmission.kt` | core-model |
| 352 | core/main | `model/UniversalPlugin.kt` | core-model |
| 353 | core/main | `network/AppUserAgent.kt` | core-network |
| 354 | core/main | `network/BandwidthEstimator.kt` | core-network |
| 355 | core/main | `network/DohDns.kt` | core-network |
| 356 | core/main | `network/PlayerPlaybackNetworking.kt` | core-network |
| 357 | core/main | `network/WebViewCookieJar.kt` | core-network |
| 358 | core/main | `p2p/P2pModels.kt` | core-media |
| 359 | core/main | `p2p/P2pSettingsRepository.kt` | core-media |
| 360 | core/main | `p2p/P2pStreamingEngine.kt` | core-media |
| 361 | core/main | `registry/PluginRegistry.kt` | core-registry |
| 362 | core/main | `repository/ProviderRepository.kt` | core-repository |
| 363 | core/main | `streams/AudioLanguageDiscovery.kt` | core-addons |
| 364 | core/main | `streams/RefreshableSource.kt` | core-addons |
| 365 | core/main | `streams/StreamFetchSupport.kt` | core-addons |
| 366 | core/main | `streams/StreamModels.kt` | core-addons |
| 367 | core/main | `streams/StreamParser.kt` | core-addons |
| 368 | core/main | `streams/StreamsRepository.kt` | core-addons |
| 369 | core/main | `subtitle/external/SubDlClient.kt` | core-subtitle |
| 370 | core/main | `sync/simkl/SimklClient.kt` | core-sync |
| 371 | core/main | `sync/simkl/SimklModels.kt` | core-sync |
| 372 | core/main | `sync/supabase/SupabaseAuthClient.kt` | core-sync |
| 373 | core/main | `sync/supabase/SupabaseModels.kt` | core-sync |
| 374 | core/main | `sync/supabase/SupabaseRestClient.kt` | core-sync |
| 375 | core/main | `sync/supabase/SupabaseTokenAuthenticator.kt` | core-sync |
| 376 | core/main | `sync/trakt/TraktClient.kt` | core-sync |
| 377 | core/main | `sync/trakt/TraktModels.kt` | core-sync |
| 378 | core/main | `trailer/InAppYouTubeExtractor.kt` | core-media |
| 379 | core/main | `trailer/TrailerExtractionPlatform.kt` | core-media |
| 380 | core/main | `trailer/TrailerPlaybackResolver.kt` | core-media |
| 381 | core/main | `trailer/TrailerPlaybackSource.kt` | core-media |
| 382 | core/main | `util/AppSessionManager.kt` | core-util |
| 383 | core/main | `util/CharsetNormalizer.kt` | core-util |
| 384 | core/main | `util/TmdbBridge.kt` | core-util |
| 385 | core/test | `addons/AddonManifestParserTest.kt` | core-addons |
| 386 | core/test | `addons/AddonMetaParserTest.kt` | core-addons |
| 387 | core/test | `addons/AddonRepositoryUrlNormalizationTest.kt` | core-addons |
| 388 | core/test | `addons/CncVerseAddonRegressionTest.kt` | core-addons |
| 389 | core/test | `browser/BrowserResolverTest.kt` | core-addons |
| 390 | core/test | `gifts/GiftCoreEngineTest.kt` | core-gifts |
| 391 | core/test | `js/EmbedExtractorTest.kt` | core-addons |
| 392 | core/test | `js/FetchBridgeConsolidationTest.kt` | core-addons |
| 393 | core/test | `js/JsBindingsPolyfillTest.kt` | core-addons |
| 394 | core/test | `js/PluginRuntimeStructuredMetadataTest.kt` | core-addons |
| 395 | core/test | `js/crypto/PluginCryptoHexTest.kt` | core-addons |
| 396 | core/test | `matcher/MatchScorerTest.kt` | core-matcher |
| 397 | core/test | `model/MediaEnrichmentTest.kt` | core-model |
| 398 | core/test | `network/DohDnsTest.kt` | core-network |
| 399 | core/test | `network/PlayerPlaybackNetworkingTest.kt` | core-network |
| 400 | core/test | `p2p/P2pHardenedDownloaderTest.kt` | core-media |
| 401 | core/test | `p2p/P2pMagnetTest.kt` | core-media |
| 402 | core/test | `p2p/P2pMultiSeasonPackGuardTest.kt` | core-media |
| 403 | core/test | `p2p/P2pStreamPolicyTest.kt` | core-media |
| 404 | core/test | `registry/PluginRegistryTest.kt` | core-registry |
| 405 | core/test | `repository/CatalogMediatorAndQuotaTest.kt` | core-repository |
| 406 | core/test | `repository/GlobalSearchSpeedAndDedupTest.kt` | core-repository |
| 407 | core/test | `streams/StreamParserAndSortingTest.kt` | core-addons |
| 408 | core/test | `sync/SupabaseAddonModelAndSerializationTest.kt` | core-sync |
| 409 | core/test | `sync/TraktAndDebridTest.kt` | core-sync |
| 410 | core/test | `util/CharsetNormalizerTest.kt` | core-util |
| 411 | core/test | `util/ContentBridgeTest.kt` | core-util |
| 412 | core/test | `util/MultiRegionCatalogTest.kt` | core-util |
| 413 | core/test | `util/StreamEmissionFlowTest.kt` | core-util |
| 414 | core/test | `util/TmdbBridgeAnimeTest.kt` | core-util |
| 415 | core/test | `util/TmdbBridgeConsolidationTest.kt` | core-util |
| 416 | core/test | `util/TmdbQuotaOptimizationTest.kt` | core-util |

## Imports and inline Android references

The list includes portable AndroidX and Coil imports so each call site can be audited for platform-specific overloads. IDs include unit tests. Wildcards retain the original package scope.

| Dependency | Desktop destination | File IDs |
|---|---|---|
| `android.Manifest` | Desktop OS capabilities and runtime configuration | 2 |
| `android.annotation.SuppressLint` | Desktop OS capabilities and runtime configuration | 318 |
| `android.app.Activity` | Desktop app lifecycle, URI intents, tray and window service | 2, 37, 83, 139, 152, 154, 157, 204, 242, 246, 258 |
| `android.app.ActivityManager` | Desktop app lifecycle, URI intents, tray and window service | 21, 158, 190, 231 |
| `android.app.Application` | Desktop composition root and XDG / AppData storage | 1, 84, 109, 114, 140, 158, 194, 200, 201, 210, 213, 215, 219, 257, 277, 280, 281, 286, 288, 291, 293, 303 |
| `android.app.LocaleManager` | Desktop app lifecycle, URI intents, tray and window service | 20 |
| `android.app.Notification` | Durable download queue, notifications and process lifecycle | 46 |
| `android.app.NotificationChannel` | Durable download queue, notifications and process lifecycle | 46 |
| `android.app.NotificationManager` | Durable download queue, notifications and process lifecycle | 46 |
| `android.app.PendingIntent` | Desktop app lifecycle, URI intents, tray and window service | 2, 46 |
| `android.app.PictureInPictureParams` | Desktop app lifecycle, URI intents, tray and window service | 2 |
| `android.app.RemoteAction` | Desktop app lifecycle, URI intents, tray and window service | 2 |
| `android.app.Service` | Durable download queue, notifications and process lifecycle | 46 |
| `android.app.UiModeManager` | Desktop app lifecycle, URI intents, tray and window service | 228 |
| `android.app.job.JobInfo` | Durable download queue, notifications and process lifecycle | 45, 269 |
| `android.app.job.JobParameters` | Durable download queue, notifications and process lifecycle | 45 |
| `android.app.job.JobScheduler` | Durable download queue, notifications and process lifecycle | 45, 269 |
| `android.app.job.JobService` | Durable download queue, notifications and process lifecycle | 45 |
| `android.content.BroadcastReceiver` | Desktop app lifecycle, URI intents, tray and window service | 2 |
| `android.content.ClipData` | Desktop app lifecycle, URI intents, tray and window service | 104, 143, 220 |
| `android.content.ClipboardManager` | Desktop app lifecycle, URI intents, tray and window service | 104, 143, 220 |
| `android.content.ComponentCallbacks2` | Desktop app lifecycle, URI intents, tray and window service | 1 |
| `android.content.ComponentName` | Desktop app lifecycle, URI intents, tray and window service | 45 |
| `android.content.Context` | Desktop composition root and XDG / AppData storage | 1, 2, 3, 4, 5, 7, 8, 9, 10, 20, 21, 22, 23, 25, 29, 30, 31, 32, 33, 36, 37, 38, 40, 41, 43, 44, 45, 46, 75, 79, 83, 89, 104, 132, 138, 139, 141, 142, 143, 146, 150, 152, 157, 158, 162, 164, 173, 174, 181, 190, 205, 206, 212, 218, 220, 223, 228, 231, 236, 246, 247, 249, 251, 254, 255, 258, 260, 262, 268, 269, 270, 271, 298, 300, 301, 304, 311, 318, 331, 353, 354, 359, 360 |
| `android.content.ContextWrapper` | Desktop composition root and XDG / AppData storage | 20, 83, 157, 246 |
| `android.content.Intent` | Desktop app lifecycle, URI intents, tray and window service | 2, 37, 40, 46, 83, 104, 108, 146, 208, 216, 218, 222 |
| `android.content.IntentFilter` | Desktop app lifecycle, URI intents, tray and window service | 2 |
| `android.content.MutableContextWrapper` | Desktop app lifecycle, URI intents, tray and window service | 318 |
| `android.content.SharedPreferences` | JVM preferences and encrypted secrets | 22, 23, 359 |
| `android.content.pm.ActivityInfo` | Desktop app lifecycle, URI intents, tray and window service | 83, 154, 258 |
| `android.content.pm.PackageManager` | Desktop app lifecycle, URI intents, tray and window service | 2, 158 |
| `android.content.pm.ServiceInfo` | Desktop app lifecycle, URI intents, tray and window service | 46 |
| `android.content.res.Configuration` | Desktop app lifecycle, URI intents, tray and window service | 2, 20, 59, 83, 145, 228, 258 |
| `android.content.res.Resources` | Desktop app lifecycle, URI intents, tray and window service | 20, 150 |
| `android.graphics.Bitmap` | Compose Multiplatform / Skia, window, input and motion adapters | 1, 9, 22, 74, 82, 139, 179, 181, 187, 190, 195, 248, 252, 318 |
| `android.graphics.BitmapFactory` | Compose Multiplatform / Skia, window, input and motion adapters | 9, 181 |
| `android.graphics.BitmapRegionDecoder` | Compose Multiplatform / Skia, window, input and motion adapters | 9 |
| `android.graphics.BitmapShader` | Compose Multiplatform / Skia, window, input and motion adapters | 190, 195 |
| `android.graphics.BlurMaskFilter` | Compose Multiplatform / Skia, window, input and motion adapters | 68, 126, 134, 195, 235, 236 |
| `android.graphics.Canvas` | Compose Multiplatform / Skia, window, input and motion adapters | 9, 181, 190, 195 |
| `android.graphics.Color` | Compose Multiplatform / Skia, window, input and motion adapters | 100, 154, 190, 193, 195, 226 |
| `android.graphics.ColorMatrix` | Compose Multiplatform / Skia, window, input and motion adapters | 234, 235 |
| `android.graphics.ColorMatrixColorFilter` | Compose Multiplatform / Skia, window, input and motion adapters | 234, 235 |
| `android.graphics.LinearGradient` | Compose Multiplatform / Skia, window, input and motion adapters | 195, 226 |
| `android.graphics.Matrix` | Compose Multiplatform / Skia, window, input and motion adapters | 75, 79, 181, 190, 226 |
| `android.graphics.Paint` | Compose Multiplatform / Skia, window, input and motion adapters | 9, 68, 126, 134, 181, 190, 195, 226, 236 |
| `android.graphics.Path` | Compose Multiplatform / Skia, window, input and motion adapters | 190, 195, 226 |
| `android.graphics.PathMeasure` | Compose Multiplatform / Skia, window, input and motion adapters | 226 |
| `android.graphics.PorterDuff` | Compose Multiplatform / Skia, window, input and motion adapters | 181, 190 |
| `android.graphics.PorterDuffColorFilter` | Compose Multiplatform / Skia, window, input and motion adapters | 190 |
| `android.graphics.PorterDuffXfermode` | Compose Multiplatform / Skia, window, input and motion adapters | 181 |
| `android.graphics.RadialGradient` | Compose Multiplatform / Skia, window, input and motion adapters | 190, 195 |
| `android.graphics.Rect` | Compose Multiplatform / Skia, window, input and motion adapters | 9, 181 |
| `android.graphics.RectF` | Compose Multiplatform / Skia, window, input and motion adapters | 226 |
| `android.graphics.RenderEffect` | Compose Multiplatform / Skia, window, input and motion adapters | 234, 235 |
| `android.graphics.RuntimeShader` | Compose Multiplatform / Skia, window, input and motion adapters | 226, 235 |
| `android.graphics.Shader` | Compose Multiplatform / Skia, window, input and motion adapters | 190, 195, 226, 234, 235 |
| `android.graphics.Typeface` | Compose Multiplatform / Skia, window, input and motion adapters | 226 |
| `android.graphics.drawable.ColorDrawable` | Compose Multiplatform / Skia, window, input and motion adapters | 154 |
| `android.graphics.drawable.Icon` | Compose Multiplatform / Skia, window, input and motion adapters | 2 |
| `android.hardware.Sensor` | Compose Multiplatform / Skia, window, input and motion adapters | 236 |
| `android.hardware.SensorEvent` | Compose Multiplatform / Skia, window, input and motion adapters | 236 |
| `android.hardware.SensorEventListener` | Compose Multiplatform / Skia, window, input and motion adapters | 236 |
| `android.hardware.SensorManager` | Compose Multiplatform / Skia, window, input and motion adapters | 236 |
| `android.icu.text.CharsetDetector` | Desktop OS capabilities and runtime configuration | 383 |
| `android.media.AudioManager` | MediaEngine / libmpv, audio, display and download adapters | 152 |
| `android.media.ExifInterface` | MediaEngine / libmpv, audio, display and download adapters | 181 |
| `android.media.MediaMetadataRetriever` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `android.media.audiofx.DynamicsProcessing` | MediaEngine / libmpv, audio, display and download adapters | 141, 158 |
| `android.media.audiofx.Equalizer` | MediaEngine / libmpv, audio, display and download adapters | 141 |
| `android.media.audiofx.LoudnessEnhancer` | MediaEngine / libmpv, audio, display and download adapters | 141, 158 |
| `android.net.ConnectivityManager` | JVM network and reachability service | 38, 41, 44, 83, 132, 158, 247, 269, 270, 354, 360 |
| `android.net.LinkProperties` | JVM network and reachability service | 38 |
| `android.net.Network` | JVM network and reachability service | 38, 44, 158, 247 |
| `android.net.NetworkCapabilities` | JVM network and reachability service | 38, 41, 44, 158, 247, 270, 354, 360 |
| `android.net.NetworkRequest` | JVM network and reachability service | 38, 44, 158, 247 |
| `android.net.Uri` | java.net.URI / OkHttp HttpUrl | 3, 4, 40, 41, 83, 88, 104, 139, 144, 146, 147, 158, 160, 161, 162, 172, 173, 181, 187, 201, 208, 216, 219, 222, 283, 291, 360, 379 |
| `android.net.nsd.NsdManager` | JmDNS and per-interface multicast sockets | 38 |
| `android.net.nsd.NsdServiceInfo` | JmDNS and per-interface multicast sockets | 38 |
| `android.net.wifi.WifiManager` | JmDNS and per-interface multicast sockets | 38, 142 |
| `android.os.Build` | Desktop OS capabilities and runtime configuration | 1, 2, 4, 20, 38, 40, 45, 46, 57, 59, 62, 65, 66, 70, 72, 73, 83, 85, 87, 98, 102, 123, 129, 133, 134, 136, 138, 141, 145, 154, 157, 174, 192, 197, 206, 220, 223, 226, 231, 234, 235, 250, 252 |
| `android.os.Bundle` | Desktop OS capabilities and runtime configuration | 2 |
| `android.os.Environment` | Desktop OS capabilities and runtime configuration | 41, 44, 219 |
| `android.os.Handler` | Desktop OS capabilities and runtime configuration | 158, 318 |
| `android.os.IBinder` | Desktop OS capabilities and runtime configuration | 46 |
| `android.os.LocaleList` | Desktop OS capabilities and runtime configuration | 20 |
| `android.os.Looper` | Desktop OS capabilities and runtime configuration | 44, 158, 318 |
| `android.os.Message` | Desktop OS capabilities and runtime configuration | 318 |
| `android.os.PersistableBundle` | Desktop OS capabilities and runtime configuration | 45 |
| `android.os.PowerManager` | Portal Inhibit / SetThreadExecutionState | 83, 132, 138 |
| `android.os.Process` | Desktop OS capabilities and runtime configuration | 332 |
| `android.os.StatFs` | NIO FileStore, app directories and portal file access | 41, 44 |
| `android.os.SystemClock` | Monotonic TimeSource | 7, 37, 68, 83, 133, 157, 236, 238, 360 |
| `android.os.storage.StorageManager` | NIO FileStore, app directories and portal file access | 174 |
| `android.provider.DocumentsContract` | Desktop app lifecycle, URI intents, tray and window service | 41 |
| `android.provider.Settings` | Desktop app lifecycle, URI intents, tray and window service | 40, 96, 150, 152, 242 |
| `android.security.keystore.KeyGenParameterSpec` | System browser OAuth and Secret Service / DPAPI | 25 |
| `android.security.keystore.KeyProperties` | System browser OAuth and Secret Service / DPAPI | 25 |
| `android.text.TextUtils` | Compose Multiplatform / Skia, window, input and motion adapters | 20 |
| `android.util.Base64` | kotlin.io.encoding.Base64 | 25, 337, 341 |
| `android.util.Log` | Redacting desktop logger | 1, 2, 3, 4, 11, 33, 37, 41, 44, 46, 84, 88, 109, 141, 146, 147, 158, 165, 173, 174, 175, 181, 200, 201, 218, 309, 331, 333, 335, 339, 341, 360, 364, 374, 378, 384 |
| `android.util.Rational` | Desktop OS capabilities and runtime configuration | 2 |
| `android.view.HapticFeedbackConstants` | Compose Multiplatform / Skia, window, input and motion adapters | 72, 139, 226, 234 |
| `android.view.KeyEvent` | Compose Multiplatform / Skia, window, input and motion adapters | 76, 154 |
| `android.view.LayoutInflater` | Compose Multiplatform / Skia, window, input and motion adapters | 154 |
| `android.view.TextureView` | MediaEngine / libmpv, audio, display and download adapters | 75, 79, 82 |
| `android.view.View` | Compose Multiplatform / Skia, window, input and motion adapters | 20, 154, 157, 226, 231, 234 |
| `android.view.ViewGroup` | Compose Multiplatform / Skia, window, input and motion adapters | 75, 79 |
| `android.view.ViewGroup.LayoutParams.MATCH_PARENT` | Compose Multiplatform / Skia, window, input and motion adapters | 75, 79 |
| `android.view.Window` | Compose Multiplatform / Skia, window, input and motion adapters | 231 |
| `android.view.WindowManager` | Compose Multiplatform / Skia, window, input and motion adapters | 154, 192, 231 |
| `android.webkit.CookieManager` | Isolated browser resolver and HTTP cookie bridge | 318, 357 |
| `android.webkit.JavascriptInterface` | Isolated browser resolver and HTTP cookie bridge | 318 |
| `android.webkit.WebChromeClient` | Isolated browser resolver and HTTP cookie bridge | 318 |
| `android.webkit.WebResourceRequest` | Isolated browser resolver and HTTP cookie bridge | 318 |
| `android.webkit.WebResourceResponse` | Isolated browser resolver and HTTP cookie bridge | 318 |
| `android.webkit.WebSettings` | Isolated browser resolver and HTTP cookie bridge | 318, 353 |
| `android.webkit.WebView` | Isolated browser resolver and HTTP cookie bridge | 318 |
| `android.webkit.WebViewClient` | Isolated browser resolver and HTTP cookie bridge | 318 |
| `android.widget.FrameLayout` | Compose Multiplatform / Skia, window, input and motion adapters | 75, 79, 154 |
| `android.widget.Toast` | Compose Multiplatform / Skia, window, input and motion adapters | 93, 104, 217 |
| `androidx.activity.ComponentActivity` | Desktop app lifecycle, URI intents, tray and window service | 2, 37 |
| `androidx.activity.compose.BackHandler` | Desktop app lifecycle, URI intents, tray and window service | 48, 54, 57, 58, 77, 83, 85, 87, 98, 99, 100, 107, 112, 117, 123, 126, 132, 139, 145, 154, 156, 180, 185, 187, 188, 192, 193, 199, 206, 220, 250 |
| `androidx.activity.compose.rememberLauncherForActivityResult` | Desktop app lifecycle, URI intents, tray and window service | 139, 187, 218 |
| `androidx.activity.compose.setContent` | Desktop app lifecycle, URI intents, tray and window service | 2 |
| `androidx.activity.enableEdgeToEdge` | Desktop app lifecycle, URI intents, tray and window service | 2 |
| `androidx.activity.result.ActivityResultLauncher` | Desktop app lifecycle, URI intents, tray and window service | 37 |
| `androidx.activity.result.contract.ActivityResultContracts` | Desktop app lifecycle, URI intents, tray and window service | 2, 37, 139, 187, 218 |
| `androidx.annotation.OptIn` | KMP annotations | 75, 79, 132, 144, 160, 161, 162, 164, 166 |
| `androidx.annotation.RequiresApi` | KMP annotations | 38, 45, 226, 235 |
| `androidx.annotation.StringRes` | KMP annotations | 134, 207, 249 |
| `androidx.compose.animation.*` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 62, 66, 133, 216, 217 |
| `androidx.compose.animation.AnimatedContent` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 68, 83, 90, 93, 99, 100, 112, 129, 139, 145, 151, 176, 182, 185, 193, 197, 199, 209, 244, 250 |
| `androidx.compose.animation.AnimatedVisibility` | Compose Multiplatform / Skia, window, input and motion adapters | 75, 83, 98, 101, 102, 108, 112, 118, 122, 123, 125, 139, 145, 148, 151, 152, 154, 155, 156, 163, 184, 187, 189, 197, 199, 203, 204, 205, 211, 212, 214, 223, 225, 244 |
| `androidx.compose.animation.Crossfade` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 105, 108, 112, 139, 187, 224 |
| `androidx.compose.animation.EnterTransition` | Compose Multiplatform / Skia, window, input and motion adapters | 112, 182, 185, 238, 244 |
| `androidx.compose.animation.ExitTransition` | Compose Multiplatform / Skia, window, input and motion adapters | 112, 182, 185, 238, 244 |
| `androidx.compose.animation.SizeTransform` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 68, 176, 193 |
| `androidx.compose.animation.animateColorAsState` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 59, 74, 83, 95, 96, 98, 100, 106, 118, 121, 126, 132, 134, 137, 139, 184, 193, 203, 205, 206, 211, 223, 245 |
| `androidx.compose.animation.animateContentSize` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 139, 151, 211, 224 |
| `androidx.compose.animation.core.*` | Compose Multiplatform / Skia, window, input and motion adapters | 216 |
| `androidx.compose.animation.core.Animatable` | Compose Multiplatform / Skia, window, input and motion adapters | 54, 57, 59, 61, 73, 77, 83, 85, 87, 90, 92, 93, 96, 98, 99, 100, 107, 117, 118, 122, 126, 132, 133, 134, 138, 139, 145, 151, 152, 154, 163, 176, 179, 180, 182, 184, 187, 188, 192, 193, 197, 199, 204, 205, 218, 220, 223, 226, 234, 236, 238, 250 |
| `androidx.compose.animation.core.AnimationSpec` | Compose Multiplatform / Skia, window, input and motion adapters | 197 |
| `androidx.compose.animation.core.CubicBezierEasing` | Compose Multiplatform / Skia, window, input and motion adapters | 73, 151, 152, 218, 226, 234, 238 |
| `androidx.compose.animation.core.EaseInOutCubic` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.animation.core.EaseOutCubic` | Compose Multiplatform / Skia, window, input and motion adapters | 90 |
| `androidx.compose.animation.core.Easing` | Compose Multiplatform / Skia, window, input and motion adapters | 157 |
| `androidx.compose.animation.core.FastOutSlowInEasing` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 87, 92, 96, 133, 134, 145, 151, 197, 218, 234, 238, 250 |
| `androidx.compose.animation.core.LinearEasing` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 91, 136, 138, 151, 152, 155, 163, 187, 193, 197, 204, 223, 226, 234, 238 |
| `androidx.compose.animation.core.LinearOutSlowInEasing` | Compose Multiplatform / Skia, window, input and motion adapters | 53, 59, 87, 205, 220, 234 |
| `androidx.compose.animation.core.RepeatMode` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 91, 136, 138, 145, 151, 152, 155, 193, 197, 204, 223, 244, 250 |
| `androidx.compose.animation.core.Spring` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 61, 83, 87, 96, 98, 99, 117, 126, 132, 151, 152, 154, 187, 220, 238 |
| `androidx.compose.animation.core.SpringSpec` | Compose Multiplatform / Skia, window, input and motion adapters | 61, 232, 234 |
| `androidx.compose.animation.core.TweenSpec` | Compose Multiplatform / Skia, window, input and motion adapters | 234 |
| `androidx.compose.animation.core.animateDpAsState` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 151, 193, 209 |
| `androidx.compose.animation.core.animateFloat` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 91, 136, 145, 151, 152, 155, 193, 197, 204, 223, 244, 250 |
| `androidx.compose.animation.core.animateFloatAsState` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 53, 59, 68, 72, 74, 75, 76, 79, 83, 87, 95, 96, 98, 99, 108, 116, 118, 119, 121, 122, 123, 126, 129, 133, 134, 137, 138, 139, 145, 148, 151, 152, 154, 155, 157, 182, 185, 187, 192, 193, 197, 199, 202, 205, 206, 208, 212, 214, 218, 223, 232, 236, 238, 245, 250 |
| `androidx.compose.animation.core.infiniteRepeatable` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 91, 136, 138, 145, 151, 152, 155, 193, 197, 204, 223, 244, 250 |
| `androidx.compose.animation.core.keyframes` | Compose Multiplatform / Skia, window, input and motion adapters | 117, 182 |
| `androidx.compose.animation.core.rememberInfiniteTransition` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 91, 136, 145, 151, 152, 155, 193, 197, 204, 223, 244, 250 |
| `androidx.compose.animation.core.snap` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 50, 57, 59, 62, 66, 68, 74, 75, 76, 79, 83, 87, 90, 93, 95, 96, 98, 99, 100, 102, 105, 106, 108, 112, 116, 118, 119, 121, 122, 123, 125, 126, 129, 132, 133, 134, 137, 138, 139, 145, 148, 151, 152, 154, 155, 157, 176, 182, 184, 185, 187, 189, 192, 193, 199, 202, 203, 204, 205, 206, 208, 209, 211, 212, 214, 223, 224, 232, 236, 238, 244, 245, 250 |
| `androidx.compose.animation.core.spring` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 61, 83, 85, 87, 90, 93, 96, 98, 99, 108, 117, 126, 132, 134, 139, 151, 152, 154, 187, 193, 197, 204, 205, 209, 212, 214, 220, 223, 224, 234, 238, 250 |
| `androidx.compose.animation.core.tween` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 50, 53, 54, 57, 59, 62, 66, 68, 73, 74, 75, 77, 79, 83, 85, 87, 90, 91, 92, 93, 95, 96, 98, 99, 100, 102, 105, 106, 107, 108, 112, 116, 117, 118, 119, 121, 122, 123, 125, 126, 129, 132, 133, 134, 136, 137, 138, 139, 145, 148, 151, 152, 154, 155, 156, 157, 163, 176, 179, 180, 182, 184, 185, 187, 188, 189, 192, 193, 197, 199, 202, 203, 204, 205, 206, 208, 209, 211, 212, 214, 217, 218, 220, 223, 224, 226, 234, 238, 244, 245, 250 |
| `androidx.compose.animation.expandHorizontally` | Compose Multiplatform / Skia, window, input and motion adapters | 151 |
| `androidx.compose.animation.expandVertically` | Compose Multiplatform / Skia, window, input and motion adapters | 102, 108, 139, 189, 199, 204, 205, 212, 214, 244 |
| `androidx.compose.animation.fadeIn` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 68, 75, 83, 90, 93, 99, 100, 102, 108, 112, 122, 123, 125, 129, 139, 145, 148, 151, 152, 154, 155, 156, 163, 176, 182, 184, 185, 187, 189, 193, 197, 199, 203, 204, 205, 209, 211, 212, 214, 223, 238, 244, 250 |
| `androidx.compose.animation.fadeOut` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 68, 75, 83, 90, 93, 99, 100, 102, 108, 112, 122, 123, 125, 129, 139, 145, 148, 151, 152, 154, 155, 156, 163, 176, 182, 184, 185, 187, 189, 193, 197, 199, 203, 204, 205, 209, 211, 212, 214, 223, 238, 244, 250 |
| `androidx.compose.animation.scaleIn` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 83, 93, 112, 125, 129, 139, 145, 151, 152, 176, 184, 185, 193, 199, 203, 238 |
| `androidx.compose.animation.scaleOut` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 83, 93, 112, 125, 129, 139, 145, 151, 152, 184, 193, 199, 203, 238 |
| `androidx.compose.animation.shrinkHorizontally` | Compose Multiplatform / Skia, window, input and motion adapters | 151 |
| `androidx.compose.animation.shrinkVertically` | Compose Multiplatform / Skia, window, input and motion adapters | 102, 108, 139, 155, 189, 199, 204, 205, 212, 214, 244 |
| `androidx.compose.animation.slideInHorizontally` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 99, 112, 139, 145, 152, 154, 156, 163, 193, 238 |
| `androidx.compose.animation.slideInVertically` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 90, 112, 123, 148, 151, 152, 154, 176, 197, 199, 223, 238, 250 |
| `androidx.compose.animation.slideOutHorizontally` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 99, 112, 139, 145, 152, 154, 156, 163, 193, 238 |
| `androidx.compose.animation.slideOutVertically` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 90, 112, 123, 148, 151, 152, 154, 197, 199, 223, 238, 250 |
| `androidx.compose.animation.togetherWith` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 68, 83, 90, 93, 99, 100, 112, 129, 139, 145, 151, 176, 182, 185, 193, 197, 199, 209, 244, 250 |
| `androidx.compose.foundation.BorderStroke` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.foundation.Canvas` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 59, 77, 96, 103, 151, 152, 179, 183, 190, 193, 205, 218, 245 |
| `androidx.compose.foundation.ExperimentalFoundationApi` | Compose Multiplatform / Skia, window, input and motion adapters | 96, 236, 238 |
| `androidx.compose.foundation.Image` | Compose Multiplatform / Skia, window, input and motion adapters | 54, 60, 63, 103, 139, 183, 204, 205, 220 |
| `androidx.compose.foundation.background` | Compose Multiplatform / Skia, window, input and motion adapters | 2, 47, 48, 49, 50, 53, 54, 56, 57, 59, 62, 63, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74, 75, 77, 83, 85, 87, 90, 91, 93, 95, 96, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 112, 116, 117, 118, 119, 120, 121, 122, 123, 124, 125, 126, 129, 132, 133, 134, 136, 137, 138, 139, 143, 145, 148, 151, 152, 154, 155, 156, 157, 163, 176, 179, 180, 182, 183, 184, 185, 187, 188, 189, 192, 193, 196, 197, 202, 203, 204, 205, 206, 208, 209, 211, 212, 214, 216, 217, 218, 220, 223, 224, 225, 226, 231, 235, 244, 245, 250 |
| `androidx.compose.foundation.border` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 53, 54, 56, 57, 59, 62, 63, 65, 66, 67, 68, 70, 74, 75, 76, 77, 83, 85, 87, 90, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 116, 117, 118, 119, 121, 122, 123, 124, 125, 126, 129, 132, 133, 134, 136, 138, 139, 143, 145, 151, 152, 154, 155, 156, 157, 176, 179, 182, 183, 184, 185, 187, 188, 189, 192, 193, 196, 197, 202, 203, 204, 205, 206, 208, 209, 211, 212, 214, 216, 217, 218, 220, 223, 224, 225, 231, 244, 245, 250 |
| `androidx.compose.foundation.clickable` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 54, 57, 58, 68, 72, 75, 77, 83, 85, 87, 93, 95, 96, 98, 99, 100, 101, 104, 107, 117, 118, 125, 126, 129, 137, 139, 145, 157, 179, 180, 182, 184, 185, 187, 188, 192, 193, 197, 199, 205, 206, 208, 212, 214, 216, 217, 218, 220, 223, 225, 236, 238, 244, 245, 250 |
| `androidx.compose.foundation.combinedClickable` | Compose Multiplatform / Skia, window, input and motion adapters | 96, 157, 236, 238 |
| `androidx.compose.foundation.focusable` | Compose Multiplatform / Skia, window, input and motion adapters | 76, 154 |
| `androidx.compose.foundation.gestures.Orientation` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 87, 98, 99, 117, 126, 132, 220 |
| `androidx.compose.foundation.gestures.animateScrollBy` | Compose Multiplatform / Skia, window, input and motion adapters | 72 |
| `androidx.compose.foundation.gestures.awaitEachGesture` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 68, 151, 152, 193, 226, 236, 238, 245, 250 |
| `androidx.compose.foundation.gestures.awaitFirstDown` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 68, 151, 152, 193, 236, 238, 245, 250 |
| `androidx.compose.foundation.gestures.detectDragGestures` | Compose Multiplatform / Skia, window, input and motion adapters | 179, 193 |
| `androidx.compose.foundation.gestures.detectHorizontalDragGestures` | Compose Multiplatform / Skia, window, input and motion adapters | 133, 134, 193 |
| `androidx.compose.foundation.gestures.detectTapGestures` | Compose Multiplatform / Skia, window, input and motion adapters | 129, 145, 156, 193 |
| `androidx.compose.foundation.gestures.detectVerticalDragGestures` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 145, 187 |
| `androidx.compose.foundation.gestures.draggable` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 87, 98, 99, 117, 126, 132, 220 |
| `androidx.compose.foundation.gestures.rememberDraggableState` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 87, 98, 99, 117, 126, 132, 220 |
| `androidx.compose.foundation.gestures.scrollBy` | Compose Multiplatform / Skia, window, input and motion adapters | 72 |
| `androidx.compose.foundation.gestures.snapping.SnapPosition` | Compose Multiplatform / Skia, window, input and motion adapters | 72 |
| `androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior` | Compose Multiplatform / Skia, window, input and motion adapters | 72 |
| `androidx.compose.foundation.gestures.waitForUpOrCancellation` | Compose Multiplatform / Skia, window, input and motion adapters | 238 |
| `androidx.compose.foundation.horizontalScroll` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 125, 139, 151, 156, 185, 196, 211, 214, 217 |
| `androidx.compose.foundation.interaction.MutableInteractionSource` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 54, 57, 58, 68, 72, 74, 75, 77, 83, 85, 87, 93, 95, 96, 98, 99, 100, 101, 104, 107, 117, 118, 125, 126, 129, 134, 137, 139, 145, 157, 179, 180, 182, 184, 185, 187, 188, 192, 193, 197, 199, 205, 206, 208, 212, 214, 220, 223, 225, 236, 238, 244, 245, 250 |
| `androidx.compose.foundation.interaction.collectIsPressedAsState` | Compose Multiplatform / Skia, window, input and motion adapters | 72, 74, 83, 87, 96, 98, 99, 126, 134, 137, 139, 145, 157, 182, 184, 187, 238 |
| `androidx.compose.foundation.layout.*` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 50, 62, 65, 66, 77, 85, 87, 133, 154, 199, 204, 206, 208, 209, 212, 214, 216, 217, 218, 222, 223, 224, 225 |
| `androidx.compose.foundation.layout.Arrangement` | Compose Multiplatform / Skia, window, input and motion adapters | 52, 53, 54, 55, 56, 57, 59, 60, 64, 68, 70, 71, 72, 73, 74, 75, 83, 90, 91, 92, 93, 95, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 112, 116, 117, 118, 122, 123, 124, 125, 126, 129, 132, 134, 137, 138, 139, 143, 145, 148, 151, 152, 155, 156, 163, 179, 180, 182, 184, 185, 187, 188, 189, 193, 196, 197, 202, 203, 205, 211, 220, 244, 245, 250 |
| `androidx.compose.foundation.layout.Box` | Compose Multiplatform / Skia, window, input and motion adapters | 2, 47, 48, 53, 54, 56, 57, 58, 59, 63, 67, 69, 71, 72, 73, 74, 75, 79, 83, 90, 91, 93, 95, 96, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 112, 116, 117, 118, 119, 120, 121, 122, 123, 124, 125, 126, 129, 132, 134, 137, 138, 139, 143, 145, 148, 151, 152, 155, 156, 163, 176, 179, 180, 182, 183, 184, 185, 187, 188, 189, 192, 193, 196, 197, 202, 203, 205, 211, 220, 226, 235, 244, 245, 250 |
| `androidx.compose.foundation.layout.BoxScope` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 73, 134, 192 |
| `androidx.compose.foundation.layout.BoxWithConstraints` | Compose Multiplatform / Skia, window, input and motion adapters | 58, 72, 83, 187, 192, 226, 245, 250 |
| `androidx.compose.foundation.layout.Column` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 52, 53, 54, 55, 56, 57, 59, 63, 67, 71, 72, 73, 74, 83, 90, 91, 92, 93, 95, 98, 99, 100, 101, 104, 105, 106, 107, 108, 112, 116, 117, 118, 120, 122, 123, 124, 125, 126, 129, 132, 134, 138, 139, 143, 145, 151, 152, 155, 156, 179, 180, 182, 184, 185, 187, 188, 189, 192, 193, 196, 197, 202, 203, 205, 211, 220, 244, 250 |
| `androidx.compose.foundation.layout.ColumnScope` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 192 |
| `androidx.compose.foundation.layout.ExperimentalLayoutApi` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 60, 64, 83, 90, 92, 101, 107, 216, 218, 222 |
| `androidx.compose.foundation.layout.FlowRow` | Compose Multiplatform / Skia, window, input and motion adapters | 60, 64, 83, 90, 92, 101, 107, 155, 216, 218, 222 |
| `androidx.compose.foundation.layout.IntrinsicSize` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.foundation.layout.PaddingValues` | Compose Multiplatform / Skia, window, input and motion adapters | 52, 53, 72, 74, 83, 98, 100, 108, 123, 145, 156, 184, 189, 192, 193, 196, 202, 244 |
| `androidx.compose.foundation.layout.Row` | Compose Multiplatform / Skia, window, input and motion adapters | 53, 54, 56, 57, 59, 60, 63, 64, 68, 70, 71, 73, 75, 83, 90, 91, 92, 93, 95, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 110, 112, 116, 117, 118, 120, 122, 123, 125, 126, 129, 132, 134, 137, 138, 139, 143, 145, 148, 151, 152, 155, 156, 163, 179, 180, 182, 184, 185, 187, 188, 189, 192, 193, 196, 197, 202, 203, 205, 211, 220, 244, 245, 250 |
| `androidx.compose.foundation.layout.Spacer` | Compose Multiplatform / Skia, window, input and motion adapters | 53, 54, 55, 56, 57, 59, 63, 67, 71, 72, 83, 90, 91, 92, 93, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 112, 116, 117, 118, 122, 123, 124, 125, 126, 129, 132, 134, 137, 139, 143, 145, 148, 151, 152, 155, 156, 163, 179, 180, 182, 184, 185, 187, 188, 189, 193, 196, 197, 202, 203, 205, 211, 220, 221, 244, 245, 250 |
| `androidx.compose.foundation.layout.WindowInsets` | Compose Multiplatform / Skia, window, input and motion adapters | 73, 83, 93, 108, 134, 145, 148, 151, 152, 156, 192, 193, 202, 228, 250 |
| `androidx.compose.foundation.layout.WindowInsetsSides` | Compose Multiplatform / Skia, window, input and motion adapters | 73, 145, 148, 151, 152, 156 |
| `androidx.compose.foundation.layout.asPaddingValues` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 108, 134, 202, 228, 250 |
| `androidx.compose.foundation.layout.aspectRatio` | Compose Multiplatform / Skia, window, input and motion adapters | 53, 60, 63, 67, 73, 74, 83, 105, 116, 124, 125, 132, 179, 183, 184, 187, 188, 205 |
| `androidx.compose.foundation.layout.defaultMinSize` | Compose Multiplatform / Skia, window, input and motion adapters | 68, 70, 83, 92, 93, 100, 101, 102, 104, 105, 106, 107, 112, 118, 125, 137, 139, 143, 151, 155, 184, 187, 197, 203, 205, 211, 244, 245, 250 |
| `androidx.compose.foundation.layout.displayCutout` | Compose Multiplatform / Skia, window, input and motion adapters | 73, 134, 145, 148, 151, 152, 156, 228 |
| `androidx.compose.foundation.layout.fillMaxHeight` | Compose Multiplatform / Skia, window, input and motion adapters | 53, 59, 69, 72, 74, 83, 116, 120, 122, 134, 137, 139, 145, 151, 152, 156, 187, 192, 193, 197, 245 |
| `androidx.compose.foundation.layout.fillMaxSize` | Compose Multiplatform / Skia, window, input and motion adapters | 2, 47, 53, 54, 57, 58, 59, 63, 67, 74, 75, 79, 83, 98, 99, 100, 101, 103, 104, 105, 106, 107, 108, 112, 116, 117, 118, 120, 122, 123, 124, 125, 126, 129, 132, 137, 138, 139, 145, 152, 156, 179, 180, 182, 183, 184, 185, 187, 188, 192, 193, 197, 202, 205, 220, 226, 245, 250 |
| `androidx.compose.foundation.layout.fillMaxWidth` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 52, 53, 54, 55, 56, 57, 59, 63, 67, 69, 71, 72, 73, 74, 75, 83, 90, 91, 92, 93, 95, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 112, 116, 117, 118, 120, 122, 123, 124, 125, 126, 129, 132, 134, 137, 138, 139, 143, 145, 151, 152, 155, 156, 179, 180, 182, 184, 185, 187, 188, 189, 192, 193, 196, 197, 202, 203, 205, 211, 220, 226, 244, 245, 250 |
| `androidx.compose.foundation.layout.height` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 53, 54, 55, 56, 57, 59, 60, 63, 67, 68, 69, 70, 71, 72, 73, 74, 75, 83, 90, 91, 92, 93, 95, 98, 99, 100, 101, 103, 104, 105, 106, 107, 108, 112, 116, 117, 118, 122, 123, 124, 125, 126, 129, 132, 134, 137, 138, 139, 143, 145, 148, 151, 152, 155, 156, 163, 179, 180, 182, 184, 185, 187, 188, 189, 192, 193, 196, 197, 202, 203, 205, 211, 220, 221, 226, 244, 245, 250 |
| `androidx.compose.foundation.layout.heightIn` | Compose Multiplatform / Skia, window, input and motion adapters | 53, 54, 57, 59, 83, 93, 95, 98, 99, 100, 101, 104, 107, 117, 132, 139, 145, 148, 151, 155, 156, 163, 179, 180, 182, 187, 188, 196, 197, 203, 220, 250 |
| `androidx.compose.foundation.layout.imePadding` | Compose Multiplatform / Skia, window, input and motion adapters | 99, 117, 139, 187, 197, 205, 244 |
| `androidx.compose.foundation.layout.isImeVisible` | Compose Multiplatform / Skia, window, input and motion adapters | 134 |
| `androidx.compose.foundation.layout.navigationBars` | Compose Multiplatform / Skia, window, input and motion adapters | 93, 134, 202, 228, 250 |
| `androidx.compose.foundation.layout.navigationBarsPadding` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 98, 99, 112, 117, 126, 132, 134, 137, 139, 145, 151, 156, 185, 187, 220 |
| `androidx.compose.foundation.layout.offset` | Compose Multiplatform / Skia, window, input and motion adapters | 58, 74, 83, 220, 250 |
| `androidx.compose.foundation.layout.only` | Compose Multiplatform / Skia, window, input and motion adapters | 73, 145, 148, 151, 152, 156 |
| `androidx.compose.foundation.layout.padding` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 52, 53, 54, 55, 56, 57, 59, 63, 64, 67, 68, 70, 71, 73, 74, 75, 83, 90, 91, 92, 93, 95, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 110, 112, 116, 117, 118, 122, 123, 124, 125, 126, 129, 132, 134, 137, 139, 143, 145, 148, 151, 152, 155, 156, 163, 176, 179, 180, 182, 184, 185, 187, 188, 189, 192, 193, 196, 197, 202, 203, 205, 211, 220, 228, 244, 245, 250 |
| `androidx.compose.foundation.layout.safeDrawing` | Compose Multiplatform / Skia, window, input and motion adapters | 192, 193 |
| `androidx.compose.foundation.layout.safeDrawingPadding` | Compose Multiplatform / Skia, window, input and motion adapters | 100, 107 |
| `androidx.compose.foundation.layout.size` | Compose Multiplatform / Skia, window, input and motion adapters | 54, 55, 56, 57, 59, 60, 68, 70, 72, 73, 74, 75, 83, 91, 93, 96, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 112, 116, 117, 118, 119, 121, 122, 123, 126, 129, 132, 134, 137, 138, 139, 143, 145, 148, 151, 152, 155, 156, 163, 179, 182, 183, 184, 185, 187, 188, 189, 192, 193, 196, 197, 202, 203, 205, 211, 220, 244, 245, 250 |
| `androidx.compose.foundation.layout.sizeIn` | Compose Multiplatform / Skia, window, input and motion adapters | 54, 71, 83 |
| `androidx.compose.foundation.layout.statusBars` | Compose Multiplatform / Skia, window, input and motion adapters | 73, 83, 108, 151, 250 |
| `androidx.compose.foundation.layout.statusBarsPadding` | Compose Multiplatform / Skia, window, input and motion adapters | 73, 83, 112, 123, 134, 139, 145, 148, 151, 152, 156, 185, 187, 202 |
| `androidx.compose.foundation.layout.union` | Compose Multiplatform / Skia, window, input and motion adapters | 73, 134, 228 |
| `androidx.compose.foundation.layout.width` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 53, 54, 57, 59, 63, 67, 71, 72, 74, 83, 90, 91, 92, 93, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 112, 116, 117, 118, 122, 123, 125, 126, 129, 132, 134, 137, 139, 143, 145, 148, 151, 152, 155, 156, 163, 179, 184, 187, 188, 192, 193, 196, 197, 202, 203, 211, 220, 244, 245 |
| `androidx.compose.foundation.layout.widthIn` | Compose Multiplatform / Skia, window, input and motion adapters | 53, 54, 57, 59, 73, 83, 90, 98, 99, 100, 101, 104, 107, 112, 117, 118, 123, 125, 126, 132, 134, 137, 139, 145, 148, 151, 155, 163, 179, 180, 182, 184, 185, 187, 188, 192, 193, 196, 197, 205, 220, 250 |
| `androidx.compose.foundation.layout.windowInsetsPadding` | Compose Multiplatform / Skia, window, input and motion adapters | 73, 93, 145, 148, 151, 152, 156, 192, 193 |
| `androidx.compose.foundation.layout.wrapContentHeight` | Compose Multiplatform / Skia, window, input and motion adapters | 59 |
| `androidx.compose.foundation.layout.wrapContentSize` | Compose Multiplatform / Skia, window, input and motion adapters | 151, 155 |
| `androidx.compose.foundation.layout.wrapContentWidth` | Compose Multiplatform / Skia, window, input and motion adapters | 138, 155 |
| `androidx.compose.foundation.lazy.LazyColumn` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 87, 93, 98, 99, 108, 122, 123, 145, 155, 156, 196, 199, 202, 216, 217, 225 |
| `androidx.compose.foundation.lazy.LazyListState` | Compose Multiplatform / Skia, window, input and motion adapters | 61, 122 |
| `androidx.compose.foundation.lazy.LazyRow` | Compose Multiplatform / Skia, window, input and motion adapters | 52, 53, 72, 74, 83, 98, 100, 101, 105, 139, 145, 155, 187, 244 |
| `androidx.compose.foundation.lazy.grid.GridCells` | Compose Multiplatform / Skia, window, input and motion adapters | 124, 125 |
| `androidx.compose.foundation.lazy.grid.GridItemSpan` | Compose Multiplatform / Skia, window, input and motion adapters | 124, 125 |
| `androidx.compose.foundation.lazy.grid.LazyGridState` | Compose Multiplatform / Skia, window, input and motion adapters | 124, 125 |
| `androidx.compose.foundation.lazy.grid.LazyVerticalGrid` | Compose Multiplatform / Skia, window, input and motion adapters | 124, 125 |
| `androidx.compose.foundation.lazy.grid.itemsIndexed` | Compose Multiplatform / Skia, window, input and motion adapters | 124, 125 |
| `androidx.compose.foundation.lazy.grid.rememberLazyGridState` | Compose Multiplatform / Skia, window, input and motion adapters | 112 |
| `androidx.compose.foundation.lazy.items` | Compose Multiplatform / Skia, window, input and motion adapters | 53, 83, 98, 99, 139, 145, 155, 156, 187, 196, 202, 216, 217, 225, 244 |
| `androidx.compose.foundation.lazy.itemsIndexed` | Compose Multiplatform / Skia, window, input and motion adapters | 52, 72, 74, 83, 87, 93, 100, 101, 105, 108, 122, 123, 156, 199 |
| `androidx.compose.foundation.lazy.rememberLazyListState` | Compose Multiplatform / Skia, window, input and motion adapters | 72, 83, 87, 108, 112, 123, 145, 199 |
| `androidx.compose.foundation.pager.HorizontalPager` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 77, 112, 216 |
| `androidx.compose.foundation.pager.PagerState` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 216 |
| `androidx.compose.foundation.pager.rememberPagerState` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 77, 108, 112, 216 |
| `androidx.compose.foundation.rememberScrollState` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 54, 57, 77, 83, 85, 100, 101, 104, 107, 117, 118, 125, 126, 132, 134, 139, 143, 151, 156, 179, 180, 182, 185, 187, 188, 192, 193, 196, 197, 203, 205, 206, 208, 211, 212, 214, 217, 220, 223, 224, 244, 250 |
| `androidx.compose.foundation.selection.selectable` | Compose Multiplatform / Skia, window, input and motion adapters | 134 |
| `androidx.compose.foundation.selection.selectableGroup` | Compose Multiplatform / Skia, window, input and motion adapters | 137 |
| `androidx.compose.foundation.selection.toggleable` | Compose Multiplatform / Skia, window, input and motion adapters | 184 |
| `androidx.compose.foundation.shape.CircleShape` | Compose Multiplatform / Skia, window, input and motion adapters | 65, 72, 73, 75, 83, 85, 87, 91, 98, 99, 100, 101, 105, 106, 107, 112, 116, 117, 118, 119, 121, 122, 125, 129, 132, 133, 134, 137, 139, 143, 145, 148, 151, 154, 155, 156, 157, 163, 179, 182, 183, 184, 185, 187, 188, 197, 202, 203, 204, 205, 206, 209, 211, 212, 214, 216, 217, 218, 220, 223, 224, 225, 240, 244, 245, 250 |
| `androidx.compose.foundation.shape.CornerBasedShape` | Compose Multiplatform / Skia, window, input and motion adapters | 235 |
| `androidx.compose.foundation.shape.RoundedCornerShape` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 53, 59, 60, 63, 67, 74, 83, 85, 87, 90, 91, 93, 98, 100, 101, 103, 105, 106, 118, 120, 126, 133, 134, 136, 138, 139, 145, 152, 156, 157, 176, 184, 185, 189, 192, 193, 196, 197, 204, 205, 206, 208, 209, 212, 214, 216, 217, 218, 220, 222, 223, 224, 225, 231, 240, 244, 245, 250 |
| `androidx.compose.foundation.text.BasicTextField` | Compose Multiplatform / Skia, window, input and motion adapters | 99, 101, 117, 139, 187, 189, 193, 196, 199, 205, 211, 212, 216, 223, 225, 244, 245 |
| `androidx.compose.foundation.text.KeyboardActions` | Compose Multiplatform / Skia, window, input and motion adapters | 199, 244, 245 |
| `androidx.compose.foundation.text.KeyboardOptions` | Compose Multiplatform / Skia, window, input and motion adapters | 199, 244, 245 |
| `androidx.compose.foundation.verticalScroll` | Compose Multiplatform / Skia, window, input and motion adapters | 54, 57, 77, 83, 85, 100, 101, 104, 107, 117, 118, 126, 132, 134, 139, 143, 179, 180, 182, 187, 188, 192, 193, 197, 203, 205, 206, 208, 212, 220, 223, 224, 244, 250 |
| `androidx.compose.material.icons.Icons` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 85, 87, 93, 96, 98, 99, 100, 101, 102, 104, 105, 106, 107, 108, 112, 118, 119, 120, 121, 122, 123, 124, 125, 126, 129, 132, 133, 137, 139, 143, 145, 151, 152, 154, 155, 156, 163, 179, 182, 183, 184, 185, 187, 188, 189, 193, 196, 197, 199, 203, 204, 205, 206, 207, 208, 209, 211, 212, 214, 216, 217, 218, 220, 222, 223, 224, 225, 244, 245 |
| `androidx.compose.material.icons.automirrored.filled.ArrowBack` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.material.icons.automirrored.filled.ArrowForward` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.material.icons.automirrored.filled.VolumeMute` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.material.icons.automirrored.filled.VolumeUp` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.material.icons.automirrored.outlined.ArrowBack` | Compose Multiplatform / Skia, window, input and motion adapters | 99, 118, 137, 151, 193, 199, 206, 216, 217, 244 |
| `androidx.compose.material.icons.automirrored.outlined.ArrowForward` | Compose Multiplatform / Skia, window, input and motion adapters | 137 |
| `androidx.compose.material.icons.automirrored.outlined.ArrowForwardIos` | Compose Multiplatform / Skia, window, input and motion adapters | 216 |
| `androidx.compose.material.icons.automirrored.outlined.Backspace` | Compose Multiplatform / Skia, window, input and motion adapters | 182 |
| `androidx.compose.material.icons.automirrored.outlined.NavigateBefore` | Compose Multiplatform / Skia, window, input and motion adapters | 152 |
| `androidx.compose.material.icons.automirrored.outlined.NavigateNext` | Compose Multiplatform / Skia, window, input and motion adapters | 152 |
| `androidx.compose.material.icons.automirrored.outlined.OpenInNew` | Compose Multiplatform / Skia, window, input and motion adapters | 189 |
| `androidx.compose.material.icons.automirrored.outlined.PlaylistAdd` | Compose Multiplatform / Skia, window, input and motion adapters | 126, 132 |
| `androidx.compose.material.icons.automirrored.outlined.Send` | Compose Multiplatform / Skia, window, input and motion adapters | 244 |
| `androidx.compose.material.icons.automirrored.outlined.Undo` | Compose Multiplatform / Skia, window, input and motion adapters | 193 |
| `androidx.compose.material.icons.filled.ArrowDownward` | Compose Multiplatform / Skia, window, input and motion adapters | 96 |
| `androidx.compose.material.icons.filled.Bookmark` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.material.icons.filled.Check` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 98 |
| `androidx.compose.material.icons.filled.CheckCircle` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.material.icons.filled.CheckCircleOutline` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.material.icons.filled.Close` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.material.icons.filled.DeleteOutline` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.material.icons.filled.MoreVert` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.material.icons.filled.Pause` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.material.icons.filled.PlayArrow` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.material.icons.filled.PlaylistAdd` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.material.icons.filled.Star` | Compose Multiplatform / Skia, window, input and motion adapters | 151, 197 |
| `androidx.compose.material.icons.outlined.*` | Compose Multiplatform / Skia, window, input and motion adapters | 207, 216, 217, 225 |
| `androidx.compose.material.icons.outlined.AcUnit` | Compose Multiplatform / Skia, window, input and motion adapters | 193 |
| `androidx.compose.material.icons.outlined.Add` | Compose Multiplatform / Skia, window, input and motion adapters | 99, 124, 129, 184, 193, 196, 206 |
| `androidx.compose.material.icons.outlined.AutoAwesome` | Compose Multiplatform / Skia, window, input and motion adapters | 100, 101, 106, 107, 199 |
| `androidx.compose.material.icons.outlined.Block` | Compose Multiplatform / Skia, window, input and motion adapters | 126 |
| `androidx.compose.material.icons.outlined.Bookmark` | Compose Multiplatform / Skia, window, input and motion adapters | 193 |
| `androidx.compose.material.icons.outlined.BookmarkAdd` | Compose Multiplatform / Skia, window, input and motion adapters | 83 |
| `androidx.compose.material.icons.outlined.BookmarkBorder` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 193 |
| `androidx.compose.material.icons.outlined.CardGiftcard` | Compose Multiplatform / Skia, window, input and motion adapters | 102, 106 |
| `androidx.compose.material.icons.outlined.CastConnected` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 244 |
| `androidx.compose.material.icons.outlined.Check` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 87, 99, 100, 101, 105, 107, 118, 119, 121, 129, 139, 145, 151, 155, 156, 184, 187, 189, 196, 197, 199, 203, 206, 211, 212 |
| `androidx.compose.material.icons.outlined.CheckCircle` | Compose Multiplatform / Skia, window, input and motion adapters | 99, 223, 224 |
| `androidx.compose.material.icons.outlined.CheckCircleOutline` | Compose Multiplatform / Skia, window, input and motion adapters | 218 |
| `androidx.compose.material.icons.outlined.ChevronRight` | Compose Multiplatform / Skia, window, input and motion adapters | 99, 101, 102, 105, 139, 151, 184, 208, 209, 218, 222 |
| `androidx.compose.material.icons.outlined.CleaningServices` | Compose Multiplatform / Skia, window, input and motion adapters | 218 |
| `androidx.compose.material.icons.outlined.Close` | Compose Multiplatform / Skia, window, input and motion adapters | 100, 101, 104, 107, 133, 139, 145, 151, 154, 156, 163, 179, 187, 188, 189, 193, 196, 197, 199, 205, 211, 223, 244 |
| `androidx.compose.material.icons.outlined.CloudOff` | Compose Multiplatform / Skia, window, input and motion adapters | 204 |
| `androidx.compose.material.icons.outlined.Coffee` | Compose Multiplatform / Skia, window, input and motion adapters | 104, 105, 106 |
| `androidx.compose.material.icons.outlined.ConfirmationNumber` | Compose Multiplatform / Skia, window, input and motion adapters | 101 |
| `androidx.compose.material.icons.outlined.ContentCopy` | Compose Multiplatform / Skia, window, input and motion adapters | 104, 143 |
| `androidx.compose.material.icons.outlined.ContentPaste` | Compose Multiplatform / Skia, window, input and motion adapters | 189, 205, 212 |
| `androidx.compose.material.icons.outlined.CurrencyRupee` | Compose Multiplatform / Skia, window, input and motion adapters | 104 |
| `androidx.compose.material.icons.outlined.DeleteOutline` | Compose Multiplatform / Skia, window, input and motion adapters | 112, 123, 124, 189, 224 |
| `androidx.compose.material.icons.outlined.Description` | Compose Multiplatform / Skia, window, input and motion adapters | 208 |
| `androidx.compose.material.icons.outlined.Download` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 93, 122, 123, 125, 132, 224 |
| `androidx.compose.material.icons.outlined.DownloadDone` | Compose Multiplatform / Skia, window, input and motion adapters | 98, 151 |
| `androidx.compose.material.icons.outlined.Edit` | Compose Multiplatform / Skia, window, input and motion adapters | 185 |
| `androidx.compose.material.icons.outlined.ErrorOutline` | Compose Multiplatform / Skia, window, input and motion adapters | 93, 119, 205, 218, 223, 224, 244 |
| `androidx.compose.material.icons.outlined.ExpandLess` | Compose Multiplatform / Skia, window, input and motion adapters | 101, 244 |
| `androidx.compose.material.icons.outlined.ExpandMore` | Compose Multiplatform / Skia, window, input and motion adapters | 101, 244 |
| `androidx.compose.material.icons.outlined.Extension` | Compose Multiplatform / Skia, window, input and motion adapters | 85, 108, 224, 244 |
| `androidx.compose.material.icons.outlined.FavoriteBorder` | Compose Multiplatform / Skia, window, input and motion adapters | 106, 208 |
| `androidx.compose.material.icons.outlined.FileDownload` | Compose Multiplatform / Skia, window, input and motion adapters | 98 |
| `androidx.compose.material.icons.outlined.Forward10` | Compose Multiplatform / Skia, window, input and motion adapters | 151, 244 |
| `androidx.compose.material.icons.outlined.Forward30` | Compose Multiplatform / Skia, window, input and motion adapters | 151 |
| `androidx.compose.material.icons.outlined.Forward5` | Compose Multiplatform / Skia, window, input and motion adapters | 151 |
| `androidx.compose.material.icons.outlined.History` | Compose Multiplatform / Skia, window, input and motion adapters | 101, 197 |
| `androidx.compose.material.icons.outlined.Home` | Compose Multiplatform / Skia, window, input and motion adapters | 244 |
| `androidx.compose.material.icons.outlined.Info` | Compose Multiplatform / Skia, window, input and motion adapters | 122, 126, 132, 151 |
| `androidx.compose.material.icons.outlined.Key` | Compose Multiplatform / Skia, window, input and motion adapters | 193, 212, 244 |
| `androidx.compose.material.icons.outlined.Keyboard` | Compose Multiplatform / Skia, window, input and motion adapters | 244 |
| `androidx.compose.material.icons.outlined.KeyboardArrowDown` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 118, 122, 139, 145, 155, 187, 197, 199, 204, 206, 245 |
| `androidx.compose.material.icons.outlined.KeyboardArrowLeft` | Compose Multiplatform / Skia, window, input and motion adapters | 245 |
| `androidx.compose.material.icons.outlined.KeyboardArrowRight` | Compose Multiplatform / Skia, window, input and motion adapters | 245 |
| `androidx.compose.material.icons.outlined.KeyboardArrowUp` | Compose Multiplatform / Skia, window, input and motion adapters | 204, 245 |
| `androidx.compose.material.icons.outlined.Language` | Compose Multiplatform / Skia, window, input and motion adapters | 137, 203 |
| `androidx.compose.material.icons.outlined.LightMode` | Compose Multiplatform / Skia, window, input and motion adapters | 152 |
| `androidx.compose.material.icons.outlined.Link` | Compose Multiplatform / Skia, window, input and motion adapters | 220 |
| `androidx.compose.material.icons.outlined.LinkOff` | Compose Multiplatform / Skia, window, input and motion adapters | 133, 143, 212, 244 |
| `androidx.compose.material.icons.outlined.LocalFlorist` | Compose Multiplatform / Skia, window, input and motion adapters | 193 |
| `androidx.compose.material.icons.outlined.Lock` | Compose Multiplatform / Skia, window, input and motion adapters | 184, 185, 188, 189 |
| `androidx.compose.material.icons.outlined.LockOpen` | Compose Multiplatform / Skia, window, input and motion adapters | 105 |
| `androidx.compose.material.icons.outlined.Memory` | Compose Multiplatform / Skia, window, input and motion adapters | 214 |
| `androidx.compose.material.icons.outlined.MoreHoriz` | Compose Multiplatform / Skia, window, input and motion adapters | 244 |
| `androidx.compose.material.icons.outlined.MoreVert` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 118 |
| `androidx.compose.material.icons.outlined.Movie` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 197 |
| `androidx.compose.material.icons.outlined.OpenInNew` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 101, 104, 105, 106, 122, 143, 205, 220 |
| `androidx.compose.material.icons.outlined.Pause` | Compose Multiplatform / Skia, window, input and motion adapters | 98 |
| `androidx.compose.material.icons.outlined.Person` | Compose Multiplatform / Skia, window, input and motion adapters | 183 |
| `androidx.compose.material.icons.outlined.PlayArrow` | Compose Multiplatform / Skia, window, input and motion adapters | 143, 193 |
| `androidx.compose.material.icons.outlined.PlayCircle` | Compose Multiplatform / Skia, window, input and motion adapters | 143 |
| `androidx.compose.material.icons.outlined.PlaylistAdd` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 99 |
| `androidx.compose.material.icons.outlined.Refresh` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 98, 101, 106, 143, 156, 189, 193, 206, 212, 214, 244 |
| `androidx.compose.material.icons.outlined.Remove` | Compose Multiplatform / Skia, window, input and motion adapters | 187, 206 |
| `androidx.compose.material.icons.outlined.Replay10` | Compose Multiplatform / Skia, window, input and motion adapters | 151, 244 |
| `androidx.compose.material.icons.outlined.Replay30` | Compose Multiplatform / Skia, window, input and motion adapters | 151 |
| `androidx.compose.material.icons.outlined.Replay5` | Compose Multiplatform / Skia, window, input and motion adapters | 151 |
| `androidx.compose.material.icons.outlined.Search` | Compose Multiplatform / Skia, window, input and motion adapters | 196, 197, 199, 211 |
| `androidx.compose.material.icons.outlined.Security` | Compose Multiplatform / Skia, window, input and motion adapters | 208 |
| `androidx.compose.material.icons.outlined.Settings` | Compose Multiplatform / Skia, window, input and motion adapters | 188 |
| `androidx.compose.material.icons.outlined.SettingsBackupRestore` | Compose Multiplatform / Skia, window, input and motion adapters | 218 |
| `androidx.compose.material.icons.outlined.SettingsRemote` | Compose Multiplatform / Skia, window, input and motion adapters | 143 |
| `androidx.compose.material.icons.outlined.Share` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 126, 132, 143 |
| `androidx.compose.material.icons.outlined.SkipNext` | Compose Multiplatform / Skia, window, input and motion adapters | 151, 244 |
| `androidx.compose.material.icons.outlined.SkipPrevious` | Compose Multiplatform / Skia, window, input and motion adapters | 151, 244 |
| `androidx.compose.material.icons.outlined.SmartDisplay` | Compose Multiplatform / Skia, window, input and motion adapters | 143 |
| `androidx.compose.material.icons.outlined.Speed` | Compose Multiplatform / Skia, window, input and motion adapters | 214, 224 |
| `androidx.compose.material.icons.outlined.StarOutline` | Compose Multiplatform / Skia, window, input and motion adapters | 106 |
| `androidx.compose.material.icons.outlined.Stop` | Compose Multiplatform / Skia, window, input and motion adapters | 244 |
| `androidx.compose.material.icons.outlined.SwapHoriz` | Compose Multiplatform / Skia, window, input and motion adapters | 100, 101, 139, 187 |
| `androidx.compose.material.icons.outlined.Sync` | Compose Multiplatform / Skia, window, input and motion adapters | 204 |
| `androidx.compose.material.icons.outlined.SystemUpdateAlt` | Compose Multiplatform / Skia, window, input and motion adapters | 222 |
| `androidx.compose.material.icons.outlined.Tune` | Compose Multiplatform / Skia, window, input and motion adapters | 193, 244 |
| `androidx.compose.material.icons.outlined.Tv` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 143, 212, 244 |
| `androidx.compose.material.icons.outlined.VideoLibrary` | Compose Multiplatform / Skia, window, input and motion adapters | 99, 120, 123, 124 |
| `androidx.compose.material.icons.outlined.Visibility` | Compose Multiplatform / Skia, window, input and motion adapters | 189, 212 |
| `androidx.compose.material.icons.outlined.VisibilityOff` | Compose Multiplatform / Skia, window, input and motion adapters | 189, 193, 212 |
| `androidx.compose.material.icons.outlined.WifiOff` | Compose Multiplatform / Skia, window, input and motion adapters | 154 |
| `androidx.compose.material.icons.outlined.WorkspacePremium` | Compose Multiplatform / Skia, window, input and motion adapters | 106 |
| `androidx.compose.material3.*` | Compose Multiplatform / Skia, window, input and motion adapters | 154, 216, 217, 224, 225 |
| `androidx.compose.material3.CircularProgressIndicator` | Compose Multiplatform / Skia, window, input and motion adapters | 75, 77, 83, 96, 98, 101, 106, 108, 119, 132, 137, 139, 143, 148, 184, 189, 196, 199, 204, 205, 206, 212, 218, 223, 244 |
| `androidx.compose.material3.DropdownMenu` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 123 |
| `androidx.compose.material3.DropdownMenuItem` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 123 |
| `androidx.compose.material3.ExperimentalMaterial3Api` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 80, 83, 93, 108, 143, 155, 231, 244 |
| `androidx.compose.material3.HorizontalDivider` | Compose Multiplatform / Skia, window, input and motion adapters | 91, 93, 98, 99, 118, 126, 139, 184, 187, 197, 202, 203, 204, 205, 206, 208, 209, 220, 223, 244 |
| `androidx.compose.material3.Icon` | Compose Multiplatform / Skia, window, input and motion adapters | 54, 55, 56, 57, 59, 60, 62, 65, 66, 68, 70, 73, 75, 83, 85, 87, 96, 98, 99, 100, 101, 102, 104, 105, 106, 107, 110, 112, 116, 118, 119, 120, 121, 122, 123, 126, 129, 132, 133, 134, 137, 139, 143, 145, 151, 152, 155, 156, 163, 179, 182, 183, 184, 185, 187, 188, 189, 193, 196, 197, 199, 203, 204, 205, 206, 208, 209, 211, 212, 214, 218, 220, 222, 223, 244, 245 |
| `androidx.compose.material3.IconButton` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 133, 189, 212 |
| `androidx.compose.material3.LinearProgressIndicator` | Compose Multiplatform / Skia, window, input and motion adapters | 77, 98 |
| `androidx.compose.material3.MaterialTheme` | Compose Multiplatform / Skia, window, input and motion adapters | 2, 133, 242 |
| `androidx.compose.material3.ModalBottomSheet` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 93, 155 |
| `androidx.compose.material3.Scaffold` | Compose Multiplatform / Skia, window, input and motion adapters | 133 |
| `androidx.compose.material3.Shapes` | Compose Multiplatform / Skia, window, input and motion adapters | 240 |
| `androidx.compose.material3.SheetState` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 93, 231 |
| `androidx.compose.material3.SheetValue` | Compose Multiplatform / Skia, window, input and motion adapters | 231 |
| `androidx.compose.material3.Slider` | Compose Multiplatform / Skia, window, input and motion adapters | 156, 179, 193, 214 |
| `androidx.compose.material3.SliderDefaults` | Compose Multiplatform / Skia, window, input and motion adapters | 156, 179, 193, 214 |
| `androidx.compose.material3.Switch` | Compose Multiplatform / Skia, window, input and motion adapters | 156, 193 |
| `androidx.compose.material3.SwitchDefaults` | Compose Multiplatform / Skia, window, input and motion adapters | 156, 193 |
| `androidx.compose.material3.Text` | Compose Multiplatform / Skia, window, input and motion adapters | 47, 49, 50, 53, 54, 55, 56, 57, 59, 60, 62, 63, 64, 65, 66, 68, 70, 71, 72, 73, 74, 77, 83, 85, 87, 90, 92, 93, 95, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 112, 116, 117, 118, 122, 123, 124, 125, 126, 129, 132, 133, 134, 137, 139, 143, 145, 148, 151, 152, 155, 156, 163, 176, 179, 180, 182, 184, 185, 187, 188, 189, 192, 193, 196, 197, 199, 202, 203, 204, 205, 206, 208, 209, 211, 212, 214, 218, 220, 222, 223, 244, 245, 250 |
| `androidx.compose.material3.Typography` | Compose Multiplatform / Skia, window, input and motion adapters | 243 |
| `androidx.compose.material3.darkColorScheme` | Compose Multiplatform / Skia, window, input and motion adapters | 242 |
| `androidx.compose.material3.rememberModalBottomSheetState` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 93, 155 |
| `androidx.compose.runtime.*` | Compose Multiplatform / Skia, window, input and motion adapters | 47, 49, 50, 62, 66, 85, 87, 133, 154, 199, 204, 206, 209, 212, 214, 216, 217, 218, 222, 223, 224, 225 |
| `androidx.compose.runtime.Composable` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 52, 53, 54, 55, 56, 57, 58, 59, 60, 61, 63, 64, 65, 67, 68, 69, 70, 71, 72, 73, 74, 75, 77, 78, 79, 80, 83, 86, 90, 91, 92, 93, 95, 96, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 110, 112, 115, 116, 117, 118, 119, 120, 121, 122, 123, 124, 125, 126, 127, 129, 132, 134, 136, 137, 138, 139, 143, 145, 148, 151, 152, 155, 156, 157, 163, 176, 179, 180, 182, 183, 184, 185, 186, 187, 188, 189, 190, 192, 193, 196, 197, 202, 203, 205, 208, 211, 220, 221, 226, 228, 231, 232, 234, 235, 236, 238, 242, 244, 245, 250 |
| `androidx.compose.runtime.CompositionLocalProvider` | Compose Multiplatform / Skia, window, input and motion adapters | 2, 58, 83, 108, 112, 134, 139, 155, 193, 242, 250 |
| `androidx.compose.runtime.DisposableEffect` | Compose Multiplatform / Skia, window, input and motion adapters | 58, 59, 75, 77, 79, 83, 98, 99, 117, 127, 138, 151, 192, 231, 236, 244 |
| `androidx.compose.runtime.Immutable` | Compose Multiplatform / Skia, window, input and motion adapters | 20, 27, 28, 40, 178, 205, 226, 229, 232, 234, 236, 237, 349 |
| `androidx.compose.runtime.LaunchedEffect` | Compose Multiplatform / Skia, window, input and motion adapters | 53, 54, 57, 59, 72, 73, 74, 75, 77, 79, 83, 90, 92, 93, 96, 98, 99, 100, 101, 103, 106, 107, 108, 112, 117, 118, 122, 126, 132, 134, 138, 139, 143, 145, 148, 151, 163, 176, 179, 180, 182, 183, 184, 185, 187, 188, 190, 192, 193, 197, 202, 205, 208, 220, 226, 234, 236, 238, 244, 245, 250 |
| `androidx.compose.runtime.MutableLongState` | Compose Multiplatform / Skia, window, input and motion adapters | 190, 193 |
| `androidx.compose.runtime.SideEffect` | Compose Multiplatform / Skia, window, input and motion adapters | 58, 242 |
| `androidx.compose.runtime.Stable` | Compose Multiplatform / Skia, window, input and motion adapters | 58, 61, 236 |
| `androidx.compose.runtime.State` | Compose Multiplatform / Skia, window, input and motion adapters | 238 |
| `androidx.compose.runtime.collectAsState` | Compose Multiplatform / Skia, window, input and motion adapters | 2, 54, 73, 83, 93, 98, 99, 100, 101, 102, 103, 106, 108, 112, 139, 143, 183, 185, 187, 188, 193, 202, 211, 220, 242, 244, 250 |
| `androidx.compose.runtime.compositionLocalOf` | Compose Multiplatform / Skia, window, input and motion adapters | 51, 129, 134, 135, 192, 228, 238 |
| `androidx.compose.runtime.derivedStateOf` | Compose Multiplatform / Skia, window, input and motion adapters | 72, 73, 83, 108, 123, 145, 236 |
| `androidx.compose.runtime.getValue` | Compose Multiplatform / Skia, window, input and motion adapters | 2, 53, 54, 57, 58, 59, 68, 72, 73, 74, 75, 76, 77, 79, 83, 91, 93, 95, 96, 98, 99, 100, 101, 102, 103, 105, 106, 107, 108, 112, 116, 117, 118, 119, 121, 122, 123, 124, 125, 126, 129, 132, 134, 136, 137, 138, 139, 143, 145, 148, 151, 152, 155, 156, 157, 179, 180, 182, 183, 184, 185, 187, 188, 189, 190, 192, 193, 197, 202, 203, 205, 208, 211, 220, 226, 231, 232, 236, 238, 242, 244, 245, 250 |
| `androidx.compose.runtime.key` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 108 |
| `androidx.compose.runtime.mutableFloatStateOf` | Compose Multiplatform / Skia, window, input and motion adapters | 79, 83, 98, 99, 117, 126, 132, 134, 151, 152, 179, 193, 220, 226, 227 |
| `androidx.compose.runtime.mutableIntStateOf` | Compose Multiplatform / Skia, window, input and motion adapters | 58, 72, 75, 83, 98, 100, 103, 105, 134, 137, 139, 145, 152, 156, 183, 193, 244 |
| `androidx.compose.runtime.mutableLongStateOf` | Compose Multiplatform / Skia, window, input and motion adapters | 134, 152, 193 |
| `androidx.compose.runtime.mutableStateListOf` | Compose Multiplatform / Skia, window, input and motion adapters | 58 |
| `androidx.compose.runtime.mutableStateMapOf` | Compose Multiplatform / Skia, window, input and motion adapters | 58, 107, 112, 122, 134 |
| `androidx.compose.runtime.mutableStateOf` | Compose Multiplatform / Skia, window, input and motion adapters | 2, 53, 54, 57, 58, 59, 68, 72, 73, 74, 75, 76, 77, 79, 83, 93, 95, 98, 99, 100, 101, 103, 105, 106, 107, 108, 112, 117, 118, 122, 123, 124, 125, 126, 132, 134, 138, 139, 143, 145, 148, 151, 152, 155, 179, 180, 182, 183, 184, 185, 187, 188, 189, 193, 197, 202, 205, 208, 211, 220, 226, 231, 236, 238, 244, 245, 250 |
| `androidx.compose.runtime.produceState` | Compose Multiplatform / Skia, window, input and motion adapters | 103, 112, 183 |
| `androidx.compose.runtime.remember` | Compose Multiplatform / Skia, window, input and motion adapters | 2, 48, 53, 54, 56, 57, 58, 59, 60, 61, 63, 65, 67, 68, 70, 72, 73, 74, 75, 76, 77, 79, 83, 90, 92, 93, 95, 96, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 112, 117, 118, 122, 123, 124, 125, 126, 129, 132, 134, 137, 138, 139, 143, 145, 148, 151, 152, 155, 156, 157, 163, 176, 179, 180, 182, 183, 184, 185, 187, 188, 189, 190, 192, 193, 196, 197, 202, 205, 208, 211, 220, 226, 228, 231, 234, 235, 236, 238, 242, 244, 245, 250 |
| `androidx.compose.runtime.rememberCoroutineScope` | Compose Multiplatform / Skia, window, input and motion adapters | 54, 57, 59, 61, 72, 77, 83, 93, 98, 99, 100, 101, 106, 107, 112, 117, 126, 132, 134, 139, 143, 145, 151, 152, 179, 180, 182, 184, 185, 187, 188, 205, 220, 244, 245 |
| `androidx.compose.runtime.rememberUpdatedState` | Compose Multiplatform / Skia, window, input and motion adapters | 75, 79, 134, 145, 151, 152, 190, 245 |
| `androidx.compose.runtime.saveable.rememberSaveable` | Compose Multiplatform / Skia, window, input and motion adapters | 2, 108, 112, 199, 202, 216 |
| `androidx.compose.runtime.setValue` | Compose Multiplatform / Skia, window, input and motion adapters | 2, 53, 54, 57, 58, 59, 68, 72, 73, 74, 75, 76, 77, 79, 83, 93, 95, 98, 99, 100, 101, 103, 105, 106, 107, 108, 112, 117, 118, 122, 123, 124, 125, 126, 132, 134, 137, 138, 139, 143, 145, 148, 151, 152, 155, 156, 179, 180, 182, 183, 184, 185, 187, 188, 189, 193, 197, 202, 205, 208, 211, 220, 226, 231, 236, 238, 244, 245, 250 |
| `androidx.compose.runtime.snapshotFlow` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 145 |
| `androidx.compose.runtime.staticCompositionLocalOf` | Compose Multiplatform / Skia, window, input and motion adapters | 7, 58, 157, 229, 235, 236 |
| `androidx.compose.runtime.withFrameNanos` | Compose Multiplatform / Skia, window, input and motion adapters | 98, 145, 190 |
| `androidx.compose.ui.Alignment` | Compose Multiplatform / Skia, window, input and motion adapters | 47, 48, 49, 50, 53, 54, 55, 56, 57, 58, 59, 60, 62, 63, 64, 65, 66, 67, 68, 70, 71, 72, 73, 74, 75, 77, 83, 85, 87, 90, 91, 92, 93, 95, 96, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 112, 116, 117, 118, 119, 120, 121, 122, 123, 124, 125, 126, 129, 132, 133, 134, 137, 138, 139, 143, 145, 148, 151, 152, 154, 155, 156, 163, 175, 176, 178, 179, 180, 182, 183, 184, 185, 187, 188, 189, 192, 193, 196, 197, 199, 202, 203, 204, 205, 206, 208, 209, 211, 212, 214, 216, 217, 218, 220, 222, 223, 224, 225, 226, 244, 245, 250, 299, 300 |
| `androidx.compose.ui.Modifier` | Compose Multiplatform / Skia, window, input and motion adapters | 2, 47, 48, 49, 50, 52, 53, 54, 55, 56, 57, 58, 59, 60, 61, 62, 63, 64, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74, 75, 76, 77, 78, 79, 83, 85, 87, 90, 91, 92, 93, 95, 96, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 110, 112, 115, 116, 117, 118, 119, 120, 121, 122, 123, 124, 125, 126, 127, 129, 132, 133, 134, 136, 137, 138, 139, 143, 145, 148, 151, 152, 154, 155, 156, 157, 163, 176, 179, 180, 182, 183, 184, 185, 186, 187, 188, 189, 190, 192, 193, 196, 197, 199, 202, 203, 204, 205, 206, 208, 209, 211, 212, 214, 216, 217, 218, 220, 221, 222, 223, 224, 225, 226, 228, 231, 232, 234, 235, 236, 238, 244, 245, 250 |
| `androidx.compose.ui.composed` | Compose Multiplatform / Skia, window, input and motion adapters | 76, 96, 134, 136, 157, 197, 206, 223, 228, 231, 236, 238 |
| `androidx.compose.ui.draw.alpha` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 104, 139, 211, 214, 216, 245 |
| `androidx.compose.ui.draw.clip` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 49, 53, 54, 56, 57, 59, 60, 62, 63, 65, 66, 67, 68, 69, 70, 71, 73, 74, 75, 77, 83, 85, 87, 90, 91, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 112, 116, 117, 118, 119, 120, 121, 122, 123, 124, 125, 126, 129, 132, 133, 134, 136, 137, 138, 139, 143, 145, 148, 151, 152, 154, 155, 156, 157, 163, 176, 179, 182, 183, 184, 185, 187, 188, 189, 192, 193, 196, 197, 202, 203, 204, 205, 206, 208, 209, 211, 212, 214, 216, 217, 218, 220, 223, 224, 225, 231, 235, 244, 245, 250 |
| `androidx.compose.ui.draw.clipToBounds` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 73, 75, 79, 83, 103, 151, 152, 154, 183, 216 |
| `androidx.compose.ui.draw.drawBehind` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 59, 73, 74, 83, 95, 98, 100, 118, 123, 124, 132, 134, 136, 138, 157, 184, 185, 187, 197, 202, 206, 208, 209, 211, 212, 214, 218, 222, 236 |
| `androidx.compose.ui.draw.drawWithCache` | Compose Multiplatform / Skia, window, input and motion adapters | 53, 67, 68, 72, 74, 106, 118, 126, 132, 134, 145, 197, 206, 209, 223, 226, 235, 236 |
| `androidx.compose.ui.draw.drawWithContent` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 108, 163, 176, 185, 234, 250 |
| `androidx.compose.ui.focus.FocusRequester` | Compose Multiplatform / Skia, window, input and motion adapters | 54, 57, 77, 99, 117, 151, 154, 199, 220, 245 |
| `androidx.compose.ui.focus.focusRequester` | Compose Multiplatform / Skia, window, input and motion adapters | 54, 57, 59, 77, 83, 99, 117, 151, 154, 199, 220, 245 |
| `androidx.compose.ui.focus.onFocusChanged` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 76, 139, 187, 199, 205, 225 |
| `androidx.compose.ui.geometry.CornerRadius` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 59, 77, 106, 124, 134, 151, 163, 205, 218, 226, 250 |
| `androidx.compose.ui.geometry.Offset` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 50, 53, 59, 60, 61, 68, 72, 74, 77, 83, 91, 95, 100, 106, 118, 123, 126, 132, 134, 136, 151, 152, 153, 154, 157, 163, 176, 179, 185, 190, 192, 193, 197, 202, 205, 206, 208, 209, 211, 212, 214, 216, 218, 220, 222, 223, 226, 227, 235, 236, 237, 245, 250, 282 |
| `androidx.compose.ui.geometry.Rect` | Compose Multiplatform / Skia, window, input and motion adapters | 58, 83, 118, 123, 131, 134, 163, 179, 197, 199, 226, 250, 251 |
| `androidx.compose.ui.geometry.RoundRect` | Compose Multiplatform / Skia, window, input and motion adapters | 163 |
| `androidx.compose.ui.geometry.Size` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 59, 74, 77, 95, 106, 134, 151, 163, 179, 205, 218, 226, 235, 236, 245 |
| `androidx.compose.ui.graphics.BlendMode` | Compose Multiplatform / Skia, window, input and motion adapters | 74, 226, 235, 250 |
| `androidx.compose.ui.graphics.Brush` | Compose Multiplatform / Skia, window, input and motion adapters | 53, 57, 59, 67, 68, 72, 73, 74, 75, 77, 83, 87, 91, 100, 103, 106, 116, 118, 123, 126, 129, 132, 134, 136, 137, 138, 139, 145, 156, 157, 176, 185, 192, 193, 197, 202, 206, 209, 212, 214, 217, 223, 226, 231, 233, 235, 236, 239 |
| `androidx.compose.ui.graphics.Color` | Compose Multiplatform / Skia, window, input and motion adapters | 9, 23, 48, 50, 53, 54, 57, 59, 60, 63, 65, 67, 68, 69, 72, 73, 74, 75, 76, 77, 83, 85, 87, 90, 91, 93, 95, 96, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 110, 111, 112, 113, 116, 117, 118, 119, 121, 122, 123, 124, 125, 126, 129, 132, 133, 134, 136, 137, 138, 139, 143, 145, 148, 151, 152, 154, 155, 156, 157, 163, 176, 179, 180, 182, 183, 184, 185, 187, 188, 189, 190, 192, 193, 196, 197, 199, 202, 203, 204, 205, 206, 208, 209, 211, 212, 214, 216, 217, 218, 220, 222, 223, 224, 225, 226, 229, 231, 233, 234, 235, 236, 237, 239, 241, 243, 244, 245, 250, 302 |
| `androidx.compose.ui.graphics.ColorFilter` | Compose Multiplatform / Skia, window, input and motion adapters | 205 |
| `androidx.compose.ui.graphics.CompositingStrategy` | Compose Multiplatform / Skia, window, input and motion adapters | 226, 250 |
| `androidx.compose.ui.graphics.FilterQuality` | Compose Multiplatform / Skia, window, input and motion adapters | 103, 183 |
| `androidx.compose.ui.graphics.ImageBitmap` | Compose Multiplatform / Skia, window, input and motion adapters | 9 |
| `androidx.compose.ui.graphics.Outline` | Compose Multiplatform / Skia, window, input and motion adapters | 235 |
| `androidx.compose.ui.graphics.Paint` | Compose Multiplatform / Skia, window, input and motion adapters | 235 |
| `androidx.compose.ui.graphics.PaintingStyle` | Compose Multiplatform / Skia, window, input and motion adapters | 235 |
| `androidx.compose.ui.graphics.Path` | Compose Multiplatform / Skia, window, input and motion adapters | 67, 68, 74, 96, 126, 132, 134, 145, 163, 179, 205, 226, 235, 236 |
| `androidx.compose.ui.graphics.PathEffect` | Compose Multiplatform / Skia, window, input and motion adapters | 124, 184 |
| `androidx.compose.ui.graphics.PathFillType` | Compose Multiplatform / Skia, window, input and motion adapters | 110, 179 |
| `androidx.compose.ui.graphics.PathMeasure` | Compose Multiplatform / Skia, window, input and motion adapters | 96, 163 |
| `androidx.compose.ui.graphics.RectangleShape` | Compose Multiplatform / Skia, window, input and motion adapters | 73, 120, 138 |
| `androidx.compose.ui.graphics.RenderEffect` | Compose Multiplatform / Skia, window, input and motion adapters | 234 |
| `androidx.compose.ui.graphics.ShaderBrush` | Compose Multiplatform / Skia, window, input and motion adapters | 226 |
| `androidx.compose.ui.graphics.Shadow` | Compose Multiplatform / Skia, window, input and motion adapters | 53, 60, 154, 157, 176, 193 |
| `androidx.compose.ui.graphics.Shape` | Compose Multiplatform / Skia, window, input and motion adapters | 73, 76, 83, 118, 120, 129, 134, 136, 157, 184, 192, 197, 206, 223, 231, 235, 236 |
| `androidx.compose.ui.graphics.SolidColor` | Compose Multiplatform / Skia, window, input and motion adapters | 99, 101, 110, 111, 117, 155, 187, 189, 193, 196, 199, 205, 211, 212, 216, 223, 236, 244, 245 |
| `androidx.compose.ui.graphics.StrokeCap` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 96, 98, 110, 111, 119, 134, 151, 163, 205, 245 |
| `androidx.compose.ui.graphics.StrokeJoin` | Compose Multiplatform / Skia, window, input and motion adapters | 74, 96, 110, 111, 176, 205, 209 |
| `androidx.compose.ui.graphics.TransformOrigin` | Compose Multiplatform / Skia, window, input and motion adapters | 61, 112, 116, 118, 122, 126, 137, 139, 145, 152, 187, 193, 197, 199, 214, 216, 232, 234, 236, 238, 244, 250 |
| `androidx.compose.ui.graphics.addOutline` | Compose Multiplatform / Skia, window, input and motion adapters | 67, 68, 74, 126, 132, 134, 145, 235, 236 |
| `androidx.compose.ui.graphics.asComposePath` | Compose Multiplatform / Skia, window, input and motion adapters | 226 |
| `androidx.compose.ui.graphics.asComposeRenderEffect` | Compose Multiplatform / Skia, window, input and motion adapters | 226, 234, 235 |
| `androidx.compose.ui.graphics.asImageBitmap` | Compose Multiplatform / Skia, window, input and motion adapters | 9, 179 |
| `androidx.compose.ui.graphics.drawOutline` | Compose Multiplatform / Skia, window, input and motion adapters | 235 |
| `androidx.compose.ui.graphics.drawscope.ContentDrawScope` | Compose Multiplatform / Skia, window, input and motion adapters | 235, 236 |
| `androidx.compose.ui.graphics.drawscope.DrawScope` | Compose Multiplatform / Skia, window, input and motion adapters | 190 |
| `androidx.compose.ui.graphics.drawscope.Stroke` | Compose Multiplatform / Skia, window, input and motion adapters | 67, 68, 74, 96, 124, 126, 132, 134, 145, 151, 163, 176, 179, 184, 193, 205, 209, 235, 236, 245, 250 |
| `androidx.compose.ui.graphics.drawscope.clipPath` | Compose Multiplatform / Skia, window, input and motion adapters | 67, 68, 74, 126, 132, 134, 145, 235, 236 |
| `androidx.compose.ui.graphics.drawscope.clipRect` | Compose Multiplatform / Skia, window, input and motion adapters | 176 |
| `androidx.compose.ui.graphics.drawscope.drawIntoCanvas` | Compose Multiplatform / Skia, window, input and motion adapters | 68, 126, 134, 190, 226, 235, 236 |
| `androidx.compose.ui.graphics.drawscope.scale` | Compose Multiplatform / Skia, window, input and motion adapters | 134 |
| `androidx.compose.ui.graphics.drawscope.translate` | Compose Multiplatform / Skia, window, input and motion adapters | 134, 235 |
| `androidx.compose.ui.graphics.drawscope.withTransform` | Compose Multiplatform / Skia, window, input and motion adapters | 226 |
| `androidx.compose.ui.graphics.graphicsLayer` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 53, 54, 57, 59, 61, 68, 72, 73, 74, 75, 76, 77, 79, 83, 85, 87, 90, 92, 93, 96, 98, 99, 100, 107, 108, 112, 116, 117, 118, 121, 122, 125, 126, 129, 132, 133, 134, 137, 138, 139, 145, 148, 151, 152, 154, 155, 157, 179, 180, 182, 184, 185, 187, 188, 192, 193, 197, 199, 202, 204, 205, 206, 208, 209, 212, 214, 216, 220, 223, 226, 232, 234, 236, 238, 244, 245, 250 |
| `androidx.compose.ui.graphics.layer.GraphicsLayer` | Compose Multiplatform / Skia, window, input and motion adapters | 235 |
| `androidx.compose.ui.graphics.layer.drawLayer` | Compose Multiplatform / Skia, window, input and motion adapters | 235 |
| `androidx.compose.ui.graphics.lerp` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 68, 73, 83, 118, 190, 192, 206 |
| `androidx.compose.ui.graphics.luminance` | Compose Multiplatform / Skia, window, input and motion adapters | 129 |
| `androidx.compose.ui.graphics.nativeCanvas` | Compose Multiplatform / Skia, window, input and motion adapters | 68, 126, 134, 190, 226, 236 |
| `androidx.compose.ui.graphics.rememberGraphicsLayer` | Compose Multiplatform / Skia, window, input and motion adapters | 235 |
| `androidx.compose.ui.graphics.toArgb` | Compose Multiplatform / Skia, window, input and motion adapters | 68, 126, 134, 190, 235, 236 |
| `androidx.compose.ui.graphics.vector.ImageVector` | Compose Multiplatform / Skia, window, input and motion adapters | 55, 56, 57, 65, 68, 70, 78, 83, 99, 106, 110, 111, 118, 126, 129, 132, 134, 137, 151, 184, 207, 208, 223, 244 |
| `androidx.compose.ui.graphics.vector.PathBuilder` | Compose Multiplatform / Skia, window, input and motion adapters | 110 |
| `androidx.compose.ui.graphics.vector.addPathNodes` | Compose Multiplatform / Skia, window, input and motion adapters | 111 |
| `androidx.compose.ui.graphics.vector.path` | Compose Multiplatform / Skia, window, input and motion adapters | 110 |
| `androidx.compose.ui.hapticfeedback.HapticFeedback` | Compose Multiplatform / Skia, window, input and motion adapters | 61 |
| `androidx.compose.ui.hapticfeedback.HapticFeedbackType` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 57, 61, 68, 72, 83, 87, 93, 98, 100, 104, 106, 112, 117, 126, 132, 134, 139, 145, 151, 152, 180, 182, 185, 189, 192, 193, 203, 204, 205, 206, 209, 211, 212, 214, 216, 217, 218, 220, 223, 224, 236, 238, 244, 245 |
| `androidx.compose.ui.input.InputMode` | Compose Multiplatform / Skia, window, input and motion adapters | 76 |
| `androidx.compose.ui.input.key.Key` | Compose Multiplatform / Skia, window, input and motion adapters | 76, 133, 154 |
| `androidx.compose.ui.input.key.KeyEventType` | Compose Multiplatform / Skia, window, input and motion adapters | 133, 154 |
| `androidx.compose.ui.input.key.key` | Compose Multiplatform / Skia, window, input and motion adapters | 76, 133, 154 |
| `androidx.compose.ui.input.key.onKeyEvent` | Compose Multiplatform / Skia, window, input and motion adapters | 76, 133, 154 |
| `androidx.compose.ui.input.key.type` | Compose Multiplatform / Skia, window, input and motion adapters | 133, 154 |
| `androidx.compose.ui.input.nestedscroll.NestedScrollConnection` | Compose Multiplatform / Skia, window, input and motion adapters | 61, 216, 220 |
| `androidx.compose.ui.input.nestedscroll.NestedScrollSource` | Compose Multiplatform / Skia, window, input and motion adapters | 61, 216, 220 |
| `androidx.compose.ui.input.nestedscroll.nestedScroll` | Compose Multiplatform / Skia, window, input and motion adapters | 108, 216, 220 |
| `androidx.compose.ui.input.pointer.PointerEventPass` | Compose Multiplatform / Skia, window, input and motion adapters | 68, 236, 245, 250 |
| `androidx.compose.ui.input.pointer.pointerInput` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 59, 68, 129, 133, 134, 145, 151, 152, 156, 179, 187, 193, 226, 236, 238, 245, 250 |
| `androidx.compose.ui.input.pointer.positionChange` | Compose Multiplatform / Skia, window, input and motion adapters | 193, 245 |
| `androidx.compose.ui.input.pointer.positionChanged` | Compose Multiplatform / Skia, window, input and motion adapters | 68, 236 |
| `androidx.compose.ui.input.pointer.util.VelocityTracker` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 134, 187, 193 |
| `androidx.compose.ui.layout.ContentScale` | Compose Multiplatform / Skia, window, input and motion adapters | 47, 53, 57, 59, 63, 67, 74, 75, 77, 83, 99, 103, 106, 116, 120, 122, 123, 125, 126, 132, 138, 139, 145, 151, 154, 183, 193, 196, 197, 205 |
| `androidx.compose.ui.layout.LayoutCoordinates` | Compose Multiplatform / Skia, window, input and motion adapters | 235 |
| `androidx.compose.ui.layout.boundsInRoot` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 118, 123, 126, 134, 193, 197, 199, 202, 216 |
| `androidx.compose.ui.layout.layout` | Compose Multiplatform / Skia, window, input and motion adapters | 61, 73, 216 |
| `androidx.compose.ui.layout.onGloballyPositioned` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 73, 83, 87, 95, 99, 112, 117, 118, 123, 126, 132, 134, 187, 193, 197, 199, 202, 216, 220, 250 |
| `androidx.compose.ui.layout.onSizeChanged` | Compose Multiplatform / Skia, window, input and motion adapters | 58, 133, 137, 139, 151, 193 |
| `androidx.compose.ui.layout.positionInParent` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 95, 216 |
| `androidx.compose.ui.layout.positionInRoot` | Compose Multiplatform / Skia, window, input and motion adapters | 73, 250 |
| `androidx.compose.ui.node.DrawModifierNode` | Compose Multiplatform / Skia, window, input and motion adapters | 235, 236 |
| `androidx.compose.ui.node.GlobalPositionAwareModifierNode` | Compose Multiplatform / Skia, window, input and motion adapters | 235 |
| `androidx.compose.ui.node.ModifierNodeElement` | Compose Multiplatform / Skia, window, input and motion adapters | 235, 236 |
| `androidx.compose.ui.node.invalidateDraw` | Compose Multiplatform / Skia, window, input and motion adapters | 235, 236 |
| `androidx.compose.ui.node.requireGraphicsContext` | Compose Multiplatform / Skia, window, input and motion adapters | 235 |
| `androidx.compose.ui.platform.LocalClipboardManager` | Compose Multiplatform / Skia, window, input and motion adapters | 93, 189, 205, 212, 216 |
| `androidx.compose.ui.platform.LocalConfiguration` | Compose window environment and SwingPanel | 2, 59, 83, 87, 93, 98, 99, 107, 117, 126, 132, 145, 151, 152, 156, 187, 193, 220, 228 |
| `androidx.compose.ui.platform.LocalContext` | Compose window environment and SwingPanel | 47, 48, 53, 54, 56, 57, 59, 62, 65, 66, 70, 73, 74, 75, 77, 79, 83, 93, 96, 98, 99, 100, 101, 102, 103, 104, 106, 107, 123, 125, 129, 132, 134, 136, 138, 139, 143, 145, 152, 154, 155, 157, 183, 185, 187, 190, 193, 196, 197, 199, 202, 204, 205, 206, 208, 212, 216, 217, 218, 220, 222, 223, 224, 226, 228, 231, 235, 236, 242, 244, 250 |
| `androidx.compose.ui.platform.LocalDensity` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 53, 57, 58, 59, 60, 61, 72, 73, 74, 77, 83, 87, 90, 98, 99, 100, 112, 117, 118, 123, 125, 126, 132, 133, 134, 138, 139, 145, 148, 151, 152, 154, 155, 156, 176, 182, 184, 185, 187, 192, 193, 197, 199, 202, 205, 206, 209, 214, 216, 220, 223, 226, 234, 235, 238, 245, 250 |
| `androidx.compose.ui.platform.LocalFocusManager` | Compose Multiplatform / Skia, window, input and motion adapters | 139, 187, 199 |
| `androidx.compose.ui.platform.LocalHapticFeedback` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 57, 61, 68, 72, 83, 87, 93, 98, 100, 104, 106, 112, 117, 126, 132, 134, 139, 145, 151, 152, 180, 182, 185, 189, 192, 193, 203, 204, 205, 206, 209, 211, 212, 214, 216, 217, 218, 220, 223, 224, 236, 238, 244, 245 |
| `androidx.compose.ui.platform.LocalInputModeManager` | Compose Multiplatform / Skia, window, input and motion adapters | 76 |
| `androidx.compose.ui.platform.LocalLayoutDirection` | Compose Multiplatform / Skia, window, input and motion adapters | 2, 133, 134, 137, 138, 139, 206, 223, 228 |
| `androidx.compose.ui.platform.LocalSoftwareKeyboardController` | Compose Multiplatform / Skia, window, input and motion adapters | 139, 187, 199 |
| `androidx.compose.ui.platform.LocalUriHandler` | Compose Multiplatform / Skia, window, input and motion adapters | 189, 205, 212 |
| `androidx.compose.ui.platform.LocalView` | Compose window environment and SwingPanel | 53, 72, 112, 139, 157, 192, 226, 231, 242 |
| `androidx.compose.ui.res.painterResource` | Compose resources and locale service | 54, 59, 60, 63, 139, 151, 156, 204, 205, 220 |
| `androidx.compose.ui.res.stringResource` | Compose resources and locale service | 53, 56, 59, 83, 86, 101, 104, 108, 112, 122, 124, 125, 134, 137, 139, 143, 151, 154, 193, 197, 199, 202, 203, 209, 225 |
| `androidx.compose.ui.semantics.LiveRegionMode` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 56, 148, 199 |
| `androidx.compose.ui.semantics.ProgressBarRangeInfo` | Compose Multiplatform / Skia, window, input and motion adapters | 69, 151 |
| `androidx.compose.ui.semantics.Role` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 50, 62, 68, 71, 72, 74, 75, 83, 87, 90, 92, 95, 98, 99, 100, 101, 102, 104, 105, 106, 107, 112, 116, 117, 118, 122, 123, 124, 125, 126, 133, 134, 137, 139, 143, 145, 148, 151, 154, 155, 156, 157, 163, 179, 182, 184, 185, 187, 188, 189, 192, 193, 196, 197, 199, 202, 203, 204, 205, 206, 211, 214, 216, 223, 236, 238, 244, 245 |
| `androidx.compose.ui.semantics.clearAndSetSemantics` | Compose Multiplatform / Skia, window, input and motion adapters | 60, 74, 138, 139 |
| `androidx.compose.ui.semantics.contentDescription` | Compose Multiplatform / Skia, window, input and motion adapters | 59, 60, 62, 63, 67, 72, 74, 90, 92, 103, 116, 119, 134, 137, 139, 148, 151, 183, 184, 185, 187 |
| `androidx.compose.ui.semantics.heading` | Compose Multiplatform / Skia, window, input and motion adapters | 55, 56, 71, 83, 93, 112, 139, 202, 206 |
| `androidx.compose.ui.semantics.liveRegion` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 56, 148, 199 |
| `androidx.compose.ui.semantics.progressBarRangeInfo` | Compose Multiplatform / Skia, window, input and motion adapters | 69, 151 |
| `androidx.compose.ui.semantics.role` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 72, 74, 90, 92, 95, 134, 184, 185, 188, 204, 206 |
| `androidx.compose.ui.semantics.selected` | Compose Multiplatform / Skia, window, input and motion adapters | 50, 72, 95, 134, 184, 185, 188 |
| `androidx.compose.ui.semantics.semantics` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 50, 55, 56, 59, 60, 62, 63, 67, 69, 71, 72, 74, 83, 87, 90, 92, 93, 95, 99, 103, 112, 116, 119, 134, 137, 139, 148, 151, 183, 184, 185, 187, 188, 199, 202, 204, 206 |
| `androidx.compose.ui.semantics.stateDescription` | Compose Multiplatform / Skia, window, input and motion adapters | 137 |
| `androidx.compose.ui.text.AnnotatedString` | Compose Multiplatform / Skia, window, input and motion adapters | 93, 212 |
| `androidx.compose.ui.text.PlatformTextStyle` | Compose Multiplatform / Skia, window, input and motion adapters | 63, 65, 74 |
| `androidx.compose.ui.text.SpanStyle` | Compose Multiplatform / Skia, window, input and motion adapters | 63, 77 |
| `androidx.compose.ui.text.TextRange` | Compose Multiplatform / Skia, window, input and motion adapters | 199 |
| `androidx.compose.ui.text.TextStyle` | Compose Multiplatform / Skia, window, input and motion adapters | 53, 63, 64, 65, 72, 83, 87, 90, 92, 93, 99, 100, 101, 102, 103, 104, 105, 106, 107, 113, 116, 117, 118, 125, 126, 129, 132, 139, 145, 151, 154, 156, 157, 176, 179, 182, 184, 185, 187, 188, 197, 202, 205, 206, 209, 211, 212, 214, 216, 217, 218, 220, 224, 225, 231, 243, 244, 245 |
| `androidx.compose.ui.text.buildAnnotatedString` | Compose Multiplatform / Skia, window, input and motion adapters | 63, 77 |
| `androidx.compose.ui.text.font.Font` | Compose Multiplatform / Skia, window, input and motion adapters | 243 |
| `androidx.compose.ui.text.font.FontFamily` | Compose Multiplatform / Skia, window, input and motion adapters | 101, 176, 205, 243, 244, 245 |
| `androidx.compose.ui.text.font.FontStyle` | Compose Multiplatform / Skia, window, input and motion adapters | 243 |
| `androidx.compose.ui.text.font.FontWeight` | Compose Multiplatform / Skia, window, input and motion adapters | 47, 49, 50, 53, 55, 56, 57, 59, 60, 63, 65, 68, 70, 71, 72, 73, 74, 77, 83, 87, 90, 92, 93, 95, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 113, 116, 117, 118, 125, 126, 129, 132, 133, 134, 137, 139, 143, 145, 148, 151, 152, 154, 155, 156, 157, 163, 176, 179, 182, 184, 185, 187, 188, 189, 192, 193, 197, 199, 202, 203, 204, 205, 206, 208, 209, 211, 212, 214, 216, 217, 218, 220, 222, 224, 225, 243, 244, 245, 250 |
| `androidx.compose.ui.text.input.ImeAction` | Compose Multiplatform / Skia, window, input and motion adapters | 199, 244, 245 |
| `androidx.compose.ui.text.input.KeyboardType` | Compose Multiplatform / Skia, window, input and motion adapters | 244, 245 |
| `androidx.compose.ui.text.input.PasswordVisualTransformation` | Compose Multiplatform / Skia, window, input and motion adapters | 189, 212 |
| `androidx.compose.ui.text.input.TextFieldValue` | Compose Multiplatform / Skia, window, input and motion adapters | 199 |
| `androidx.compose.ui.text.input.VisualTransformation` | Compose Multiplatform / Skia, window, input and motion adapters | 189, 212 |
| `androidx.compose.ui.text.style.TextAlign` | Compose Multiplatform / Skia, window, input and motion adapters | 47, 53, 54, 55, 56, 72, 77, 83, 85, 93, 100, 122, 123, 124, 125, 137, 139, 151, 154, 176, 178, 180, 182, 184, 185, 193, 202, 206, 212, 220, 223, 300 |
| `androidx.compose.ui.text.style.TextOverflow` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 50, 53, 54, 57, 59, 60, 62, 63, 65, 66, 68, 70, 71, 73, 77, 83, 90, 92, 93, 95, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 112, 116, 117, 118, 122, 123, 124, 125, 126, 129, 132, 133, 134, 137, 139, 143, 145, 148, 151, 154, 155, 156, 163, 176, 179, 180, 182, 184, 185, 187, 188, 189, 192, 193, 196, 197, 199, 202, 203, 204, 205, 206, 208, 209, 211, 212, 214, 216, 217, 218, 222, 223, 224, 225, 244, 250 |
| `androidx.compose.ui.text.withStyle` | Compose Multiplatform / Skia, window, input and motion adapters | 63, 77 |
| `androidx.compose.ui.tooling.preview.Preview` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 50, 69, 93, 110 |
| `androidx.compose.ui.unit.Density` | Compose Multiplatform / Skia, window, input and motion adapters | 235 |
| `androidx.compose.ui.unit.Dp` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 51, 61, 67, 68, 70, 73, 83, 96, 106, 118, 120, 129, 136, 138, 145, 153, 157, 182, 183, 184, 192, 205, 206, 223, 228, 231, 232, 233, 235, 236, 237, 238, 240, 244 |
| `androidx.compose.ui.unit.IntOffset` | Compose Multiplatform / Skia, window, input and motion adapters | 58, 87, 103, 118, 133, 139, 151, 155, 179, 183, 187, 197, 199, 220, 234, 238, 250 |
| `androidx.compose.ui.unit.IntSize` | Compose Multiplatform / Skia, window, input and motion adapters | 58, 103, 179, 183, 193, 234, 235, 238 |
| `androidx.compose.ui.unit.LayoutDirection` | Compose Multiplatform / Skia, window, input and motion adapters | 2, 134, 137, 138, 139, 176, 206, 223, 235 |
| `androidx.compose.ui.unit.TextUnit` | Compose Multiplatform / Skia, window, input and motion adapters | 51, 68, 70 |
| `androidx.compose.ui.unit.Velocity` | Compose Multiplatform / Skia, window, input and motion adapters | 61, 220 |
| `androidx.compose.ui.unit.dp` | Compose Multiplatform / Skia, window, input and motion adapters | 48, 49, 50, 51, 53, 54, 55, 57, 58, 59, 60, 61, 62, 63, 65, 67, 68, 69, 70, 71, 72, 73, 74, 75, 76, 77, 83, 85, 87, 90, 91, 92, 93, 96, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 110, 111, 112, 113, 116, 117, 118, 119, 120, 122, 123, 124, 125, 126, 129, 132, 133, 134, 137, 138, 139, 143, 145, 148, 151, 152, 153, 154, 155, 156, 157, 163, 176, 179, 180, 182, 183, 184, 185, 187, 188, 189, 192, 193, 196, 197, 199, 202, 203, 204, 205, 206, 208, 209, 211, 212, 214, 216, 217, 218, 220, 222, 223, 224, 225, 226, 228, 230, 231, 232, 234, 235, 236, 237, 238, 240, 244, 245, 250, 305 |
| `androidx.compose.ui.unit.em` | Compose Multiplatform / Skia, window, input and motion adapters | 53, 59, 60, 63, 71, 73, 74, 90, 92, 93, 113, 132, 139, 205, 212, 218 |
| `androidx.compose.ui.unit.sp` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 51, 53, 59, 60, 65, 68, 70, 72, 73, 74, 83, 87, 90, 92, 93, 95, 96, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 112, 113, 116, 117, 118, 123, 125, 126, 129, 132, 133, 134, 137, 139, 143, 145, 148, 151, 152, 154, 155, 156, 157, 163, 176, 179, 182, 184, 185, 187, 188, 189, 192, 193, 196, 197, 199, 202, 203, 204, 205, 206, 209, 211, 212, 214, 216, 217, 218, 220, 224, 225, 243, 244, 245 |
| `androidx.compose.ui.viewinterop.AndroidView` | Compose window environment and SwingPanel | 75, 79, 154 |
| `androidx.compose.ui.window.Dialog` | Compose Multiplatform / Skia, window, input and motion adapters | 57, 100, 101, 104, 107, 179, 180, 182, 184, 185, 187, 188, 192, 205, 206, 208, 212, 223 |
| `androidx.compose.ui.window.DialogProperties` | Compose Multiplatform / Skia, window, input and motion adapters | 57, 100, 101, 104, 107, 179, 180, 182, 184, 185, 187, 188, 192, 205, 206, 208, 212, 223 |
| `androidx.compose.ui.window.DialogWindowProvider` | Compose Multiplatform / Skia, window, input and motion adapters | 192, 231 |
| `androidx.compose.ui.window.Popup` | Compose Multiplatform / Skia, window, input and motion adapters | 58, 118, 139, 151, 155, 187, 197, 199 |
| `androidx.compose.ui.window.PopupProperties` | Compose Multiplatform / Skia, window, input and motion adapters | 58, 118, 139, 151, 155, 187, 197, 199 |
| `androidx.compose.ui.zIndex` | Compose Multiplatform / Skia, window, input and motion adapters | 54, 68, 74, 76, 77, 83, 85, 98, 99, 117, 133, 145, 154, 192, 193, 220, 236, 250 |
| `androidx.core.app.NotificationCompat` | Desktop app lifecycle, URI intents, tray and window service | 46 |
| `androidx.core.app.ServiceCompat` | Desktop app lifecycle, URI intents, tray and window service | 46 |
| `androidx.core.content.ContextCompat` | Desktop app lifecycle, URI intents, tray and window service | 2 |
| `androidx.core.content.FileProvider` | NIO FileStore, app directories and portal file access | 40 |
| `androidx.core.content.pm.PackageInfoCompat` | Desktop app lifecycle, URI intents, tray and window service | 7 |
| `androidx.core.content.res.ResourcesCompat` | Desktop app lifecycle, URI intents, tray and window service | 226 |
| `androidx.core.util.AtomicFile` | Desktop app lifecycle, URI intents, tray and window service | 11, 44 |
| `androidx.core.view.WindowCompat` | Desktop app lifecycle, URI intents, tray and window service | 154, 192, 242 |
| `androidx.core.view.WindowInsetsCompat` | Desktop app lifecycle, URI intents, tray and window service | 154 |
| `androidx.core.view.WindowInsetsControllerCompat` | Desktop app lifecycle, URI intents, tray and window service | 154 |
| `androidx.credentials.CredentialManager` | System browser OAuth and Secret Service / DPAPI | 37 |
| `androidx.credentials.CredentialOption` | System browser OAuth and Secret Service / DPAPI | 37 |
| `androidx.credentials.CustomCredential` | System browser OAuth and Secret Service / DPAPI | 37 |
| `androidx.credentials.GetCredentialRequest` | System browser OAuth and Secret Service / DPAPI | 37 |
| `androidx.credentials.GetCredentialResponse` | System browser OAuth and Secret Service / DPAPI | 37 |
| `androidx.credentials.exceptions.GetCredentialCancellationException` | System browser OAuth and Secret Service / DPAPI | 37 |
| `androidx.credentials.exceptions.GetCredentialException` | System browser OAuth and Secret Service / DPAPI | 37 |
| `androidx.credentials.exceptions.NoCredentialException` | System browser OAuth and Secret Service / DPAPI | 37 |
| `androidx.datastore.core.DataStore` | JVM DataStore preferences and credential vault | 7, 21, 25 |
| `androidx.datastore.preferences.core.*` | JVM DataStore preferences and credential vault | 4, 21, 219 |
| `androidx.datastore.preferences.core.Preferences` | JVM DataStore preferences and credential vault | 7, 25 |
| `androidx.datastore.preferences.core.edit` | JVM DataStore preferences and credential vault | 7, 25 |
| `androidx.datastore.preferences.core.emptyPreferences` | JVM DataStore preferences and credential vault | 7 |
| `androidx.datastore.preferences.core.intPreferencesKey` | JVM DataStore preferences and credential vault | 7, 25 |
| `androidx.datastore.preferences.core.longPreferencesKey` | JVM DataStore preferences and credential vault | 7, 25 |
| `androidx.datastore.preferences.core.stringPreferencesKey` | JVM DataStore preferences and credential vault | 7, 25 |
| `androidx.datastore.preferences.preferencesDataStore` | JVM DataStore preferences and credential vault | 7, 21, 25 |
| `androidx.lifecycle.AndroidViewModel` | Multiplatform lifecycle, state and scoped ViewModel | 84, 109, 114, 140, 158, 194, 200, 201, 210, 213, 215, 219 |
| `androidx.lifecycle.Lifecycle` | Multiplatform lifecycle, state and scoped ViewModel | 59, 75, 79, 103, 133, 138, 154, 183, 190, 236 |
| `androidx.lifecycle.LifecycleEventObserver` | Multiplatform lifecycle, state and scoped ViewModel | 59, 75, 79, 138, 154, 236 |
| `androidx.lifecycle.compose.LocalLifecycleOwner` | Multiplatform lifecycle, state and scoped ViewModel | 59, 75, 79, 103, 138, 154, 183, 190, 236 |
| `androidx.lifecycle.lifecycleScope` | Multiplatform lifecycle, state and scoped ViewModel | 2 |
| `androidx.lifecycle.repeatOnLifecycle` | Multiplatform lifecycle, state and scoped ViewModel | 59, 79, 103, 183, 190 |
| `androidx.lifecycle.viewModelScope` | Multiplatform lifecycle, state and scoped ViewModel | 84, 109, 114, 140, 158, 194, 200, 201, 210, 213, 215, 219 |
| `androidx.lifecycle.viewmodel.compose.viewModel` | Multiplatform lifecycle, state and scoped ViewModel | 83, 108, 112, 139, 154, 193, 199, 209, 211, 212, 214, 216, 217, 218 |
| `androidx.media3.common.C` | MediaEngine / libmpv, audio, display and download adapters | 88, 158, 162, 167, 169, 171, 172, 283, 284, 295, 296, 297 |
| `androidx.media3.common.Format` | MediaEngine / libmpv, audio, display and download adapters | 281 |
| `androidx.media3.common.MediaItem` | MediaEngine / libmpv, audio, display and download adapters | 75, 79, 158, 162 |
| `androidx.media3.common.MimeTypes` | MediaEngine / libmpv, audio, display and download adapters | 158, 166, 281 |
| `androidx.media3.common.PlaybackException` | MediaEngine / libmpv, audio, display and download adapters | 75, 79, 158 |
| `androidx.media3.common.PlaybackParameters` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.common.Player` | MediaEngine / libmpv, audio, display and download adapters | 75, 79, 158 |
| `androidx.media3.common.Timeline` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.common.TrackGroup` | MediaEngine / libmpv, audio, display and download adapters | 281 |
| `androidx.media3.common.TrackSelectionOverride` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.common.Tracks` | MediaEngine / libmpv, audio, display and download adapters | 158, 281 |
| `androidx.media3.common.VideoSize` | MediaEngine / libmpv, audio, display and download adapters | 75, 79 |
| `androidx.media3.common.audio.ChannelMixingAudioProcessor` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.common.audio.ChannelMixingMatrix` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.common.text.CueGroup` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.common.util.UnstableApi` | MediaEngine / libmpv, audio, display and download adapters | 75, 79, 88, 132, 144, 160, 161, 162, 164, 166, 167, 168, 169, 170, 171, 172, 173, 174, 283, 295, 296, 297, 298 |
| `androidx.media3.database.DatabaseProvider` | MediaEngine / libmpv, audio, display and download adapters | 43 |
| `androidx.media3.database.StandaloneDatabaseProvider` | MediaEngine / libmpv, audio, display and download adapters | 43, 164 |
| `androidx.media3.datasource.BaseDataSource` | MediaEngine / libmpv, audio, display and download adapters | 172, 283 |
| `androidx.media3.datasource.ByteArrayDataSource` | MediaEngine / libmpv, audio, display and download adapters | 283 |
| `androidx.media3.datasource.DataSource` | MediaEngine / libmpv, audio, display and download adapters | 43, 44, 88, 144, 160, 164, 172, 283, 291 |
| `androidx.media3.datasource.DataSpec` | MediaEngine / libmpv, audio, display and download adapters | 88, 144, 160, 172, 283, 291 |
| `androidx.media3.datasource.DefaultDataSource` | MediaEngine / libmpv, audio, display and download adapters | 43, 158, 162 |
| `androidx.media3.datasource.DefaultHttpDataSource` | MediaEngine / libmpv, audio, display and download adapters | 43, 88, 158 |
| `androidx.media3.datasource.HttpDataSource` | MediaEngine / libmpv, audio, display and download adapters | 283 |
| `androidx.media3.datasource.TransferListener` | MediaEngine / libmpv, audio, display and download adapters | 88, 144, 160 |
| `androidx.media3.datasource.cache.Cache` | MediaEngine / libmpv, audio, display and download adapters | 43 |
| `androidx.media3.datasource.cache.CacheDataSource` | MediaEngine / libmpv, audio, display and download adapters | 43, 164 |
| `androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor` | MediaEngine / libmpv, audio, display and download adapters | 164 |
| `androidx.media3.datasource.cache.NoOpCacheEvictor` | MediaEngine / libmpv, audio, display and download adapters | 43 |
| `androidx.media3.datasource.cache.SimpleCache` | MediaEngine / libmpv, audio, display and download adapters | 43, 164 |
| `androidx.media3.datasource.okhttp.OkHttpDataSource` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.exoplayer.DefaultLoadControl` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.exoplayer.DefaultRenderersFactory` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.exoplayer.ExoPlayer` | MediaEngine / libmpv, audio, display and download adapters | 75, 79, 158 |
| `androidx.media3.exoplayer.Renderer` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.exoplayer.SeekParameters` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.exoplayer.audio.AudioRendererEventListener` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.exoplayer.audio.AudioSink` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.exoplayer.audio.DefaultAudioSink` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.exoplayer.dash.DashMediaSource` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.exoplayer.dash.manifest.DashManifest` | MediaEngine / libmpv, audio, display and download adapters | 161 |
| `androidx.media3.exoplayer.dash.manifest.DashManifestParser` | MediaEngine / libmpv, audio, display and download adapters | 161 |
| `androidx.media3.exoplayer.hls.HlsManifest` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.exoplayer.hls.HlsMediaSource` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.exoplayer.mediacodec.MediaCodecInfo` | MediaEngine / libmpv, audio, display and download adapters | 166 |
| `androidx.media3.exoplayer.mediacodec.MediaCodecSelector` | MediaEngine / libmpv, audio, display and download adapters | 158, 166 |
| `androidx.media3.exoplayer.offline.DownloadManager` | MediaEngine / libmpv, audio, display and download adapters | 43 |
| `androidx.media3.exoplayer.offline.DownloadNotificationHelper` | MediaEngine / libmpv, audio, display and download adapters | 43 |
| `androidx.media3.exoplayer.source.DefaultMediaSourceFactory` | MediaEngine / libmpv, audio, display and download adapters | 75, 79, 158 |
| `androidx.media3.exoplayer.source.MediaSource` | MediaEngine / libmpv, audio, display and download adapters | 158, 162 |
| `androidx.media3.exoplayer.source.MergingMediaSource` | MediaEngine / libmpv, audio, display and download adapters | 75, 79 |
| `androidx.media3.exoplayer.source.ProgressiveMediaSource` | MediaEngine / libmpv, audio, display and download adapters | 158, 162 |
| `androidx.media3.exoplayer.trackselection.DefaultTrackSelector` | MediaEngine / libmpv, audio, display and download adapters | 158 |
| `androidx.media3.exoplayer.upstream.ParsingLoadable` | MediaEngine / libmpv, audio, display and download adapters | 161 |
| `androidx.media3.extractor.DefaultExtractorsFactory` | MediaEngine / libmpv, audio, display and download adapters | 158, 162, 169, 171 |
| `androidx.media3.extractor.Extractor` | MediaEngine / libmpv, audio, display and download adapters | 158, 162, 169, 171 |
| `androidx.media3.extractor.ExtractorInput` | MediaEngine / libmpv, audio, display and download adapters | 162, 169, 171 |
| `androidx.media3.extractor.ExtractorOutput` | MediaEngine / libmpv, audio, display and download adapters | 162, 169, 171 |
| `androidx.media3.extractor.ExtractorsFactory` | MediaEngine / libmpv, audio, display and download adapters | 158, 162, 169, 171 |
| `androidx.media3.extractor.PositionHolder` | MediaEngine / libmpv, audio, display and download adapters | 162, 169, 171 |
| `androidx.media3.extractor.SeekMap` | MediaEngine / libmpv, audio, display and download adapters | 162, 167, 169, 171, 284, 296, 297 |
| `androidx.media3.extractor.SeekPoint` | MediaEngine / libmpv, audio, display and download adapters | 162, 167, 169, 170, 171, 284, 296, 297 |
| `androidx.media3.extractor.TrackOutput` | MediaEngine / libmpv, audio, display and download adapters | 169, 171 |
| `androidx.media3.extractor.mkv.MatroskaExtractor` | MediaEngine / libmpv, audio, display and download adapters | 169, 171 |
| `androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory` | MediaEngine / libmpv, audio, display and download adapters | 158, 162, 169 |
| `androidx.media3.extractor.ts.TsExtractor` | MediaEngine / libmpv, audio, display and download adapters | 158, 162, 169 |
| `androidx.media3.ui.AspectRatioFrameLayout` | MediaEngine / libmpv, audio, display and download adapters | 154 |
| `androidx.media3.ui.PlayerView` | MediaEngine / libmpv, audio, display and download adapters | 154 |
| `androidx.navigation.NavController` | Compose Multiplatform Navigation and desktop deep link dispatch | 133 |
| `androidx.navigation.NavGraph.Companion.findStartDestination` | Compose Multiplatform Navigation and desktop deep link dispatch | 133 |
| `androidx.navigation.NavHostController` | Compose Multiplatform Navigation and desktop deep link dispatch | 133 |
| `androidx.navigation.NavOptionsBuilder` | Compose Multiplatform Navigation and desktop deep link dispatch | 133 |
| `androidx.navigation.NavType` | Compose Multiplatform Navigation and desktop deep link dispatch | 133 |
| `androidx.navigation.compose.*` | Compose Multiplatform Navigation and desktop deep link dispatch | 133 |
| `androidx.navigation.navArgument` | Compose Multiplatform Navigation and desktop deep link dispatch | 133 |
| `androidx.palette.graphics.Palette` | Compose Multiplatform / Skia, window, input and motion adapters | 193 |
| `androidx.room.Dao` | Room KMP + BundledSQLiteDriver and SQLiteConnection migrations | 12, 14, 16, 18 |
| `androidx.room.Database` | Room KMP + BundledSQLiteDriver and SQLiteConnection migrations | 10 |
| `androidx.room.Entity` | Room KMP + BundledSQLiteDriver and SQLiteConnection migrations | 13, 15, 17, 19 |
| `androidx.room.Index` | Room KMP + BundledSQLiteDriver and SQLiteConnection migrations | 15, 19 |
| `androidx.room.Insert` | Room KMP + BundledSQLiteDriver and SQLiteConnection migrations | 12, 14, 16, 18 |
| `androidx.room.OnConflictStrategy` | Room KMP + BundledSQLiteDriver and SQLiteConnection migrations | 12, 14, 16, 18 |
| `androidx.room.PrimaryKey` | Room KMP + BundledSQLiteDriver and SQLiteConnection migrations | 13, 15, 17 |
| `androidx.room.Query` | Room KMP + BundledSQLiteDriver and SQLiteConnection migrations | 12, 14, 16, 18 |
| `androidx.room.Room` | Room KMP + BundledSQLiteDriver and SQLiteConnection migrations | 10 |
| `androidx.room.RoomDatabase` | Room KMP + BundledSQLiteDriver and SQLiteConnection migrations | 10 |
| `androidx.room.migration.Migration` | Room KMP + BundledSQLiteDriver and SQLiteConnection migrations | 10 |
| `androidx.sqlite.db.SupportSQLiteDatabase` | Room KMP + BundledSQLiteDriver and SQLiteConnection migrations | 10 |
| `androidx.test.core.app.ApplicationProvider` | JVM integration tests and Compose desktop UI tests | 252, 254, 255, 257, 258, 260, 262, 268, 269, 270, 271, 277, 280, 288, 293, 300, 301, 303, 304 |
| `coil3.ImageLoader` | Coil multiplatform image loader / Skia images | 1 |
| `coil3.PlatformContext` | Coil multiplatform image loader / Skia images | 1 |
| `coil3.SingletonImageLoader` | Coil multiplatform image loader / Skia images | 1, 5, 219 |
| `coil3.compose.AsyncImage` | Coil multiplatform image loader / Skia images | 47, 53, 59, 83, 99, 103, 106, 120, 122, 123, 138, 139, 151, 154, 183, 193, 196, 204 |
| `coil3.disk.DiskCache` | Coil multiplatform image loader / Skia images | 1 |
| `coil3.imageLoader` | Coil multiplatform image loader / Skia images | 74, 109, 193, 194 |
| `coil3.memory.MemoryCache` | Coil multiplatform image loader / Skia images | 1 |
| `coil3.network.okhttp.OkHttpNetworkFetcherFactory` | Coil multiplatform image loader / Skia images | 1 |
| `coil3.request.ImageRequest` | Coil multiplatform image loader / Skia images | 47, 53, 59, 74, 83, 103, 106, 109, 138, 139, 183, 193, 194, 196, 204, 252 |
| `coil3.request.SuccessResult` | Coil multiplatform image loader / Skia images | 74, 193 |
| `coil3.request.allowHardware` | Coil multiplatform image loader / Skia images | 1, 74, 193, 252 |
| `coil3.request.bitmapConfig` | Coil multiplatform image loader / Skia images | 1, 74, 252 |
| `coil3.request.crossfade` | Coil multiplatform image loader / Skia images | 1, 47, 53, 59, 83, 106, 138, 139, 193, 196, 204 |
| `coil3.request.error` | Coil multiplatform image loader / Skia images | 139 |
| `coil3.request.fallback` | Coil multiplatform image loader / Skia images | 139 |
| `coil3.request.transformations` | Coil multiplatform image loader / Skia images | 53, 59, 83, 109 |
| `coil3.size.Size` | Coil multiplatform image loader / Skia images | 248 |
| `coil3.toBitmap` | Coil multiplatform image loader / Skia images | 74, 193 |
| `coil3.transform.Transformation` | Coil multiplatform image loader / Skia images | 248 |
| `com.dokar.quickjs.QuickJs` | Sandboxed QuickJS worker and host bridge | 332, 336, 338, 339, 340, 341, 343, 344 |
| `com.dokar.quickjs.binding.asyncFunction` | Sandboxed QuickJS worker and host bridge | 339, 341 |
| `com.dokar.quickjs.binding.define` | Sandboxed QuickJS worker and host bridge | 339 |
| `com.dokar.quickjs.binding.function` | Sandboxed QuickJS worker and host bridge | 336, 338, 339, 343 |
| `com.dokar.quickjs.quickJs` | Sandboxed QuickJS worker and host bridge | 332 |
| `com.euthopiar.R` | Compose resources and locale service | 23, 53, 54, 56, 59, 60, 63, 83, 86, 101, 104, 108, 112, 122, 124, 125, 134, 137, 139, 143, 151, 154, 156, 157, 193, 197, 199, 202, 203, 204, 205, 207, 209, 220, 225, 226, 243, 249 |
| `com.euthopiar.core.BuildConfig` | Desktop OS capabilities and runtime configuration | 7, 37, 101, 105, 106, 339, 369, 370, 372, 374, 376, 384 |
| `com.google.android.gms.auth.api.signin.GoogleSignIn` | System browser OAuth and Secret Service / DPAPI | 37 |
| `com.google.android.gms.auth.api.signin.GoogleSignInOptions` | System browser OAuth and Secret Service / DPAPI | 37 |
| `com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes` | System browser OAuth and Secret Service / DPAPI | 37 |
| `com.google.android.gms.common.ConnectionResult` | System browser OAuth and Secret Service / DPAPI | 37 |
| `com.google.android.gms.common.GoogleApiAvailability` | System browser OAuth and Secret Service / DPAPI | 37 |
| `com.google.android.gms.common.api.ApiException` | System browser OAuth and Secret Service / DPAPI | 37 |
| `com.google.android.gms.common.api.CommonStatusCodes` | System browser OAuth and Secret Service / DPAPI | 37 |
| `com.google.android.libraries.identity.googleid.GetGoogleIdOption` | System browser OAuth and Secret Service / DPAPI | 37 |
| `com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption` | System browser OAuth and Secret Service / DPAPI | 37 |
| `com.google.android.libraries.identity.googleid.GoogleIdTokenCredential` | System browser OAuth and Secret Service / DPAPI | 37 |
| `com.nuvio.engine.NuvioEngine` | Supervised native torrent worker | 360 |
| `com.nuvio.engine.NuvioEngineConfig` | Supervised native torrent worker | 360 |
| `com.nuvio.engine.NuvioEventType` | Supervised native torrent worker | 360 |
| `com.nuvio.engine.NuvioStream` | Supervised native torrent worker | 360 |
| `com.nuvio.engine.NuvioTorrentFile` | Supervised native torrent worker | 360, 402 |
| `com.nuvio.engine.NuvioTorrentProfile` | Supervised native torrent worker | 360 |
| `com.nuvio.engine.NuvioUploadMode` | Supervised native torrent worker | 360 |
| `dev.chrisbanes.haze.HazeArea` | Compose Multiplatform / Skia, window, input and motion adapters | 231 |
| `dev.chrisbanes.haze.HazeState` | Compose Multiplatform / Skia, window, input and motion adapters | 49, 54, 57, 58, 59, 60, 62, 65, 66, 70, 73, 77, 78, 83, 85, 87, 98, 99, 100, 101, 102, 105, 107, 112, 115, 117, 118, 122, 123, 124, 125, 126, 129, 132, 134, 136, 137, 139, 157, 179, 180, 182, 184, 188, 189, 192, 196, 197, 199, 203, 205, 206, 209, 214, 220, 223, 231, 235, 250 |
| `dev.chrisbanes.haze.HazeTint` | Compose Multiplatform / Skia, window, input and motion adapters | 57, 59, 62, 65, 66, 70, 73, 83, 102, 129, 134, 136, 145, 197, 206, 220, 223, 231, 235, 237 |
| `dev.chrisbanes.haze.hazeEffect` | Compose Multiplatform / Skia, window, input and motion adapters | 57, 59, 62, 65, 66, 70, 73, 83, 102, 129, 134, 136, 145, 197, 206, 220, 223, 231, 235 |
| `dev.chrisbanes.haze.hazeSource` | Compose Multiplatform / Skia, window, input and motion adapters | 58, 59, 83, 108, 118, 123, 133, 139, 154, 185, 197, 199, 206, 217 |
| `dev.chrisbanes.haze.rememberHazeState` | Compose Multiplatform / Skia, window, input and motion adapters | 83, 108, 123, 133, 154, 185, 199, 206, 217 |
| `org.json.JSONArray` | JVM JSON implementation | 4, 40, 147, 219 |
| `org.json.JSONObject` | JVM JSON implementation | 4, 33, 40, 147, 219, 384 |
| `org.robolectric.Robolectric` | JVM integration tests and Compose desktop UI tests | 258 |
| `org.robolectric.RobolectricTestRunner` | JVM integration tests and Compose desktop UI tests | 252, 254, 255, 256, 257, 258, 260, 262, 268, 269, 270, 271, 277, 280, 281, 283, 286, 288, 290, 291, 293, 296, 297, 298, 300, 301, 303, 304 |
| `org.robolectric.RuntimeEnvironment` | JVM integration tests and Compose desktop UI tests | 281, 297 |
| `org.robolectric.Shadows` | JVM integration tests and Compose desktop UI tests | 270 |
| `org.robolectric.annotation.Config` | JVM integration tests and Compose desktop UI tests | 252, 254, 255, 256, 257, 258, 260, 262, 268, 269, 270, 271, 277, 280, 281, 283, 286, 288, 290, 291, 293, 296, 297, 298, 300, 301, 303, 304 |
| `org.robolectric.shadows.ShadowLooper` | JVM integration tests and Compose desktop UI tests | 277 |
| `org.robolectric.shadows.ShadowNetworkCapabilities` | JVM integration tests and Compose desktop UI tests | 270 |

## Android test isolation finding

After extracting the service client adapters, a repeat of the Android suite exposed a timing-dependent failure in two existing AppLocaleManagerTest methods. Robolectric's ActivityThread had already been cleared when EuthopiarApp's process-lifetime maintenance coroutine reached AppCacheManager.kt at the externalCacheDirs lookup. The worker failed initializing AppOpsManager and a subsequent locale test saw NoClassDefFoundError. A previous complete app run passed. This concerns the Android test lifecycle. The locale suite now selects the Android framework Application class in its Robolectric configuration and verifies localized activity and application storage ownership directly. Production startup, Android cache policy and Android lifecycle code are unchanged.

## Android Wi-Fi preference test

The next Android run passed the locale tests but failed DownloadBatch1IntegrityTest.testDisablingWifiOnlyResumesWaitingDownloads. Its fixed 300 ms delay raced the Dispatchers.IO preference collector under parallel Android, R8 and desktop builds. The test now waits up to five seconds for the matching download's StateFlow update, requires exactly one matching item and retains the original assertion on its failure reason. A vanished item used to satisfy the nullable inequality. No production networking or download code changed.

## Playlist and sequential stream follow-up

Extracted the two serializable Android data classes in file 31 without altering fields, defaults, package, episode keys or annotations. Android still uses PlaylistRepository and its existing JSON file. The desktop core-sync target includes the same PlaylistModels.kt. Playlists.kt supplies local encrypted storage and serialized writes. Desktop has no playlist upload until the remote transaction contract is established.

The Android SequentialStreamManagerTest created real sessions against cdn.example.com. Construction starts network I/O immediately. The EOF test set a flag while DNS resolution could set streamError, which readAt correctly checks first. This caused UnknownHostException on the hosted runner (job 154653977632). Three session tests now use a real ephemeral loopback HTTP server. The EOF test waits for the downloader to consume an empty chunked response and verifies the unknown content length and immediate -1 result. No Android sequential playback implementation changed.

## Desktop profiles

Android ProfileManager uses SharedPreferences, Primary and Cinema as its initial profiles, the ProfileType roles and eight WebP avatars. Desktop reuses the ProfileType enum, existing avatars, mobile ID rules and v8 Room schema. It uses the credential vault for a profile directory, account settings, PIN verifiers and deletion IDs. Existing library paths continue to belong to default_user. Additional profile directories partition databases, downloads, playlists and caches. Desktop credentials and library records are local. No Supabase mapping has been added. The Android tracker reconciliation policy excludes Kids and Guest. The checkout has no general catalog-wide Kids rating rule. The new desktop rating allowlist is described in the desktop guide.

## Desktop DLNA

The Android player uses CastController.kt and CastPickerSheet.kt. DlnaDiscovery.kt replaces the WifiManager multicast lock with an IPv4 interface chooser and a short-lived MulticastSocket. Dlna.kt reuses TvHandoffSanitizer and StreamItem and implements the Android MediaRenderer and AVTransport search targets, DIDL-Lite, SetAVTransportURI, Play and Stop. Desktop adds Pause and Resume. CastControls.kt connects Details to these commands. The desktop controller limits description and control URLs to the responder, disables redirects and HTTP proxies and parses size-limited XML without DTDs. TV Companion uses a different protocol. DLNA does not provide Euthopiar pairing or configuration transfer.

## TV Companion transport and desktop receiver

Android files 38, 39, 221 and 244 provide the phone-side client, wire models, settings and remote. The desktop build already compiles TvCompanionProtocol.kt unchanged through core-network. Android SharedPreferences maps to per-profile vault entries. NsdManager, WifiManager and ConnectivityManager map to JmDNS and interface-bound multicast and UDP sockets. QR links retain the Android parser and use ZXing for local image decoding. OkHttp implements the client and Ktor CIO provides the opt-in desktop receiver. The remote maps commands to Compose navigation and the existing playback queue without operating the system keyboard.

Checked the linked TheARCreactorGUY/EuthopiarTV project for interoperability. TvMobileCompanionServer (blob d9c351a659c620dab5d030ac33771fead8592b5a), TvEcosystemModels (8cefa137599207fa783f944d2e536187fcd68736), TvLanDiscoveryResponder and TvNsdAdvertiser define the receiver side. The TV accepts bearer headers on the WebSocket as well as the legacy token query. Configuration may return HTTP 200 with ok=false. An accepted handoff means that the request was received, with playback resolved asynchronously. No changes to either Android application are needed.

## Desktop cache integration audit

The Android AppCacheManager owns the retention and emergency cleanup schedule. SmartCachePolicy defines shared budgets and subsystem caps. StreamingPlaybackCacheManager uses Media3 SimpleCache, and the HTTP and poster stores are owned by OkHttp and Coil. Android forbids file-level deletion in open journals. The desktop target compiles SmartCachePolicy unchanged.

At 8446840 the desktop DesktopCache scans only flat directories at unlock. Artwork persists posters. Transport uses no disk cache and Mpv uses its own in-memory buffering. The replacement uses isolated per-profile cache directories, atomic content files, authenticated encryption for metadata and video blocks, and a bounded local range reader for eligible direct media. Keep adaptive manifests and segments on the native decoder path. Changes stay in desktop adapters, without importing Media3, touching Android journals or scanning the downloads tree. Check actual storage cleanup against AppCacheManagerTest and the package tests.

## Embedded video focus audit

Playback starts from Player.kt in a SwingPanel and passes the native Canvas handle through Platform.mediaEngine. Linux uses PlaybackWorker with a separate JVM and socket. Windows embeds Mpv directly. In revision a49dc25, the decoder selection log did not identify the output driver. Under Xvfb, mpv 0.40.0 chose SDL after GPU initialization failed. XQueryTree showed a separate 640×360 media window beside Euthopiar, instead of a child of the 1240×744 Canvas. The separate window received Space and Escape even though mpv's keyboard bindings were disabled. Constrain the Linux worker to embeddable output drivers and assert actual keyboard pause and cleanup in the package checks.

## Linux native bridge on a non-executable cache

The desktop JNA 5.18.1 dependency bridges getComponentID and libmpv. It uses XDG_CACHE_HOME/JNA/temp to extract libjnidispatch.so by default. Under the Debian container's noexec /dev/shm, SQLite opened and cache maintenance succeeded but the first AWT handle lookup threw UnsatisfiedLinkError before a media request. A direct run of com.sun.jna.Native with jna.debug_load.jna confirmed the attempted mapping in the cache. Linux packaging must place the target-specific dispatch library beside the launcher resources, verify its ELF flags and use the installed copy for both the app and its worker. Android JNI and Windows DLL loading are independent.

## Windows adaptive playback coverage

The original desktop stress entry point generated MPEG-TS HLS and fragmented MP4 DASH inputs only on Linux. In the Windows job, windows_runtime.py provided a synthetic YUV4MPEG2 file, but AdaptiveStreamTest never received EUTHOPIAR_TEST_SEGMENTS. Use the same synthetic FFmpeg generator for both platforms, transport only the generated segments between CI jobs, and preserve the separate Windows native ABI and uncompressed playback checks. No media belongs in the repository or packages.

## Linux subtitle font fallback

Compose uses Skia and can draw the system color emoji font. Linux libmpv and libass use Fontconfig in the separate PlaybackWorker instead. A multilingual sample rendered U+1F680 correctly in Compose but as a missing glyph for SRT, ASS and WebVTT under Debian 13. mpv's sub=trace output showed no usable fallback even with Noto Color Emoji installed. Provide an unmodified SIL OFL outline font and select it only in the worker process. Preserve the caller's custom Fontconfig configuration, system settings and Android/Windows font loaders.

## Windows system media controls at e3c74e5

The Android manifest and Kotlin sources have no MediaSession or media button receiver to port. Android volume gestures in `app/src/main/java/com/euthopiar/ui/player/PlayerGestures.kt` use AudioManager directly. Keep Android and its Media3 bindings unchanged.

On desktop, `Player.kt` already obtains the AWT video canvas handle, feeds `PlaybackState` through `SystemMedia` and consumes bounded `PlayerCommand` messages. `Platform.integration` opens `LinuxMedia` on Linux and only `WindowsInhibitor` on Windows. Add a Windows SDK C++/WinRT adapter for ISystemMediaTransportControlsInterop on the canvas's top-level HWND, on the existing media-controls thread. Bind title, transport buttons, rate and timeline to that session. Pass only display metadata to Windows. Preserve sleep inhibition if the media service is unavailable. Package the bridge for x64 and ARM64 with the matching app and check its PE imports. No new Android imports, protocol changes or credentials are required.

## Desktop caption style audit at 2102f6d

Android `ui/player/subtitles/SubtitleStyleModels.kt`, `SubtitlePreset.kt`, `StyledCaptionView.kt` and `ui/theme/SubtitleColors.kt` contain reusable Compose code. The preview uses AppFontFamily (already shared), LocalReduceMotion and Motion.EaseOutQuint. Android Motion.kt depends on SystemClock and Android gestures. Supply the preview's two motion tokens in desktopMain. Preserve Android PreferencesRepository, PlaybackSettingsPage and PlayerSidePanel unchanged.

Desktop `Player.kt` accepts the first external URL and cycles tracks with libmpv. `Mpv.kt` handles subtitle delay. The settings vault has no styling entry at this revision. Add optional, profile-scoped styling with the same preset and placement IDs, translate to typed, bounded libmpv properties on the playback thread and propagate through both BufferedEngine and the Linux worker. The desktop media worker's private socket is independent of the TV, sync and addon protocols. Keep authored ASS styling until explicitly overridden. Native libass cannot reproduce the Compose glass blur, rounded pills or cue animations exactly.
