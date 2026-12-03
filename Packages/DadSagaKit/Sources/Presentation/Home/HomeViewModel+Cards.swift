import Application
import Domain
import Foundation

/// The cards home shows for the selected child: the companions beside the hero, quests, bosses and the bosses for when
/// life changes.
extension HomeViewModel {
    /// Every child as drawn beside the dad today: the mark for a child on the way (ADR-0053 §2).
    func companions(_ overview: HomeOverview) -> [CompanionModel] {
        overview.profile.children.map { child in
            CompanionModel(
                child: child,
                on: overview.today,
                traits: momentsFormatter.traits(for: child, catalog: overview.catalog, moments: overview.moments),
                strings: strings.strings
            )
        }
    }

    /// "When life changes", after the cards; `nil` when the world has none. Its id changes only when home is opened or
    /// shows another child or world, so the row starts closed then and stays open through a save (ADR-0053 §5).
    func situationalCards(_ overview: HomeOverview) -> SituationalCards? {
        guard !overview.situationalBosses.isEmpty, let world = overview.shownWorld else { return nil }
        return SituationalCards(
            id: "\(overview.child.id.uuidString)/\(world.id)/\(homeVisit)",
            title: strings.text("When life changes"),
            cards: bossCards(overview.situationalBosses, overview: overview)
        )
    }

    /// Opens the sheet for a quest ("did you do it?") or a boss (survival guide).
    public func select(cardID: String) {
        errorMessage = nil
        guard let overview else { return }
        if let quest = overview.quests.first(where: { $0.id == cardID }) {
            selectedQuest = detail(for: quest, in: overview)
        } else if let boss = (overview.bosses + overview.situationalBosses).first(where: { $0.id == cardID }) {
            selectedBoss = detail(for: boss, in: overview)
        }
    }

    func bossCards(_ bosses: [BossFight], overview: HomeOverview) -> [CardModel] {
        let defeatedBossIDs = overview.defeatedBossIDs
        return bosses.map { boss in
            CardModel(
                id: boss.id,
                title: boss.title.resolved(for: locale),
                subtitle: boss.intro.resolved(for: locale),
                badge: strings.text("BOSS"),
                symbol: "flame.fill",
                kind: .boss,
                doneLine: defeatedBossIDs.contains(boss.id) ? strings.recordedText(for: boss) : nil
            )
        }
    }

    func questCards(_ overview: HomeOverview) -> [CardModel] {
        let completions = overview.progress.questCompletions(for: overview.child.id)
        return overview.quests.map { quest in
            CardModel(
                id: quest.id,
                title: quest.title.resolved(for: locale),
                subtitle: quest.description.resolved(for: locale),
                badge: nil,
                symbol: quest.skill.symbol,
                kind: .quest,
                doneLine: completions[quest.id].map(strings.doneText),
                hint: quest.tip?.title.resolved(for: locale),
                skill: strings.skill(quest.skill)
            )
        }
    }

    // MARK: Done cards, folded (ADR-0102)

    /// A done card shows as one row, unless the dad opened it on this visit (ADR-0102).
    public func isFolded(_ card: CardModel) -> Bool {
        card.isDone && !openedDoneCardIDs.contains(card.id)
    }

    /// Shows a folded done card whole again; a tap on the whole card then opens its sheet.
    public func open(doneCardID id: String) {
        openedDoneCardIDs.insert(id)
    }

    /// VoiceOver's hint on a folded done card.
    public var openDoneCardHint: String { strings.text("Shows the whole card") }
}
