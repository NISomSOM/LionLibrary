package com.singam.lionlibrary.di

import com.singam.lionlibrary.data.intro.IntroMatchAnalyzer
import com.singam.lionlibrary.data.intro.IntroMatchCache
import com.singam.lionlibrary.data.intro.IntroMatchScheduler
import com.singam.lionlibrary.data.local.preferences.PreferencesManager
import com.singam.lionlibrary.data.player.AndroidLaunchPlayerUseCase
import com.singam.lionlibrary.data.remote.GitHubAvatarCache
import com.singam.lionlibrary.data.remote.ImdbIdDataSource
import com.singam.lionlibrary.data.remote.ProviderRequestGate
import com.singam.lionlibrary.data.remote.RetrofitSkipDbDataSource
import com.singam.lionlibrary.data.remote.RetrofitTheIntroDbDataSource
import com.singam.lionlibrary.data.remote.SkipDbDataSource
import com.singam.lionlibrary.data.remote.TheIntroDbDataSource
import com.singam.lionlibrary.data.remote.TmdbImdbIdDataSource
import com.singam.lionlibrary.data.repository.DataStoreSettingsRepository
import com.singam.lionlibrary.data.repository.DataStoreTrackPreferenceRepository
import com.singam.lionlibrary.data.repository.OnlineSkipSegmentRepository
import com.singam.lionlibrary.data.repository.RoomMediaRepository
import com.singam.lionlibrary.data.repository.RoomPlaybackRepository
import com.singam.lionlibrary.data.repository.RoomTitleMetadataRefresh
import com.singam.lionlibrary.data.repository.RoomWatchProgressRepository
import com.singam.lionlibrary.data.repository.SafMediaDeletionRepository
import com.singam.lionlibrary.data.repository.SubDlSubtitleRepository
import com.singam.lionlibrary.data.repository.TmdbMetadataRepository
import com.singam.lionlibrary.data.repository.TmdbTitleCreditsRepository
import com.singam.lionlibrary.data.repository.WebLetterboxdRepository
import com.singam.lionlibrary.data.repository.WebTitleRatingLinks
import com.singam.lionlibrary.data.scanner.AndroidMediaScanner
import com.singam.lionlibrary.data.scanner.AndroidScanCoordinator
import com.singam.lionlibrary.data.scanner.FileNameParser
import com.singam.lionlibrary.data.scanner.FolderScanner
import com.singam.lionlibrary.data.scanner.ImageCacheManager
import com.singam.lionlibrary.data.scanner.SafFolderLister
import com.singam.lionlibrary.data.storage.*
import com.singam.lionlibrary.domain.repository.ArtworkRepository
import com.singam.lionlibrary.domain.repository.FolderAccessRepository
import com.singam.lionlibrary.domain.repository.LetterboxdRepository
import com.singam.lionlibrary.domain.repository.MediaDeletionRepository
import com.singam.lionlibrary.domain.repository.MediaRepository
import com.singam.lionlibrary.domain.repository.MetadataRepository
import com.singam.lionlibrary.domain.repository.OnlineSubtitleRepository
import com.singam.lionlibrary.domain.repository.PlaybackRepository
import com.singam.lionlibrary.domain.repository.SettingsRepository
import com.singam.lionlibrary.domain.repository.SkipSegmentRepository
import com.singam.lionlibrary.domain.repository.TitleMetadataRefresh
import com.singam.lionlibrary.domain.repository.TitleRatingLinks
import com.singam.lionlibrary.domain.repository.TrackPreferenceRepository
import com.singam.lionlibrary.domain.repository.WatchProgressRepository
import com.singam.lionlibrary.domain.usecase.IntroMatchPlaybackGate
import com.singam.lionlibrary.domain.usecase.LaunchPlayerUseCase
import com.singam.lionlibrary.domain.usecase.ScanCoordinator
import com.singam.lionlibrary.domain.usecase.ScanLibraryUseCase
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val dataModule = module {
    singleOf(::LibraryMutationGate)
    single { SafLibraryDocuments(androidContext()) } bind LibraryDocuments::class
    single { SubtitleSidecars(androidContext(), get(), get()) }
    single<OnlineSubtitleRepository> { SubDlSubtitleRepository(androidContext(), get(), get()) }
    single { SafFolderAccessRepository(androidContext()) } bind FolderAccessRepository::class
    singleOf(::LibraryReconciler)
    singleOf(::SafMediaDeletionRepository) bind MediaDeletionRepository::class
    single { PreferencesManager(androidContext()) }

    singleOf(::FileNameParser)

    single { SafFolderLister(androidContext()) }
    single { FolderScanner(get(), get()) }

    single { GitHubAvatarCache(androidContext().noBackupFilesDir, get()) }
    single { ImageCacheManager(androidContext(), get()) } bind ArtworkRepository::class

    single {
        TmdbMetadataRepository(
            get(),
            get(),
            get(),
            get(),
        )
    } bind MetadataRepository::class

    singleOf(::TmdbTitleCreditsRepository)
    single {
        RoomTitleMetadataRefresh(androidContext(), get(), get(), get())
    } bind TitleMetadataRefresh::class

    single { IntroMatchCache(androidContext()) }
    single { IntroMatchAnalyzer(androidContext(), get(), get(), get(), get()) }
    single { IntroMatchScheduler(androidContext(), get()) }
    singleOf(::IntroMatchPlaybackGate)
    singleOf(::RoomPlaybackRepository) bind PlaybackRepository::class
    singleOf(::RoomMediaRepository) bind MediaRepository::class

    singleOf(::RoomWatchProgressRepository) bind WatchProgressRepository::class

    singleOf(::DataStoreSettingsRepository) bind SettingsRepository::class
    single {
        DataStoreTrackPreferenceRepository(androidContext())
    } bind TrackPreferenceRepository::class

    single {
        AndroidMediaScanner(
            androidContext(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
            get(),
        )
    } bind ScanLibraryUseCase::class

    single {
        val scheduler = get<IntroMatchScheduler>()
        AndroidScanCoordinator(androidContext(), get(), get(), get(), scheduler::afterScan)
    } bind ScanCoordinator::class

    single { AndroidLaunchPlayerUseCase() } bind LaunchPlayerUseCase::class

    single { WebLetterboxdRepository(get(), get()) } bind LetterboxdRepository::class
    singleOf(::WebTitleRatingLinks) bind TitleRatingLinks::class

    // Providers are app-wide so their request spacing and 429 cooldowns span players.
    single { RetrofitTheIntroDbDataSource(get(), ProviderRequestGate(minIntervalMs = 350)) } bind
        TheIntroDbDataSource::class
    single { RetrofitSkipDbDataSource(get(), ProviderRequestGate(minIntervalMs = 500)) } bind
        SkipDbDataSource::class
    singleOf(::TmdbImdbIdDataSource) bind ImdbIdDataSource::class
    // One per player: its memory cache is the player session's cache.
    factoryOf(::OnlineSkipSegmentRepository) bind SkipSegmentRepository::class
}
