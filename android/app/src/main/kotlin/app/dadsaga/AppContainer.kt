package app.dadsaga

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.dadsaga.application.CaptureMomentUseCase
import app.dadsaga.application.CompleteQuestUseCase
import app.dadsaga.application.ContentRepository
import app.dadsaga.application.DefaultAnswerSagaOfferUseCase
import app.dadsaga.application.DefaultBringBackChildUseCase
import app.dadsaga.application.DefaultCaptureMomentUseCase
import app.dadsaga.application.DefaultChooseSagaFilmPhotosUseCase
import app.dadsaga.application.DefaultCompleteQuestUseCase
import app.dadsaga.application.DefaultDefeatBossUseCase
import app.dadsaga.application.DefaultDeleteChildForGoodUseCase
import app.dadsaga.application.DefaultDeleteEventUseCase
import app.dadsaga.application.DefaultFindPhotoSubjectUseCase
import app.dadsaga.application.DefaultGetHeroChoiceUseCase
import app.dadsaga.application.DefaultGetHomeOverviewUseCase
import app.dadsaga.application.DefaultGetPhotoUseCase
import app.dadsaga.application.DefaultGetPreferencesUseCase
import app.dadsaga.application.DefaultGetProfileUseCase
import app.dadsaga.application.DefaultGetSagaFilmUseCase
import app.dadsaga.application.DefaultGetTimelineUseCase
import app.dadsaga.application.DefaultGetWardrobeUseCase
import app.dadsaga.application.DefaultGetWeeklyHighlightsUseCase
import app.dadsaga.application.DefaultGetWeeklyReminderUseCase
import app.dadsaga.application.DefaultLoadContentCatalogUseCase
import app.dadsaga.application.DefaultLoadPhotosUseCase
import app.dadsaga.application.DefaultMakeSagaCopyUseCase
import app.dadsaga.application.DefaultMarkTitleSeenUseCase
import app.dadsaga.application.DefaultRenewWeeklyRemindersUseCase
import app.dadsaga.application.DefaultRestoreSagaUseCase
import app.dadsaga.application.DefaultSavePreferencesUseCase
import app.dadsaga.application.DefaultSaveProfileUseCase
import app.dadsaga.application.DefaultScheduleWeeklyRemindersUseCase
import app.dadsaga.application.DefaultSetOutfitChoiceUseCase
import app.dadsaga.application.DefaultSetSagaFilmDatesUseCase
import app.dadsaga.application.DefaultSetSagaFilmMusicUseCase
import app.dadsaga.application.DefaultStartOverUseCase
import app.dadsaga.application.DefaultSweepOrphanPhotosUseCase
import app.dadsaga.application.DefaultUndoRecordUseCase
import app.dadsaga.application.DefaultUpdateFamilyUseCase
import app.dadsaga.application.DefaultUpdateHeroUseCase
import app.dadsaga.application.DefaultUpdateJournalUseCase
import app.dadsaga.application.DefaultUpdateMomentUseCase
import app.dadsaga.application.DefaultUpdateWeeklyReminderUseCase
import app.dadsaga.application.DefeatBossUseCase
import app.dadsaga.application.DeleteEventUseCase
import app.dadsaga.application.GetHomeOverviewUseCase
import app.dadsaga.application.GetPhotoUseCase
import app.dadsaga.application.GetWeeklyHighlightsUseCase
import app.dadsaga.application.IncomingPhotoFiles
import app.dadsaga.application.LoadPhotosUseCase
import app.dadsaga.application.MakeSagaCopyUseCase
import app.dadsaga.application.NotificationScheduler
import app.dadsaga.application.PhotoAnalyzer
import app.dadsaga.application.PreferencesRepository
import app.dadsaga.application.ReminderSettingsRepository
import app.dadsaga.application.RenewWeeklyRemindersUseCase
import app.dadsaga.application.RestoreSagaUseCase
import app.dadsaga.application.SagaCopyFiles
import app.dadsaga.application.SagaFilmChoicesRepository
import app.dadsaga.application.SagaOfferRepository
import app.dadsaga.application.SaveProfileUseCase
import app.dadsaga.application.ScheduleWeeklyRemindersUseCase
import app.dadsaga.application.SoundtrackRepository
import app.dadsaga.application.UpdateFamilyUseCase
import app.dadsaga.application.UpdateMomentUseCase
import app.dadsaga.data.BundledContentRepository
import app.dadsaga.data.BundledSoundtrackRepository
import app.dadsaga.data.incoming.CachedIncomingPhotoFiles
import app.dadsaga.data.persistence.FilePhotoStore
import app.dadsaga.data.persistence.LocalStore
import app.dadsaga.data.photoanalysis.FaceDetectorPhotoAnalyzer
import app.dadsaga.data.reminder.AlarmNotificationScheduler
import app.dadsaga.data.reminder.AndroidAlarmPort
import app.dadsaga.data.reminder.DataStoreReminderSettingsRepository
import app.dadsaga.data.reminder.ReminderDataStore
import app.dadsaga.data.reminder.ReminderNotifier
import app.dadsaga.data.reminder.SystemUserCalendar
import app.dadsaga.data.sagacopy.ZipSagaCopyFiles
import app.dadsaga.data.settings.DataStorePreferencesRepository
import app.dadsaga.data.settings.DataStoreSagaFilmChoicesRepository
import app.dadsaga.data.settings.DataStoreSagaOfferRepository
import app.dadsaga.domain.WeeklyQuest
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.datatransfer.DataExportViewModel
import app.dadsaga.presentation.datatransfer.DataImportViewModel
import app.dadsaga.presentation.family.FamilyViewModel
import app.dadsaga.presentation.film.SagaFilmRendering
import app.dadsaga.presentation.film.SagaFilmSheetHost
import app.dadsaga.presentation.film.SagaFilmUseCases
import app.dadsaga.presentation.film.SagaFilmViewModel
import app.dadsaga.presentation.film.platform.MediaPlayerMusicPreviewer
import app.dadsaga.presentation.film.platform.MediaStoreFilmSaver
import app.dadsaga.presentation.film.platform.SystemAudioFocus
import app.dadsaga.presentation.film.rendering.SagaFilmRenderer
import app.dadsaga.presentation.hero.HeroSettingsViewModel
import app.dadsaga.presentation.home.HomeUseCases
import app.dadsaga.presentation.home.HomeViewModel
import app.dadsaga.presentation.home.UndoOfferTime
import app.dadsaga.presentation.map.MapUseCases
import app.dadsaga.presentation.map.MapViewModel
import app.dadsaga.presentation.onboarding.OnboardingViewModel
import app.dadsaga.presentation.reminder.ReminderSettingsViewModel
import app.dadsaga.presentation.reminder.ReminderUseCases
import app.dadsaga.presentation.reminder.WeeklyReminderText
import app.dadsaga.presentation.root.RootLinks
import app.dadsaga.presentation.root.RootViewModel
import app.dadsaga.presentation.settings.AppInfo
import app.dadsaga.presentation.settings.LocaleManagerLanguage
import app.dadsaga.presentation.settings.SettingsPages
import app.dadsaga.presentation.settings.SettingsRoot
import app.dadsaga.presentation.settings.SettingsUseCases
import app.dadsaga.presentation.settings.SettingsViewModel
import app.dadsaga.presentation.shared.HomeChoice
import app.dadsaga.presentation.shared.PreferencesChoice
import app.dadsaga.presentation.shared.UnsavedWork
import app.dadsaga.presentation.timeline.TimelineUseCases
import app.dadsaga.presentation.timeline.TimelineViewModel
import app.dadsaga.presentation.wardrobe.WardrobeViewModel
import app.dadsaga.presentation.widgetsettings.WidgetSettingsViewModel
import app.dadsaga.widget.HomeWidgetPresenter
import app.dadsaga.widget.HomeWidgetSource
import app.dadsaga.widget.WidgetChoice
import app.dadsaga.widget.WidgetDependencies
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean
import app.dadsaga.presentation.R as PresentationR

/**
 * The composition root (ADR-0007, ADR-0084 §2, ADR-0096 §7): plain constructor injection, one per process, held by
 * [DadSagaApplication]. Each part is built on first use, and once. A use case is built where it is used, behind a
 * getter, unless it keeps turns across calls (`restoreSaga`), which is one instance. The preferences'
 * DataStore comes with its first reader.
 */
internal class AppContainer(
    context: Context,
) {
    private val context = context.applicationContext

    /** The saga's store, opened on first use (ADR-0088 §4). */
    private val store: LocalStore by lazy { LocalStore.at(this.context.getDatabasePath(LocalStore.FILE_NAME)) }

    private val photos: FilePhotoStore by lazy { FilePhotoStore.moments(this.context.filesDir) }

    /** The bundled catalog, loaded once (ADR-0096 §1). */
    val content: ContentRepository by lazy { BundledContentRepository() }

    private val copyFiles: SagaCopyFiles by lazy {
        ZipSagaCopyFiles.inCache(
            this.context.cacheDir,
            this.context.contentResolver,
            "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        )
    }

    /** The photos the dad picks or takes, as draft copies; the camera app's shots get our provider's Uri (ADR-0103). */
    internal val incomingPhotos: IncomingPhotoFiles by lazy {
        CachedIncomingPhotoFiles.inCache(this.context.cacheDir, this.context.contentResolver) { file ->
            FileProvider
                .getUriForFile(this.context, SharedFileProvider.authority(this.context.packageName), file)
                .toString()
        }
    }

    /**
     * The start-up's clean-ups and the reminder's changes: they outlive any screen, and a failure in one never stops
     * the app.
     */
    private val startScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val started = AtomicBoolean(false)

    /** The dad's look and haptics, one DataStore for the process (ADR-0089 §7), opened with its first read. */
    private val preferences: PreferencesRepository by lazy {
        DataStorePreferencesRepository.inFiles(this.context.filesDir)
    }

    /** The answers to home's film offers, one DataStore for the process (ADR-0037 §5). */
    private val filmAnswers: SagaOfferRepository by lazy { DataStoreSagaOfferRepository.inFiles(this.context.filesDir) }

    /** The film's bundled tracks and their credits (ADR-0121 §4), read by the film's use cases. */
    internal val soundtracks: SoundtrackRepository by lazy { BundledSoundtrackRepository(this.context.assets) }

    /** A track as the film's writer reads it (ADR-0121 §4). */
    private val bundledMusic: BundledMusic by lazy { BundledMusic(this.context.assets) }

    /** The platform's face detector, for the film's camera (ADR-0121 §1). */
    private val photoAnalyzer: PhotoAnalyzer by lazy { FaceDetectorPhotoAnalyzer() }

    /**
     * The film's renderer (ADR-0122 §7): the cards drawn, the photos read and looked at one clip ahead, the chosen
     * track under them. The film sheet makes films with it.
     */
    internal val sagaFilmRenderer: SagaFilmRendering by lazy {
        SagaFilmRenderer(this.context, getPhoto, DefaultFindPhotoSubjectUseCase(photoAnalyzer), bundledMusic::source)
    }

    /** What the film sheet remembers, its dates and its track, one DataStore for the process (ADR-0041, ADR-0046). */
    private val filmChoices: SagaFilmChoicesRepository by lazy {
        DataStoreSagaFilmChoicesRepository.inFiles(this.context.filesDir)
    }

    private val sagaFilmUseCases: SagaFilmUseCases
        get() =
            SagaFilmUseCases(
                getFilm =
                    DefaultGetSagaFilmUseCase(
                        content,
                        store.profiles,
                        store.progress,
                        store.outfit,
                        store.standing,
                        soundtracks,
                        filmChoices,
                    ),
                setDates = DefaultSetSagaFilmDatesUseCase(filmChoices),
                setMusic = DefaultSetSagaFilmMusicUseCase(filmChoices),
                choosePhotos = DefaultChooseSagaFilmPhotosUseCase(photos),
            )

    /** A made film's Uri through the app's own provider, for the share sheet (ADR-0123 §5). */
    internal val sagaFilmUri: (File) -> Uri = { film ->
        FileProvider.getUriForFile(this.context, SharedFileProvider.authority(this.context.packageName), film)
    }

    /**
     * The film sheet, one per process (ADR-0123 §1): home's offer and the timeline open it, the root draws it, a link,
     * a start over or an import closes it, and the app leaving the screen stops its film.
     */
    val sagaFilmSheetHost: SagaFilmSheetHost by lazy {
        SagaFilmSheetHost(
            makeViewModel = { request ->
                SagaFilmViewModel(
                    request,
                    sagaFilmUseCases,
                    sagaFilmRenderer,
                    MediaPlayerMusicPreviewer(bundledMusic::source, SystemAudioFocus(this.context)),
                    MediaStoreFilmSaver(this.context.contentResolver),
                )
            },
            filmUri = sagaFilmUri,
        )
    }

    /**
     * The root (ADR-0096 §3, ADR-0109 §3): it reads the preferences, then the profile. When the saga is gone, by a
     * start over or an import, home's choice of child and world goes with it (ADR-0106 §8).
     */
    val rootViewModelFactory: ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                RootViewModel(
                    DefaultGetProfileUseCase(store.profiles),
                    logUnavailable = ::logUnavailable,
                    getPreferences = DefaultGetPreferencesUseCase(preferences),
                    onSagaGone = {
                        homeChoice.reset()
                        sagaFilmSheetHost.close()
                    },
                    onLinkOpening = { sagaFilmSheetHost.close() },
                )
            }
        }

    /** What Settings shows and links to (ADR-0109 §6), from the build's values. */
    private val appInfo: AppInfo by lazy {
        AppInfo.of(
            version = BuildConfig.VERSION_NAME,
            build = BuildConfig.VERSION_CODE.toString(),
            androidRelease = Build.VERSION.RELEASE,
            feedbackAddress = BuildConfig.FEEDBACK_ADDRESS,
            privacyPolicyEnglish = BuildConfig.PRIVACY_POLICY_URL_EN,
            privacyPolicyGreek = BuildConfig.PRIVACY_POLICY_URL_EL,
            packageName = BuildConfig.APPLICATION_ID,
        )
    }

    /** The weekly reminder's own file, one DataStore for the process (ADR-0111 §5), opened with its first read. */
    private val reminderStore: ReminderDataStore by lazy { ReminderDataStore.inFiles(this.context.filesDir) }

    private val reminderSettings: ReminderSettingsRepository by lazy {
        DataStoreReminderSettingsRepository(reminderStore)
    }

    /**
     * Shows a due note. It opens nothing of the saga, so a process started for a note reads no database
     * (ADR-0111 §6). A tap opens the app on whatever it showed (ADR-0111 §9).
     */
    internal val reminderNotifier: ReminderNotifier by lazy {
        ReminderNotifier(
            this.context,
            channelName = { Strings.thisWeeksQuest.resolve(this.context.resourcesInAppLanguage()) },
            smallIcon = PresentationR.drawable.symbol_notifications,
            linkIntent = { MainActivity.linkIntent(this.context, it) },
        )
    }

    private val notificationScheduler: NotificationScheduler by lazy {
        AlarmNotificationScheduler(
            reminderStore,
            AndroidAlarmPort(this.context, ComponentName(this.context, ReminderReceiver::class.java)),
            reminderNotifier,
        )
    }

    private val phoneCalendar: SystemUserCalendar by lazy { SystemUserCalendar(this.context) }

    /** The weekly note's quest, and the widget's, with the latest moment (ADR-0023). */
    private val getWeeklyHighlights: GetWeeklyHighlightsUseCase
        get() =
            DefaultGetWeeklyHighlightsUseCase(content, store.profiles, store.progress, photos, phoneCalendar::current)

    /** The one reschedule (ADR-0111 §6): its `Mutex` orders every run of the process. */
    private val scheduleReminders: ScheduleWeeklyRemindersUseCase by lazy {
        DefaultScheduleWeeklyRemindersUseCase(
            reminderSettings,
            notificationScheduler,
            store.profiles,
            getWeeklyHighlights,
            WeeklyReminderText { this.context.resourcesInAppLanguage() },
            phoneCalendar::current,
        )
    }

    /** The notes follow the family: start over, a restore, a child removed or deleted for good. */
    private val renewReminders: RenewWeeklyRemindersUseCase
        get() = DefaultRenewWeeklyRemindersUseCase(scheduleReminders, notificationScheduler)

    /**
     * What Settings' page and home's offer do with the reminder. One instance for the process: the dad's changes and
     * his answer to the system's dialog take turns, and each outlives the screen that asked for it (ADR-0111 §4).
     */
    private val reminder: ReminderUseCases by lazy {
        ReminderUseCases(
            DefaultGetWeeklyReminderUseCase(reminderSettings, notificationScheduler),
            DefaultUpdateWeeklyReminderUseCase(reminderSettings, notificationScheduler, scheduleReminders),
            scheduleReminders,
            startScope,
        )
    }

    /**
     * The app left the foreground (ADR-0024 §2, ADR-0111 §6): the notes are written again, so a quest done this week
     * drops its note, an Undo brings it back, and the text is in the language the app speaks now. So are the widgets
     * (ADR-0023 §4, ADR-0114 §8).
     */
    private fun onLeftForeground() {
        // As iOS's, the film being made stops (ADR-0084 §7, ADR-0123 §8). On the main thread, as the sheet is.
        sagaFilmSheetHost.appWentToBackground()
        startScope.launch { logged("scheduling the weekly notes") { scheduleReminders.execute(Instant.now()) } }
        startScope.launch { refreshWidgets() }
    }

    /** The widget's alarms, set by its loads and cancelled with the last widget (ADR-0114 §8). */
    val widgetAlarms: WidgetAlarms by lazy { WidgetAlarms(this.context) }

    /** Raised at every refresh: a widget whose Glance session still runs loads again (ADR-0114 §7). */
    private val widgetRefreshes = MutableStateFlow(0L)

    /** What the home-screen widget reads, opens and tells (ADR-0114 §5). */
    val widgetDependencies: WidgetDependencies by lazy {
        WidgetDependencies(
            HomeWidgetSource(getWeeklyHighlights, HomeWidgetPresenter()),
            widgetRefreshes,
            intent = { context, link ->
                if (link == null) MainActivity.iconIntent(context) else MainActivity.linkIntent(context, link.url)
            },
            onLoaded = { retryAt ->
                widgetAlarms.set(WeeklyQuest.week(Instant.now(), phoneCalendar.current()).end, retryAt)
            },
        )
    }

    /** The widgets on the home screen, by the system's ids. */
    fun placedWidgets(): IntArray =
        AppWidgetManager
            .getInstance(context)
            .getAppWidgetIds(ComponentName(context, HomeWidgetReceiver::class.java))

    /** Draws every widget again. With none placed it never touches Glance, which would write a file. */
    private suspend fun refreshWidgets() =
        logged("drawing the widgets again") {
            if (placedWidgets().isEmpty()) return@logged
            widgetRefreshes.update { it + 1 }
            homeWidget().updateAll(context)
        }

    /** [ReminderReceiver]'s run for a widget's alarm: the week changed, or a failed read is tried again. */
    fun refreshWidgets(pending: BroadcastReceiver.PendingResult) =
        finishing(pending, startScope.launch { refreshWidgets() })

    /** One widget's page (ADR-0114 §6), over the choice stored for [widgetID], which must be a placed widget's. */
    suspend fun widgetSettingsViewModelFactory(widgetID: Int): ViewModelProvider.Factory {
        val glanceID = GlanceAppWidgetManager(context).getGlanceIdBy(widgetID)
        val stored =
            try {
                WidgetChoice.of(getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceID))
            } catch (error: IOException) {
                // A damaged file opens the page as a widget never configured, instead of closing the app.
                Log.e(TAG, "The widget's choice wasn't read.", error)
                WidgetChoice()
            }
        return viewModelFactory {
            initializer {
                WidgetSettingsViewModel(
                    DefaultGetProfileUseCase(store.profiles),
                    stored.childID,
                    stored.showsPhoto,
                    store = { childID, showsPhoto ->
                        updateAppWidgetState(context, glanceID) { WidgetChoice(childID, showsPhoto).writeTo(it) }
                        homeWidget().update(context, glanceID)
                    },
                )
            }
        }
    }

    /** The dad's look, for a page outside the root. */
    suspend fun preferencesChoice(): PreferencesChoice =
        PreferencesChoice.of(DefaultGetPreferencesUseCase(preferences).execute())

    /**
     * [ReminderReceiver]'s run for a system broadcast (ADR-0111 §6, ADR-0114 §8): the notes set again, then the widgets
     * drawn again, whose load sets their own alarm, and [pending] finished once the run ends or after
     * [SYSTEM_RUN_LIMIT_MILLIS], whichever is first. A run that has its turn finishes on its own (ADR-0087 §4); the
     * broadcast only stops waiting for it. [renamesChannel] for a changed system language.
     */
    fun rescheduleAndRefresh(
        pending: BroadcastReceiver.PendingResult,
        renamesChannel: Boolean,
    ) = finishing(
        pending,
        startScope.launch {
            if (renamesChannel) logged("renaming the weekly channel") { reminderNotifier.renameChannel() }
            logged("setting the weekly notes again") { scheduleReminders.execute(Instant.now()) }
            refreshWidgets()
        },
    )

    /** Finishes [pending] when [run] ends or after [SYSTEM_RUN_LIMIT_MILLIS]; the run itself goes on. */
    private fun finishing(
        pending: BroadcastReceiver.PendingResult,
        run: Job,
    ) {
        startScope.launch {
            try {
                withTimeoutOrNull(SYSTEM_RUN_LIMIT_MILLIS) { run.join() }
            } finally {
                pending.finish()
            }
        }
    }

    /** Onboarding's save, and the debug build's sample family's. */
    val saveProfile: SaveProfileUseCase
        get() = DefaultSaveProfileUseCase(content, store.profiles)

    /**
     * Onboarding's view model (ADR-0097 §5), made in the root's onboarding session. [onFinished] is the root's
     * `onboardingFinished` and [onImported] its `sagaImported` (ADR-0109 §11): they hold the root, which outlives the
     * Activity, never the Activity.
     */
    fun onboardingViewModelFactory(
        onFinished: () -> Unit,
        onImported: () -> Unit,
    ): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                OnboardingViewModel(
                    DefaultLoadContentCatalogUseCase(content),
                    saveProfile,
                    onFinished,
                    makeImport = { scope -> dataImport(replacesSaga = false, onImported, scope) },
                )
            }
        }

    /**
     * The one restore (ADR-0109 §12): it keeps turns across calls, so a discard never takes photos from a restore under
     * way (ADR-0091 §5).
     */
    private val restoreSaga: RestoreSagaUseCase by lazy {
        DefaultRestoreSagaUseCase(store.wholeSaga, store.progress, photos, filmAnswers, copyFiles, renewReminders)
    }

    /** Making, saving and deleting the copies (ADR-0091, ADR-0109 §8). */
    private val makeSagaCopy: MakeSagaCopyUseCase
        get() = DefaultMakeSagaCopyUseCase(store.wholeSaga, filmAnswers, photos, copyFiles)

    /** Importing a copy, on Settings' page or in onboarding's sheet (ADR-0109 §8, §11). */
    private fun dataImport(
        replacesSaga: Boolean,
        onImported: () -> Unit,
        scope: CoroutineScope,
    ) = DataImportViewModel(
        restore = restoreSaga,
        replacesSaga = replacesSaga,
        onImported = onImported,
        discardCopies = makeSagaCopy::discardCopies,
        scope = scope,
    )

    /**
     * Which child and world home shows: the map chooses, home reads (ADR-0106 §2). One for the process, as the
     * container; a child who left falls back to the first, as the query says.
     */
    private val homeChoice = HomeChoice()

    /**
     * Home's view model (ADR-0098 §2), made in the root's tabs session. [shown] is the root's `shows(ADVENTURE)`: it
     * holds the root, which outlives the Activity, never the Activity. The Undo bar's time reads the phone's
     * accessibility settings at each offer (ADR-0100 §4), through the application's context.
     */
    fun homeViewModelFactory(
        shown: Flow<Boolean>,
        links: RootLinks,
    ): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                HomeViewModel(
                    HomeUseCases(
                        getHomeOverview,
                        completeQuest,
                        defeatBoss,
                        DefaultUndoRecordUseCase(content, store.profiles, store.progress, store.standing, photos),
                        DefaultMarkTitleSeenUseCase(store.standing),
                        loadPhotos,
                        getPhoto,
                        captureMoment,
                        updateMoment,
                        deleteEvent,
                        reminder,
                        DefaultAnswerSagaOfferUseCase(filmAnswers),
                    ),
                    shown,
                    homeChoice,
                    links,
                    openFilm = sagaFilmSheetHost,
                    undoTime = UndoOfferTime.reader(context),
                )
            }
        }

    /** The timeline's view model, reading again each time [shown] says its tab shows (ADR-0105 §3). */
    fun timelineViewModelFactory(
        shown: Flow<Boolean>,
        unsavedWork: UnsavedWork,
    ): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                TimelineViewModel(
                    TimelineUseCases(
                        DefaultGetProfileUseCase(store.profiles),
                        DefaultGetTimelineUseCase(content, store.wholeSaga),
                        getPhoto,
                        deleteEvent,
                        DefaultUpdateJournalUseCase(store.profiles, store.progress, photos),
                        updateMoment,
                        loadPhotos,
                    ),
                    shown,
                    unsavedWork,
                    openFilm = sagaFilmSheetHost,
                )
            }
        }

    /**
     * The map's view model, reading again each time [shown] says its tab shows; it shares home's choice (ADR-0106 §4).
     */
    fun mapViewModelFactory(shown: Flow<Boolean>): ViewModelProvider.Factory =
        viewModelFactory {
            initializer { MapViewModel(MapUseCases(getHomeOverview), shown, homeChoice) }
        }

    /** Settings' pages, each made when its row is tapped (ADR-0108 §7, ADR-0109 §8). */
    private val settingsPages: SettingsPages
        get() =
            SettingsPages(
                makeHero = { scope ->
                    HeroSettingsViewModel(
                        DefaultGetHeroChoiceUseCase(content, store.profiles),
                        DefaultUpdateHeroUseCase(content, store.profiles),
                        scope,
                    )
                },
                makeWardrobe = { scope ->
                    WardrobeViewModel(
                        DefaultGetWardrobeUseCase(
                            content,
                            store.profiles,
                            store.progress,
                            store.outfit,
                            store.standing,
                        ),
                        DefaultSetOutfitChoiceUseCase(
                            content,
                            store.profiles,
                            store.progress,
                            store.outfit,
                            store.standing,
                        ),
                        scope,
                    )
                },
                makeFamily = { scope, onClose ->
                    FamilyViewModel(
                        DefaultGetProfileUseCase(store.profiles),
                        updateFamily,
                        DefaultBringBackChildUseCase(store.profiles),
                        DefaultDeleteChildForGoodUseCase(
                            content,
                            store.profiles,
                            store.progress,
                            store.standing,
                            filmAnswers,
                            photos,
                            renewReminders,
                        ),
                        onClose,
                        scope = scope,
                    )
                },
                makeDataExport = { scope, onWorking, onImported ->
                    DataExportViewModel(
                        makeSagaCopy,
                        dataImport(replacesSaga = true, onImported, scope),
                        onWorking,
                        scope,
                    )
                },
                makeReminder = { scope -> ReminderSettingsViewModel(reminder, phoneCalendar::current, scope) },
            )

    /**
     * Settings' view model (ADR-0108 §7, ADR-0109): its pages, "Your hero", the wardrobe and "My family", each made
     * when its row is tapped; the preferences, the language, Start over. The wardrobe and the language read again each
     * time [shown] says the tab shows. [root] holds the root, which outlives the Activity, never the Activity.
     */
    fun settingsViewModelFactory(
        shown: Flow<Boolean>,
        root: SettingsRoot,
    ): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                SettingsViewModel(
                    settingsPages,
                    shown,
                    root,
                    SettingsUseCases(
                        savePreferences = DefaultSavePreferencesUseCase(preferences),
                        startOver =
                            DefaultStartOverUseCase(
                                store.wholeSaga,
                                photos,
                                reminderSettings,
                                filmAnswers,
                                renewReminders,
                                copyFiles,
                            ),
                    ),
                    LocaleManagerLanguage(context),
                    appInfo,
                )
            }
        }

    /** Saving "My family"'s edit (ADR-0108 §8), and the debug build's busy family's removed child. */
    val updateFamily: UpdateFamilyUseCase
        get() = DefaultUpdateFamilyUseCase(store.profiles, renewReminders)

    /** Deleting an entry, his title kept (ADR-0055 §3): a first's page on home, and any entry on the timeline. */
    val deleteEvent: DeleteEventUseCase
        get() = DefaultDeleteEventUseCase(content, store.profiles, store.progress, store.standing, photos)

    /** Home's one read, and the debug build's busy family's. */
    val getHomeOverview: GetHomeOverviewUseCase
        get() =
            DefaultGetHomeOverviewUseCase(
                content,
                store.profiles,
                store.progress,
                store.outfit,
                store.standing,
                filmAnswers,
            )

    /** Recording a quest done, for home's sheets and the debug build's busy family. */
    val completeQuest: CompleteQuestUseCase
        get() = DefaultCompleteQuestUseCase(content, store.progress, store.profiles, photos)

    /** Recording a boss got through, for home's sheets and the debug build's busy family. */
    val defeatBoss: DefeatBossUseCase
        get() = DefaultDefeatBossUseCase(content, store.progress, store.profiles, photos)

    /** Capturing a first, for home's moments and the debug build's busy family. */
    val captureMoment: CaptureMomentUseCase
        get() = DefaultCaptureMomentUseCase(content, store.progress, store.profiles, photos)

    /** A recorded first's date, note and photos, for home's moments (ADR-0104 §2). */
    val updateMoment: UpdateMomentUseCase
        get() = DefaultUpdateMomentUseCase(content, store.profiles, store.progress, photos)

    /** Bringing photos into an entry's form: home's sheets (ADR-0103 §9). */
    val loadPhotos: LoadPhotosUseCase
        get() = DefaultLoadPhotosUseCase(incomingPhotos)

    /** An entry's stored photo, as large as it is drawn: home's sheets and their viewer (ADR-0103 §9). */
    val getPhoto: GetPhotoUseCase
        get() = DefaultGetPhotoUseCase(photos)

    /**
     * Once per process, from `MainActivity` and never from the `Application` (ADR-0096 §7): deletes the copies left
     * from before (ADR-0091 §2) and the photos picked or taken that an earlier run left in the cache (ADR-0103 §3),
     * then sweeps the photos no entry points to (ADR-0048 §6), which deletes nothing when the store can't be read. Each
     * failure is logged and dropped. The films' leftovers join with the film. And it follows the app leaving the
     * foreground, which writes the weekly notes again (ADR-0111 §6). And it gives the widget picker its preview.
     */
    fun startOnce() {
        if (!started.compareAndSet(false, true)) return
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStop(owner: LifecycleOwner) = onLeftForeground()
            },
        )
        startScope.launch {
            logged("discarding the copies") {
                makeSagaCopy.discardCopies()
            }
            logged("discarding the photos left in the cache") { incomingPhotos.discardLeftovers() }
            // A film left by a process that ended while the sheet was open (ADR-0123 §7).
            logged("discarding the films") { sagaFilmRenderer.discardFilms() }
            logged("sweeping the orphan photos") {
                DefaultSweepOrphanPhotosUseCase(store.profiles, store.progress, photos).execute(Instant.now())
            }
            logged("publishing the widget's preview") { publishWidgetPreview() }
        }
    }

    /**
     * The widget picker's preview, from Android 15 (ADR-0114 §9): made-up content. Published at every start, so a
     * change of language reaches it; the system limits how often, and a refusal waits for the next start.
     */
    private suspend fun publishWidgetPreview() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        GlanceAppWidgetManager(context).setWidgetPreviews(HomeWidgetReceiver::class)
    }

    // A start-up clean-up that fails, whatever the reason, is tried again at the next start.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun logged(
        what: String,
        work: suspend () -> Unit,
    ) {
        try {
            work()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.e(TAG, "Failed $what.", error)
        }
    }

    /** The exception only, never the dad's data (ADR-0088 §4). */
    private fun logUnavailable(error: Throwable) {
        Log.e(TAG, "The saga's store didn't open.", error)
    }

    internal companion object {
        private const val TAG = "DadSaga"

        /** A system broadcast's run; `goAsync` allows about ten seconds (ADR-0111 §6). */
        const val SYSTEM_RUN_LIMIT_MILLIS = 8_000L
    }
}
