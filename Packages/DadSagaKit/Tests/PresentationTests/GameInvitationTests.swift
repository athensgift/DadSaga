import Application
import Data
import Domain
import Foundation
import Testing
@testable import Presentation

@MainActor
@Suite("The games' cards on home")
struct GameInvitationTests {
    func invitation(
        _ child: Child, world: GameWorld? = .swamp, span: WorldSpan = .months(min: 0, max: nil), onMap: Bool = false
    ) async throws -> GameInvitation? {
        let text = LocalizedText(el: "x", en: "x")
        let stub = HeroStub.catalog
        let catalog = ContentCatalog(
            worlds: [World(id: world?.rawValue ?? "w9-gameless", order: 1, title: text, tagline: text, span: span)],
            quests: [], bosses: [], firsts: stub.firsts, heroClasses: stub.heroClasses
        )
        let profile = PlayerProfile(children: [child], heroClassID: "h-cool")
        let home = makeHomeViewModel(
            profile: profile, progress: FakeProgress(), catalog: catalog,
            adventure: { child in
                Adventure(
                    for: child, family: FamilyFacts(profile: profile, child: child), catalog: catalog,
                    on: CalendarDay(HeroStub.today, in: .gmt)
                )
            }
        )
        await home.onAppear()
        if onMap { await home.showWorld(id: world?.rawValue) }
        guard case .loaded(let content) = home.state else { throw StubError.boom }
        if child.isBorn { #expect(content.worldTitle == "x") }
        return content.gameInvitation
    }

    @Test("Given the worlds that have a game, then each is in the bundled content")
    func worlds() async throws {
        let worlds = try await BundledContentRepository().fetchCatalog().worlds
        for world in GameWorld.allCases { #expect(worlds.contains { $0.id == world.rawValue }, "\(world)") }
    }

    @Test("Given a child not born yet, or the Harbour of one who is, when home loads, then it offers the evening")
    func harbour() async throws {
        let born = Child(name: "Νίκος", birthDay: CalendarDay(HeroStub.today, in: .gmt).adding(months: -2))
        for child in [born, Child(name: "Μπέμπης", birthDay: nil)] {
            let invitation = try #require(try await invitation(
                child, world: .harbour, span: child.isBorn ? .months(min: 0, max: nil) : .beforeBirth
            ))
            #expect(invitation.title == "Ένα βράδυ στο Λιμάνι")
            guard case .harbour = invitation.game else { throw StubError.boom }
        }
    }

    @Test("Given a born child of any age and the Swamp, when home loads, then it offers the night with that child")
    func offered() async throws {
        for months in [0, 7, 40] {
            let child = Child(name: "Νίκος", birthDay: CalendarDay(HeroStub.today, in: .gmt).adding(months: -months))
            let invitation = try #require(try await invitation(child))
            #expect(invitation.title == "Μια νύχτα στον Βάλτο")
            guard case .swamp(let players) = invitation.game else { throw StubError.boom }
            #expect(players.child.id == child.id)
        }
    }

    @Test("Given another world, or a child not born yet, when home loads, then there is no card")
    func notOffered() async throws {
        let born = Child(name: "Νίκος", birthDay: CalendarDay(HeroStub.today, in: .gmt).adding(months: -2))
        #expect(try await invitation(born, world: nil) == nil)
        #expect(try await invitation(Child(name: "Μπέμπης", birthDay: nil)) == nil)
    }
}

extension GameInvitationTests {
    @Test("Given the Plains, when home loads, then a child of 9 months or more has the morning; a younger one has no card")
    func plains() async throws {
        func invitation(months: Int) async throws -> GameInvitation? {
            let child = Child(name: "Νίκος", birthDay: CalendarDay(HeroStub.today, in: .gmt).adding(months: -months))
            return try await self.invitation(child, world: .plains, span: .months(min: 9, max: 23), onMap: true)
        }
        for months in [9, 14, 40] {
            let invitation = try #require(try await invitation(months: months))
            #expect(invitation.title == "Ένα πρωινό στο γρασίδι")
            guard case .plains = invitation.game else { throw StubError.boom }
        }
        #expect(try await invitation(months: 8) == nil)
    }

    @Test("Given the Land of No, when home loads, then a child of 2 or more has the puddles; a younger one has no card")
    func landOfNo() async throws {
        func invitation(months: Int) async throws -> GameInvitation? {
            let child = Child(name: "Νίκος", birthDay: CalendarDay(HeroStub.today, in: .gmt).adding(months: -months))
            return try await self.invitation(child, world: .noLand, span: .months(min: 24, max: 41), onMap: true)
        }
        for months in [24, 30, 50] {
            let invitation = try #require(try await invitation(months: months))
            #expect(invitation.title == "Πάμε για λακκούβες")
            guard case .noLand = invitation.game else { throw StubError.boom }
        }
        #expect(try await invitation(months: 23) == nil)
    }

    @Test("Given the Kingdom of Why, when home loads, then a child of 42 months or more has the shadows; a younger has no card")
    func why() async throws {
        func invitation(months: Int) async throws -> GameInvitation? {
            let child = Child(name: "Νίκος", birthDay: CalendarDay(HeroStub.today, in: .gmt).adding(months: -months))
            return try await self.invitation(child, world: .whyKingdom, span: .months(min: 42, max: 59), onMap: true)
        }
        for months in [42, 50, 80] {
            let invitation = try #require(try await invitation(months: months))
            #expect(invitation.title == "Σκιές στον τοίχο")
            guard case .whyKingdom = invitation.game else { throw StubError.boom }
        }
        #expect(try await invitation(months: 41) == nil)
    }
}
