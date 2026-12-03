import Application
import Data
import Domain
import Foundation
import Presentation
import SagaMusic
import UIKit

/// One dad's saga, the same on every run: a fixed day, a four-month-old, three quests and two firsts, in a
/// store in memory, with the app's real content. The screens are built the way `AppContainer` builds them, with the
/// locale and the clock passed in instead of read from the phone. `birthday()` and `filmed()` are other sagas, for
/// the film offer and the film's cards.
@MainActor
struct SagaFixture {
    /// 15 June 2026, noon, UTC. The `DadSagaSnapshots` scheme runs in UTC, so days and ages never move.
    nonisolated static let today = Date(timeIntervalSince1970: 1_781_524_800)
    static let child = Child(
        id: UUID(uuidString: "11111111-1111-1111-1111-111111111111") ?? UUID(),
        name: "Alex",
        birthDay: CalendarDay(today.addingTimeInterval(-122 * 86_400), in: .gmt),
        gender: .boy,
        skinTone: .medium
    )

    let locale: Locale
    private let content: any ContentRepository = BundledContentRepository()
    private let store = LocalStore.inMemory()
    private let takenDate = DefaultGetPhotoTakenDateUseCase(reader: ImageIOPhotoTakenTimeReader())
    private let photos = FilePhotoStore(
        directory: FileManager.default.temporaryDirectory.appending(path: "snapshots-" + UUID().uuidString)
    )
    private let reminderSettings: any ReminderSettingsRepository
    private let preferences: any PreferencesRepository
    private let sagaOffers: any SagaOfferRepository
    private let sagaFilmChoices: any SagaFilmChoicesRepository
    private let scheduler = SilentScheduler()

    init(locale: Locale) {
        self.locale = locale
        let defaults = UserDefaults(suiteName: "dadsaga.snapshots." + UUID().uuidString) ?? .standard
        reminderSettings = UserDefaultsReminderSettingsRepository(defaults: defaults)
        preferences = UserDefaultsPreferencesRepository(defaults: defaults)
        sagaOffers = UserDefaultsSagaOfferRepository(defaults: defaults)
        sagaFilmChoices = UserDefaultsSagaFilmChoicesRepository(defaults: defaults)
    }

    private var reminder: ReminderUseCases {
        ReminderUseCases(
            get: DefaultGetWeeklyReminderUseCase(settings: reminderSettings, scheduler: scheduler),
            update: DefaultUpdateWeeklyReminderUseCase(settings: reminderSettings, scheduler: scheduler, schedule: NoSchedule()),
            schedule: NoSchedule()
        )
    }

    /// The saga after a few weeks of play.
    func played() async throws -> SagaFixture {
        let profile = PlayerProfile(id: UUID(), children: [Self.child], heroClassID: "h-super", dadSkinTone: .mediumLight)
        try await DefaultSaveProfileUseCase(
            contentRepository: content, profileRepository: store.profiles, timeZone: Self.calendar.timeZone
        ).execute(profile, on: Self.today.addingTimeInterval(-30 * 86_400))
        let quest = DefaultCompleteQuestUseCase(
            contentRepository: content, progressRepository: store.progress, profileRepository: store.profiles, photoStore: photos
        )
        let quests = [("q-w1-skin-to-skin", 28.0), ("q-w1-bath-master", 20), ("q-w1-lullaby", 9)]
        for (id, daysAgo) in quests {
            let note = id == "q-w1-lullaby" ? "He fell asleep on song two" : nil
            _ = try await quest.execute(
                questID: id, childID: Self.child.id, on: Self.day(daysAgo), journal: JournalInput(note: note)
            )
        }
        try await captureMoment("f-first-hold", daysAgo: 30)
        try await captureMoment("f-smile", daysAgo: 3, note: "At 6 a.m., for me")
        return self
    }

    /// The saga of `played()`, with more for a film to show: a first with a photo and a boss beaten.
    func filmed() async throws -> SagaFixture {
        _ = try await played()
        try await captureMoment("f-laugh", daysAgo: 12, photos: Self.photo().map { [$0] } ?? [])
        let boss = DefaultDefeatBossUseCase(
            contentRepository: content, progressRepository: store.progress,
            profileRepository: store.profiles, photoStore: photos
        )
        _ = try await boss.execute(
            bossID: "b-w1-first-fever", childID: Self.child.id, on: Self.day(15), journal: JournalInput()
        )
        return self
    }

    /// Another family: Alex turned one five days ago and has a baby sister. Something was done in his first year, so
    /// home offers its film (ADR-0037 §5).
    func birthday() async throws -> SagaFixture {
        let alex = Child(
            id: Self.child.id, name: "Alex", birthDay: CalendarDay(Self.day(370), in: .gmt), gender: .boy, skinTone: .medium
        )
        let maya = Child(
            id: UUID(uuidString: "22222222-2222-2222-2222-222222222222") ?? UUID(),
            name: "Maya",
            birthDay: CalendarDay(Self.day(60), in: .gmt),
            gender: .girl,
            skinTone: .mediumDark
        )
        let profile = PlayerProfile(id: UUID(), children: [alex, maya], heroClassID: "h-super", dadSkinTone: .mediumLight)
        try await DefaultSaveProfileUseCase(
            contentRepository: content, profileRepository: store.profiles, timeZone: Self.calendar.timeZone
        ).execute(profile, on: Self.day(30))
        _ = try await DefaultCompleteQuestUseCase(
            contentRepository: content, progressRepository: store.progress,
            profileRepository: store.profiles, photoStore: photos
        ).execute(
            questID: "q-w2-book-hero", childID: alex.id, on: Self.day(20), journal: JournalInput(note: "The bear book, twice")
        )
        _ = try await DefaultCaptureMomentUseCase(
            contentRepository: content, progressRepository: store.progress,
            profileRepository: store.profiles, photoStore: photos
        ).execute(CaptureMomentRequest(firstID: "f-first-word", childID: alex.id, date: Self.day(45)), now: Self.today)
        return self
    }

    static func day(_ daysAgo: Double) -> Date { today.addingTimeInterval(-daysAgo * 86_400) }

    /// A first recorded the way the app does it: chosen and dated, then given its note and photos (ADR-0042 §5).
    private func captureMoment(_ firstID: String, daysAgo: Double, note: String? = nil, photos added: [Data] = []) async throws {
        let change = try await DefaultCaptureMomentUseCase(
            contentRepository: content, progressRepository: store.progress,
            profileRepository: store.profiles, photoStore: photos
        ).execute(CaptureMomentRequest(firstID: firstID, childID: Self.child.id, date: Self.day(daysAgo)), now: Self.today)
        guard let id = change.eventID, note != nil || !added.isEmpty else { return }
        try await DefaultUpdateMomentUseCase(
            contentRepository: content, profileRepository: store.profiles,
            progressRepository: store.progress, photoStore: photos
        ).execute(
            momentID: id, happenedOn: Self.day(daysAgo), note: note, photos: added.map(EntryPhoto.added), now: Self.today
        )
    }

    /// A photo made here, so no real one is kept in the repository: a plain warm picture, taller than wide.
    private static func photo() -> Data? {
        let size = CGSize(width: 600, height: 800)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        return UIGraphicsImageRenderer(size: size, format: format).image { context in
            UIColor(red: 0.93, green: 0.72, blue: 0.45, alpha: 1).setFill()
            context.fill(CGRect(origin: .zero, size: size))
            UIColor(red: 0.98, green: 0.9, blue: 0.7, alpha: 1).setFill()
            context.cgContext.fillEllipse(in: CGRect(x: 150, y: 200, width: 300, height: 300))
        }.jpegData(compressionQuality: 0.8)
    }
}

// MARK: - Screens

extension SagaFixture {
    func onboarding() -> OnboardingViewModel {
        OnboardingViewModel(
            loadCatalog: DefaultLoadContentCatalogUseCase(repository: content),
            saveProfile: DefaultSaveProfileUseCase(
                contentRepository: content, profileRepository: store.profiles, timeZone: Self.calendar.timeZone
            ),
            locale: locale,
            now: { Self.today },
            timeZone: Self.calendar.timeZone,
            onFinished: {}
        )
    }

    func home() -> HomeViewModel {
        HomeViewModel(
            useCases: HomeViewModel.UseCases(
                getOverview: DefaultGetHomeOverviewUseCase(
                    contentRepository: content, profileRepository: store.profiles,
                    progressRepository: store.progress, outfitRepository: store.outfit,
                    standingRepository: store.standing, sagaOfferRepository: sagaOffers,
                    timeZone: Self.calendar.timeZone
                ),
                completeQuest: DefaultCompleteQuestUseCase(
                    contentRepository: content, progressRepository: store.progress,
                    profileRepository: store.profiles, photoStore: photos
                ),
                defeatBoss: DefaultDefeatBossUseCase(
                    contentRepository: content, progressRepository: store.progress,
                    profileRepository: store.profiles, photoStore: photos
                ),
                deleteEvent: DefaultDeleteEventUseCase(
                    contentRepository: content, profileRepository: store.profiles, progressRepository: store.progress,
                    standingRepository: store.standing, photoStore: photos
                ),
                undoRecord: DefaultUndoRecordUseCase(
                    contentRepository: content, profileRepository: store.profiles, progressRepository: store.progress,
                    standingRepository: store.standing, photoStore: photos
                ),
                moments: HomeViewModel.MomentUseCases(
                    capture: DefaultCaptureMomentUseCase(
                        contentRepository: content, progressRepository: store.progress, profileRepository: store.profiles,
                        photoStore: photos
                    ),
                    update: DefaultUpdateMomentUseCase(
                        contentRepository: content, profileRepository: store.profiles,
                        progressRepository: store.progress, photoStore: photos
                    ),
                    getPhoto: DefaultGetPhotoUseCase(photoStore: photos), getTakenDate: takenDate
                ),
                reminder: reminder,
                answerSagaOffer: DefaultAnswerSagaOfferUseCase(repository: sagaOffers),
                markTitleSeen: DefaultMarkTitleSeenUseCase(standingRepository: store.standing)
            ),
            locale: locale,
            timeZone: Self.calendar.timeZone,
            now: { Self.today }
        )
    }

    /// The film sheet over `renderer`, which stands in for the real one: a snapshot needs no film written.
    func sagaFilm(
        request: SagaFilmRequest = SagaFilmRequest(), renderer: any SagaFilmRendering = NoFilmRenderer()
    ) -> SagaFilmViewModel {
        SagaFilmViewModel(
            request: request,
            useCases: SagaFilmViewModel.UseCases(
                getFilm: DefaultGetSagaFilmUseCase(
                    contentRepository: content,
                    profileRepository: store.profiles,
                    progressRepository: store.progress,
                    outfitRepository: store.outfit,
                    standingRepository: store.standing,
                    soundtrackRepository: BundledSoundtrackRepository(bundle: SagaMusic.bundle),
                    choicesRepository: sagaFilmChoices,
                    timeZone: Self.calendar.timeZone
                ),
                setDates: DefaultSetSagaFilmDatesUseCase(repository: sagaFilmChoices),
                setMusic: DefaultSetSagaFilmMusicUseCase(repository: sagaFilmChoices),
                choosePhotos: KeepFilmPhotos()
            ),
            renderer: renderer,
            previewer: SilentMusicPreviewer(),
            locale: locale,
            calendar: Self.calendar,
            now: { Self.today }
        )
    }

    func settings() -> SettingsViewModel {
        SettingsViewModel(
            useCases: SettingsViewModel.UseCases(
                savePreferences: DefaultSavePreferencesUseCase(repository: preferences),
                startOver: DefaultStartOverUseCase(
                    wholeSaga: store.wholeSaga, photoStore: photos, reminderSettings: reminderSettings,
                    sagaOffers: sagaOffers, renewReminders: NoSchedule()
                ),
                getHeroChoice: DefaultGetHeroChoiceUseCase(contentRepository: content, profileRepository: store.profiles)
            ),
            preferences: PreferencesChoice(),
            appInfo: AppInfo(version: "1.0", build: "1", systemVersion: "27.2", feedbackAddress: "hello@dadsaga.app"),
            actions: SettingsActions(onPreferencesChanged: { _ in }, onStartedOver: {}, onSagaImported: {}),
            locale: locale,
            now: { Self.today }
        )
    }

    var settingsPages: SettingsPages {
        SettingsPages(
            makeHero: {
                HeroSettingsViewModel(
                    getHeroChoice: DefaultGetHeroChoiceUseCase(contentRepository: content, profileRepository: store.profiles),
                    updateHero: DefaultUpdateHeroUseCase(contentRepository: content, profileRepository: store.profiles),
                    locale: locale
                )
            },
            makeWardrobe: { wardrobe() },
            makeFamily: { onSaved in
                FamilyViewModel(
                    getProfile: DefaultGetProfileUseCase(repository: store.profiles),
                    updateFamily: DefaultUpdateFamilyUseCase(
                        profileRepository: store.profiles, renewReminders: NoSchedule(), timeZone: Self.calendar.timeZone
                    ),
                    bringBack: DefaultBringBackChildUseCase(profileRepository: store.profiles),
                    deleteForGood: DefaultDeleteChildForGoodUseCase(
                        contentRepository: content, profileRepository: store.profiles,
                        progressRepository: store.progress, standingRepository: store.standing, sagaOffers: sagaOffers,
                        photoStore: photos, renewReminders: NoSchedule()
                    ),
                    locale: locale, now: { Self.today }, timeZone: Self.calendar.timeZone,
                    onSaved: onSaved
                )
            },
            makeReminder: { ReminderSettingsViewModel(useCases: reminder, locale: locale, now: { Self.today }) },
            makeDataExport: { onImported in
                DataExportViewModel(
                    makeCopy: DefaultMakeSagaCopyUseCase(
                        wholeSaga: store.wholeSaga, sagaOffers: sagaOffers, photoStore: photos, files: sagaCopyFiles
                    ),
                    backgroundTime: ImmediateBackgroundTime(),
                    importer: dataImport(replacesSaga: true, onImported: onImported),
                    locale: locale,
                    now: { Self.today }
                )
            },
            discardExports: {}
        )
    }

    private var sagaCopyFiles: AppleArchiveSagaCopyFiles { AppleArchiveSagaCopyFiles(app: "1.0 (1)") }

    func dataImport(replacesSaga: Bool, onImported: @escaping @MainActor () -> Void = {}) -> DataImportViewModel {
        DataImportViewModel(
            restore: DefaultRestoreSagaUseCase(
                wholeSaga: store.wholeSaga, progressRepository: store.progress, photoStore: photos,
                sagaOffers: sagaOffers, files: sagaCopyFiles, renewReminders: NoSchedule()
            ),
            backgroundTime: ImmediateBackgroundTime(),
            replacesSaga: replacesSaga,
            onImported: onImported,
            locale: locale,
            now: { Self.today }
        )
    }

    func wardrobe() -> WardrobeViewModel {
        WardrobeViewModel(
            useCases: WardrobeViewModel.UseCases(
                getWardrobe: DefaultGetWardrobeUseCase(
                    contentRepository: content,
                    profileRepository: store.profiles,
                    progressRepository: store.progress,
                    outfitRepository: store.outfit,
                    standingRepository: store.standing
                ),
                setChoice: DefaultSetOutfitChoiceUseCase(
                    contentRepository: content, profileRepository: store.profiles, progressRepository: store.progress,
                    outfitRepository: store.outfit, standingRepository: store.standing
                )
            ),
            locale: locale
        )
    }

    func timeline() -> TimelineViewModel {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "UTC") ?? .gmt
        calendar.locale = locale
        return TimelineViewModel(
            getProfile: DefaultGetProfileUseCase(repository: store.profiles),
            getTimeline: DefaultGetTimelineUseCase(contentRepository: content, wholeSaga: store.wholeSaga),
            getPhoto: DefaultGetPhotoUseCase(photoStore: photos),
            deleteEvent: DefaultDeleteEventUseCase(
                contentRepository: content, profileRepository: store.profiles, progressRepository: store.progress,
                standingRepository: store.standing, photoStore: photos
            ),
            updateJournal: DefaultUpdateJournalUseCase(
                profileRepository: store.profiles, progressRepository: store.progress, photoStore: photos
            ),
            updateMoment: DefaultUpdateMomentUseCase(
                contentRepository: content, profileRepository: store.profiles, progressRepository: store.progress,
                photoStore: photos
            ),
            getTakenDate: takenDate, locale: locale, calendar: calendar
        )
    }
}

/// No notifications, and never the iOS prompt.
private struct SilentScheduler: NotificationScheduler {
    func authorization() async -> NotificationAuthorization { .notDetermined }
    func requestAuthorization() async -> Bool { false }
    func replacePending(with reminders: [PendingReminder]) async {}
    func removeDelivered() async {}
}

private struct NoSchedule: ScheduleWeeklyRemindersUseCase, RenewWeeklyRemindersUseCase {
    func execute(on date: Date) async {}
}

/// Plays nothing, so a snapshot never makes a sound.
@MainActor
private struct SilentMusicPreviewer: SagaMusicPreviewing {
    func play(_ url: URL, seconds: Double) async {}
}

/// Makes no film: the screens that only open the film sheet never ask for one.
struct NoFilmRenderer: SagaFilmRendering {
    func render(_ script: SagaFilmScript, progress: @escaping @MainActor @Sendable (Double) -> Void) async throws -> URL {
        throw CancellationError()
    }

    func discardFilms() async {}
}

extension SagaFixture {
    /// Gregorian in UTC, so the film's dates read the same on every Mac (ADR-0041 §3).
    static let calendar: Calendar = {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "UTC") ?? .gmt
        return calendar
    }()
}

/// Keeps the film's photos as the sheet showed them: a snapshot never depends on Vision (ADR-0047 §8).
struct KeepFilmPhotos: ChooseSagaFilmPhotosUseCase {
    func execute(_ film: SagaFilm) async -> SagaFilm { film }
}
