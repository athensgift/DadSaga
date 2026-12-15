import Application
import Domain
import Foundation
import Localization
import Observation

/// Presenter for the home screen: the dad's hero, his children, and what he can play today with the chosen child.
@MainActor
@Observable
public final class HomeViewModel {
    public internal(set) var state: HomeViewState = .loading
    public internal(set) var selectedQuest: QuestDetail?
    public internal(set) var selectedBoss: BossDetail?
    public internal(set) var celebration: Celebration?
    /// "Undo" for a few seconds after the dad records something, in case he tapped by mistake.
    public internal(set) var undoOffer: UndoOffer?
    public internal(set) var errorMessage: String?
    /// The sheet for capturing a legendary moment, while it is open.
    public internal(set) var momentCapture: MomentCapture?
    public internal(set) var isCompleting = false
    /// The child whose world and quests are shown. The first child until the dad picks another.
    public internal(set) var selectedChildID: UUID?
    /// The world map for the child home shows, built again with every load (ADR-0061 §2).
    public private(set) var worldMap: WorldMapContent?
    /// The offer of a saga film, until the dad answers it (ADR-0037 §5).
    public internal(set) var sagaOffer: SagaFilmOffer?
    /// The card for a new title: shown before any offer (ADR-0055 §6).
    public internal(set) var titleCard: TitleCard? {
        didSet {
            // A card taken down by an Undo is heard again when it comes back.
            if titleCard == nil { spokenTitleID = nil }
        }
    }
    /// Titles whose card was closed in this session, so a reload while the close is being saved can't bring it back.
    /// An Undo that takes a title back forgets its card (`takeBack`).
    var closedTitleCards: Set<String> = []
    /// The film offers the dad answered in this session.
    var answeredSagaOffers: Set<String> = []
    /// The offer of a weekly reminder, until the dad answers it. It waits while a film is offered: home shows one
    /// offer at a time.
    public internal(set) var reminderOffer: ReminderOffer?
    /// The dad answered the reminder offer in this session.
    var reminderAnswered = false
    /// A world the dad chose on the map, instead of the child's current one.
    var viewedWorldID: String?
    /// The map chose another world or child while Adventure was away: what home holds is what it showed before, so
    /// its screen draws only the background until the read of the choice ends. Home stays loaded meanwhile, so a
    /// celebration, a save or a sheet under way carries on (ADR-0107).
    public internal(set) var awaitsChoice = false
    /// The dad left Adventure for another tab and hasn't come back: a choice made now is made off home's screen.
    @ObservationIgnored var isAway = false
    /// The skill each celebration on screen grew, by its id, until it goes. Only home's view model knows it.
    @ObservationIgnored var celebratedSkills: [Int: Skill] = [:]
    /// Where a skill's mark waits while a card of that skill is celebrated: its growth before each such card, oldest
    /// first. The mark rises when the celebration goes (ADR-0059 §2).
    @ObservationIgnored var waitingSkillGrowth: [Skill: [Double]] = [:]
    /// How many times each skill's mark has risen after a celebration (`SkillMarkModel.rises`).
    @ObservationIgnored var skillRises: [Skill: Int] = [:]

    let useCases: UseCases
    let locale: Locale
    let strings: HomeStrings
    let momentsFormatter: MomentsFormatter
    let now: @Sendable () -> Date
    /// What the screen was last built from, for actions that need it (e.g. which firsts are left).
    private(set) var overview: HomeOverview?
    @ObservationIgnored private var celebrationCount = 0
    /// The last celebration VoiceOver read.
    var spokenCelebrationID: Int?
    /// The title whose card VoiceOver read, while the card is there.
    var spokenTitleID: String?
    /// Each load takes a number; only the latest one may update the screen, so an older load that finishes last
    /// (e.g. home appearing while a widget link opens another child) cannot put back what it read.
    @ObservationIgnored var loadGeneration = 0
    /// Loads under way: coming back to the app starts none while one is.
    @ObservationIgnored private var loadsUnderWay = 0
    /// How many times the dad has left home for another tab. The bar offers an Undo only on the visit its save began
    /// on: one that ends after he left, or after he left and came back, offers none (ADR-0021).
    @ObservationIgnored var departures = 0
    /// Goes up when home is opened, another child is chosen or another world is shown: "When life changes" starts
    /// closed then, and every done card folded, and both stay as the dad left them through every other reload
    /// (ADR-0053 §5, ADR-0102).
    @ObservationIgnored var homeVisit = 0 {
        didSet { openedDoneCardIDs = [] }
    }
    /// The done cards the dad opened on this visit: they show whole until the visit ends or he records them again
    /// (ADR-0102).
    var openedDoneCardIDs: Set<String> = []

    public init(
        useCases: UseCases,
        locale: Locale = .current,
        timeZone: TimeZone = .autoupdatingCurrent,
        now: @escaping @Sendable () -> Date = { .now }
    ) {
        self.useCases = useCases
        self.locale = locale
        strings = HomeStrings(locale: locale)
        momentsFormatter = MomentsFormatter(strings: strings, locale: locale, timeZone: timeZone)
        self.now = now
    }

    public func onAppear() async {
        homeVisit += 1
        isAway = false
        awaitsChoice = !isChoiceRead
        await load()
    }

    /// Reloads everything, e.g. after the family was edited.
    public func reload() async {
        await load()
    }

    /// Back in the app, or midnight passed on home, so perhaps a day later: the child's age, world and suggestions are
    /// read again. Not while a load is under way: that one already reads what is true now.
    public func appBecameActive() async {
        guard state != .loading, loadsUnderWay == 0 else { return }
        await load()
    }

    public func dismissSelection() {
        selectedQuest = nil
        selectedBoss = nil
        momentCapture = nil
        errorMessage = nil
    }

    /// Records the open quest, with the dad's optional note and photos.
    public func completeSelectedQuest(note: String = "", photos: PhotoDrafts = PhotoDrafts()) async {
        guard let quest = selectedQuest else { return }
        let journal = JournalInput(note: note, photos: photos.pickedPhotos)
        let visit = departures
        let skill = overview?.catalog.quest(id: quest.id)?.skill
        guard let change = await record(growing: skill, {
            try await self.useCases.completeQuest.execute(
                questID: quest.id, childID: quest.childID, on: self.now(), journal: journal
            )
        }) else { return }
        selectedQuest = nil
        // Done again: it folds back, giving the room to what's left.
        openedDoneCardIDs.remove(quest.id)
        celebrate(change, skill: skill, begunOn: visit)
    }

    /// Records the open boss as defeated, with the dad's optional note and photos.
    public func defeatSelectedBoss(note: String = "", photos: PhotoDrafts = PhotoDrafts()) async {
        guard let boss = selectedBoss, !boss.isDefeated else { return }
        let content = overview?.catalog.boss(id: boss.id)
        let badge = content?.badge.resolved(for: locale)
        let journal = JournalInput(note: note, photos: photos.pickedPhotos)
        let visit = departures
        guard let change = await record(growing: content?.skill, {
            try await self.useCases.defeatBoss.execute(bossID: boss.id, childID: boss.childID, on: self.now(), journal: journal)
        }) else { return }
        selectedBoss = nil
        celebrate(change, skill: content?.skill, badge: badge, begunOn: visit)
    }

    /// A celebration's time is up, and the mark of the skill it grew rises. Ignored if a newer one has replaced it.
    public func celebrationFinished(id: Int) {
        guard celebration?.id == id else { return }
        celebration = nil
        raiseMark(grownBy: id)
    }

    /// Takes a celebration away before its time, as an undo does: nothing grew, so no mark rises. Ignored if a newer
    /// one has replaced it.
    func withdrawCelebration(id: Int) {
        guard celebration?.id == id else { return }
        celebration = nil
        releaseMark(heldFor: id)
    }

    /// Puts a celebration on screen. One it replaces has gone as surely as one whose time is up, so its skill's mark
    /// rises now: a second card within seconds still shows on the first one's mark.
    func show(_ celebration: Celebration) {
        if let replaced = self.celebration, replaced.id != celebration.id { raiseMark(grownBy: replaced.id) }
        self.celebration = celebration
    }

    /// Runs a progress action and refreshes the screen. Returns what it changed, or `nil` after showing an error.
    /// It closes nothing: each caller decides what the dad sees next. A link from outside waits while it runs
    /// (`receive`), so the open sheet is still the one the save came from. The last error goes as the
    /// save starts, so the same error again is read out again.
    /// - Parameter skill: the skill the card grows, if any: its mark waits for the celebration (`holdMark`).
    func record(growing skill: Skill? = nil, _ action: () async throws -> ProgressChange) async -> ProgressChange? {
        guard !isCompleting else { return nil }
        isCompleting = true
        defer { isCompleting = false }
        errorMessage = nil
        do {
            let change = try await action()
            holdMark(of: skill, before: change)
            await load()
            return change
        } catch {
            errorMessage = saveFailedMessage
            return nil
        }
    }

    /// Home's celebration and "Saved · Undo" for a quest, a boss or a first.
    /// - Parameter visit: `departures` when the save began. If the dad has left home since, the card is saved and
    ///   celebrated but its Undo is not offered: it would wait for him on a screen he left.
    func celebrate(
        _ change: ProgressChange, skill: Skill?, badge: String? = nil, moment: String? = nil, begunOn visit: Int
    ) {
        let celebration = makeCelebration(skill: skill, badge: badge, moment: moment)
        show(celebration)
        // The bar shows one offer: the last card's.
        undoOffer = departures == visit ? offerUndo(of: change, id: celebration.id) : nil
    }

    /// What a change grew, as a celebration with a new id: the skill, a badge or a moment, never a number. A new title
    /// has its own card (ADR-0055 §6).
    func makeCelebration(skill: Skill?, badge: String? = nil, moment: String? = nil) -> Celebration {
        celebrationCount += 1
        celebratedSkills[celebrationCount] = skill
        return Celebration(
            id: celebrationCount,
            skillText: skill.map(strings.strings.skillGrew),
            badgeText: badge,
            momentText: moment
        )
    }

    var saveFailedMessage: String {
        strings.text("Couldn't save. Please try again.")
    }

    /// Reads home again and shows it, unless a newer load has started meanwhile. Returns what it read either way, for a
    /// caller that needs this load's own answer (`open(_:)`), or `nil` if there was none.
    @discardableResult
    func load() async -> HomeOverview? {
        loadGeneration += 1
        let generation = loadGeneration
        loadsUnderWay += 1
        defer { loadsUnderWay -= 1 }
        do {
            guard let overview = try await useCases.getOverview.execute(
                childID: selectedChildID, worldID: viewedWorldID, on: now()
            ) else {
                guard generation == loadGeneration else { return nil }
                state = .failed(failure(strings.text("No profile found.")))
                return nil
            }
            let titleCard = makeTitleCard(overview)
            let sagaOffer = titleCard == nil ? makeSagaOffer(overview) : nil
            let reminderOffer = titleCard == nil && sagaOffer == nil
                ? await makeReminderOffer(children: overview.profile.children, progress: overview.progress)
                : nil
            guard generation == loadGeneration else { return overview }
            self.titleCard = titleCard
            self.sagaOffer = sagaOffer
            self.reminderOffer = reminderOffer
            chooseWhatIsShown(in: overview)
            self.overview = overview
            awaitsChoice = false
            state = .loaded(makeContent(overview))
            worldMap = makeWorldMap(overview)
            return overview
        } catch {
            guard generation == loadGeneration else { return nil }
            // A home that loaded once stays as it was: what it shows is still the dad's saga, only not refreshed. A
            // child or world chosen for this load goes with it.
            if case .loaded = state {
                if let overview { chooseWhatIsShown(in: overview) }
                awaitsChoice = false
                return nil
            }
            state = .failed(failure(strings.text("Content failed to load.")))
            return nil
        }
    }

    /// Makes the child and world home shows its choice.
    private func chooseWhatIsShown(in overview: HomeOverview) {
        selectedChildID = overview.child.id
        viewedWorldID = overview.isShowingCurrentWorld ? nil : overview.shownWorld?.id
    }

    private func makeContent(_ overview: HomeOverview) -> HomeContent {
        let profile = overview.profile
        let child = overview.child
        let catalog = overview.catalog
        let adventure = overview.adventure
        let progress = overview.progress
        let hero = catalog.hero(for: profile)
        let childLine = "\(child.name) · \(strings.ageText(adventure.age))"
        let hasSiblings = profile.children.count > 1
        return HomeContent(
            heroTitle: hero?.title.resolved(for: locale) ?? strings.text("Hero"),
            heroTagline: child.isBorn ? hero?.tagline.resolved(for: locale) : nil,
            heroLook: HeroLook(look: hero?.look),
            heroSkin: SkinToneChoice(profile.dadSkinTone),
            heroAppearance: DadAppearanceChoice(profile.dadAppearance),
            heroGear: overview.equippedGear.compactMap { HeroGearLook(look: $0.look) },
            medalCount: progress.allDefeatedBossIDs.count,
            companionLine: hasSiblings ? profile.children.map(\.name).joined(separator: " · ") : childLine,
            childTabs: hasSiblings ? profile.children.map { ChildTab(id: $0.id, name: $0.name) } : [],
            companions: companions(overview),
            selectedChildID: child.id,
            selectedChildLine: hasSiblings ? childLine : nil,
            familyTitle: strings.text("My family"),
            dadTitle: makeTitleLine(overview.standing),
            skills: makeSkillMarks(overview.skills),
            worldTitle: overview.shownWorld?.title.resolved(for: locale),
            worldTagline: overview.shownWorld?.tagline.resolved(for: locale),
            idealLine: overview.isShowingWorldAhead ? overview.shownWorld.flatMap(strings.idealStart) : nil,
            backToCurrentTitle: overview.isShowingCurrentWorld
                ? nil
                : strings.text("Back to the current world"),
            emptyMessage: adventure.isBeyondContent
                ? strings.text("Adventures for your child's age are coming soon.")
                : nil,
            arrivalLine: child.isBorn ? nil : strings.text("When they arrive, untick “Not born yet” in My family."),
            swampInvitation: swampInvitation(overview),
            cards: questCards(overview) + bossCards(overview.bosses, overview: overview),
            situational: situationalCards(overview),
            moments: momentsFormatter.section(for: child, age: adventure.age, catalog: catalog, moments: overview.moments)
        )
    }
}

// MARK: The Swamp's night

extension HomeViewModel {
    private func swampInvitation(_ overview: HomeOverview) -> SwampInvitation? {
        guard overview.shownWorld?.id == SwampNight.worldID, overview.child.isBorn,
              let child = companions(overview).first(where: { $0.id == overview.child.id })
        else { return nil }
        let profile = overview.profile
        return SwampInvitation(
            title: strings.text("A night in the Swamp"),
            detail: strings.text("A minute or two, just the two of you."),
            players: SwampPlayers(
                hero: HeroLook(look: overview.catalog.hero(for: profile)?.look),
                heroSkin: SkinToneChoice(profile.dadSkinTone),
                heroAppearance: DadAppearanceChoice(profile.dadAppearance),
                gear: overview.equippedGear.compactMap { HeroGearLook(look: $0.look) },
                medals: overview.progress.allDefeatedBossIDs.count,
                child: child
            )
        )
    }
}

// MARK: Choosing a child

extension HomeViewModel {
    public func selectChild(id: UUID) async {
        guard choose(childID: id) else { return }
        await load()
    }

    /// The child every picker shows (home's and the map's): home's own choice, read and written here, so a picker never
    /// keeps a copy that could fall out of step with what home shows. Setting it shows that child at once and loads.
    public var pickedChildID: UUID? {
        get { selectedChildID }
        set {
            guard let newValue, choose(childID: newValue) else { return }
            Task { await load() }
        }
    }

    /// Makes the child home's choice. `false` if it already was.
    private func choose(childID id: UUID) -> Bool {
        guard id != selectedChildID else { return false }
        selectedChildID = id
        // A load still running reads the child chosen before: it must not put that child back once it ends. The setter
        // starts its own load a moment later, so this can't wait for `load()` to move the generation on.
        loadGeneration += 1
        viewedWorldID = nil
        homeVisit += 1
        choiceMadeAway()
        return true
    }
}

// MARK: A home that couldn't load

extension HomeViewModel {
    /// "Try again", on home or on the map, after the first load failed.
    public func retry() async {
        guard case .failed = state else { return }
        state = .loading
        await load()
    }

    private func failure(_ message: String) -> LoadFailure {
        LoadFailure(message: message, retryTitle: strings.text("Try again"))
    }
}
