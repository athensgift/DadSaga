import Application
import Domain

// MARK: The worlds' games

extension HomeViewModel {
    /// The game of the world home shows. Each says for which child it is (ADR-0136 §3).
    func gameInvitation(_ overview: HomeOverview) -> GameInvitation? {
        switch overview.shownWorld?.id {
        case HarbourEvening.worldID: harbourEvening(overview)
        case PlainsMorning.worldID: plainsMorning(overview)
        case RainyDay.worldID: rainyDay(overview)
        case SwampNight.worldID: swampNight(overview)
        case WhyNight.worldID: whyNight(overview)
        default: nil
        }
    }

    /// For any dad whose Harbour is shown, with a child born or not: it draws none (ADR-0137 §1).
    private func harbourEvening(_ overview: HomeOverview) -> GameInvitation {
        GameInvitation(
            title: strings.text("An evening in the Harbour"),
            detail: strings.text("A rehearsal with a teddy. Nothing to get right."),
            symbol: "sunset.fill",
            game: .harbourEvening(HarbourPlayer(dad: dadLook(overview), isChildBorn: overview.child.isBorn))
        )
    }

    /// Only for a born child, since it draws a baby (ADR-0133 §7).
    private func swampNight(_ overview: HomeOverview) -> GameInvitation? {
        guard let players = players(overview) else { return nil }
        return GameInvitation(
            title: strings.text("A night in the Swamp"),
            detail: strings.text("A minute or two, just the two of you."),
            symbol: "moon.stars.fill",
            game: .swampNight(players)
        )
    }

    /// For a child that has reached the Plains, or is past them. A younger one's dad can see the world ahead, but the game
    /// would promise him something about its body (ADR-0140 §1).
    private func plainsMorning(_ overview: HomeOverview) -> GameInvitation? {
        guard !overview.isShowingWorldAhead, let players = players(overview) else { return nil }
        return GameInvitation(
            title: strings.text("Where to, chief?"),
            detail: strings.text("A morning on the grass. The child leads."),
            symbol: "sunrise.fill",
            game: .plainsMorning(players)
        )
    }

    /// For a child that has reached the Land of No, or is past it: a younger one isn't drawn on its feet (ADR-0143 §1).
    private func rainyDay(_ overview: HomeOverview) -> GameInvitation? {
        guard !overview.isShowingWorldAhead, let players = players(overview) else { return nil }
        return GameInvitation(
            title: strings.text("Off to the puddles"),
            detail: strings.text("A minute or two. It's raining, and nobody is in a hurry."),
            symbol: "cloud.rain.fill",
            game: .rainyDay(players)
        )
    }

    /// For a child that has reached the Kingdom, or is past it, as the Plains': a younger one's would show him a future
    /// (ADR-0144 §1).
    private func whyNight(_ overview: HomeOverview) -> GameInvitation? {
        guard !overview.isShowingWorldAhead, let players = players(overview) else { return nil }
        return GameInvitation(
            title: strings.text("Why is it night?"),
            detail: strings.text("A minute for you, once the child is in bed."),
            symbol: "questionmark.bubble.fill",
            game: .whyNight(players)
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
