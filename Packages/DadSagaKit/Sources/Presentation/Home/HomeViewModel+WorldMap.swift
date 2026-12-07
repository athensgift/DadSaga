import Application
import Domain
import Foundation
import Localization

/// The world map: every world for the child home shows, each open at any time (ADR-0061 §3). Home's presenter owns it
/// and builds it again with every load, so the map tab always shows what home shows.
extension HomeViewModel {
    /// Shows a world's quests and bosses on home, any world of the catalog. `nil`, or the current world, goes back to
    /// the current one.
    public func showWorld(id: String?) async {
        guard chooseWorld(id: id) else { return }
        await reload()
    }

    /// Makes a world home's choice at once, before its read: the map chooses, then Adventure shows, and home must know
    /// by then that what it holds is no longer the choice (`awaitsChoice`). `false` for a world the catalog doesn't have,
    /// which the map, built from the same read, never offers.
    @discardableResult
    public func chooseWorld(id: String?) -> Bool {
        guard let overview else { return false }
        if let id, overview.catalog.world(id: id) == nil { return false }
        viewedWorldID = id == overview.adventure.currentWorld?.id ? nil : id
        // A read still running holds the world chosen before: it must not put that world back once it ends.
        loadGeneration += 1
        homeVisit += 1
        choiceMadeAway()
        return true
    }

    /// A choice made while Adventure is away sets `awaitsChoice` at once, so Adventure's first frame already has it:
    /// `onAppear` runs only after that frame. On home's own screen its pickers leave home drawn while it reads.
    func choiceMadeAway() {
        if isAway { awaitsChoice = !isChoiceRead }
    }

    /// Home's choice of child and world is what its last read brought: no other was chosen on the map since.
    var isChoiceRead: Bool {
        guard let overview else { return true }
        return selectedChildID == overview.child.id
            && viewedWorldID == (overview.isShowingCurrentWorld ? nil : overview.shownWorld?.id)
    }

    func makeWorldMap(_ overview: HomeOverview) -> WorldMapContent {
        let age = overview.adventure.age
        let reached = Set(overview.adventure.reachedWorlds.map(\.id))
        let shownID = overview.shownWorld?.id
        return WorldMapContent(
            title: strings.text("World map"),
            subtitle: "\(overview.child.name) · \(strings.ageText(age))",
            openTitle: strings.text("Open this world"),
            worlds: overview.catalog.worlds.map { world in
                let status: WorldMapItem.Status = world.id == overview.adventure.currentWorld?.id
                    ? .current
                    : reached.contains(world.id) ? .visited : .ahead
                let done = overview.progress.progress(in: world, catalog: overview.catalog, childID: overview.child.id)
                let hasDone = done.questsDone + done.bossesDone > 0
                let isShown = world.id == shownID
                return WorldMapItem(
                    id: world.id,
                    number: world.order,
                    title: world.title.resolved(for: locale),
                    tagline: world.tagline.resolved(for: locale),
                    ageRange: strings.ageRange(world.span),
                    status: status,
                    idealLine: status == .ahead ? strings.idealStart(world) : nil,
                    progress: status != .ahead || hasDone
                        ? strings.worldProgress(quests: done.questsDone, bosses: done.bossesDone)
                        : nil,
                    tag: status == .current
                        ? strings.text("You are here")
                        : isShown ? strings.text("Showing now") : nil,
                    isShown: isShown
                )
            }
        )
    }
}
