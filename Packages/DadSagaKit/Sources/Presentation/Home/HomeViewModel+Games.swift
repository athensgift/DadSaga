import Application
import Domain

// MARK: The worlds' games

/// The worlds that have a game, as the content names them.
enum GameWorld: String, CaseIterable {
    case harbour = "w0-harbour"
    case swamp = "w1-swamp"
    case plains = "w2-plains"
    case noLand = "w3-no-land"
    case whyKingdom = "w4-why-kingdom"
}

extension HomeViewModel {
    /// The game of the world home shows. Each says for which child it is (ADR-0136 §3).
    func gameInvitation(_ overview: HomeOverview) -> GameInvitation? {
        switch overview.shownWorld.flatMap({ GameWorld(rawValue: $0.id) }) {
        case .harbour: harbour(overview)
        case .swamp: swamp(overview)
        case .plains: plains(overview)
        case .noLand: noLand(overview)
        case .whyKingdom: whyKingdom(overview)
        case nil: nil
        }
    }

    /// For any dad whose Harbour is shown, with a child born or not: it draws none (ADR-0137 §1).
    private func harbour(_ overview: HomeOverview) -> GameInvitation {
        GameInvitation(
            title: strings.text("An evening in the Harbour"),
            detail: strings.text("The sea at dusk, and a teddy on its way."),
            symbol: "sunset.fill",
            closeTitle: strings.text("Close"),
            game: .harbour(dadLook(overview))
        )
    }

    /// Only for a born child, since it draws a baby (ADR-0133 §7).
    private func swamp(_ overview: HomeOverview) -> GameInvitation? {
        guard let players = players(overview) else { return nil }
        return GameInvitation(
            title: strings.text("A night in the Swamp"),
            detail: strings.text("Rock the baby with your finger, or by gently tilting the phone."),
            symbol: "moon.stars.fill",
            closeTitle: strings.text("Close"),
            game: .swamp(players)
        )
    }

    /// For a child that has reached the Plains, or is past them. A younger one's dad can see the world ahead, but the game
    /// would promise him something about its body (ADR-0140 §1).
    private func plains(_ overview: HomeOverview) -> GameInvitation? {
        guard !overview.isShowingWorldAhead, let players = players(overview) else { return nil }
        return GameInvitation(
            title: strings.text("A morning on the grass"),
            detail: strings.text("Run your finger through it, and see who lives there."),
            symbol: "ladybug.fill",
            closeTitle: strings.text("Close"),
            game: .plains(players)
        )
    }

    /// For a child that has reached the Land of No, or is past it: a younger one isn't drawn on its feet (ADR-0143 §1).
    private func noLand(_ overview: HomeOverview) -> GameInvitation? {
        guard !overview.isShowingWorldAhead, let players = players(overview) else { return nil }
        return GameInvitation(
            title: strings.text("Off to the puddles"),
            detail: strings.text("A tap is a hop. Hold for a bigger one."),
            symbol: "cloud.rain.fill",
            closeTitle: strings.text("Close"),
            game: .noLand(players)
        )
    }

    /// For a child that has reached the Kingdom, or is past it, as the Plains': a younger one's would show him a future
    /// (ADR-0144 §1).
    private func whyKingdom(_ overview: HomeOverview) -> GameInvitation? {
        guard !overview.isShowingWorldAhead, let players = players(overview) else { return nil }
        return GameInvitation(
            title: strings.text("Shadows on the wall"),
            detail: strings.text("Stand the toys at the night light."),
            symbol: "lightbulb.fill",
            closeTitle: strings.text("Close"),
            game: .whyKingdom(players)
        )
    }

    /// `nil` while the child is on the way.
    private func players(_ overview: HomeOverview) -> GamePlayers? {
        guard overview.child.isBorn, let child = companions(overview).first(where: { $0.id == overview.child.id })
        else { return nil }
        return GamePlayers(dad: dadLook(overview), child: child)
    }

    private func dadLook(_ overview: HomeOverview) -> GameDadLook {
        let profile = overview.profile
        return GameDadLook(
            hero: HeroLook(look: overview.catalog.hero(for: profile)?.look),
            heroSkin: SkinToneChoice(profile.dadSkinTone),
            heroAppearance: DadAppearanceChoice(profile.dadAppearance),
            gear: overview.equippedGear.compactMap { HeroGearLook(look: $0.look) },
            medals: overview.progress.allDefeatedBossIDs.count
        )
    }
}
