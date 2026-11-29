import ContractCatalogSupport
import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/dad-progress.json`, replayed by Android's suite of the same name. The other tests are the record's
/// own checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract dad progress", .serialized)
struct ContractDadProgressTests {
    /// The one test that writes `contract/rules/dad-progress.json`.
    @Test("Given the sagas, when counting each player's progress, then it is what contract/rules/dad-progress.json records")
    func recordedProgress() async throws {
        try Contract.check(try await DadProgressContract.recorded(), at: "rules/dad-progress.json")
    }

    @Test("Given every saga, when counting a player's progress, then it is the one over their own entries alone")
    func ownEntriesAlone() async throws {
        let catalog = try await ContractCatalog.load()
        for (name, events) in SagaCases.sagas() + DadProgressContract.ownSagas {
            for id in DadProgressContract.players {
                let player = DadProgressContract.player(id)
                let own = events.filter { $0.authorID == id }
                #expect(DadProgress(of: player, events: events, catalog: catalog)
                    == DadProgress(of: player, events: own, catalog: catalog), "\(name)")
            }
            #expect(DadProgress(of: DadProgressContract.player(SagaCases.stranger), events: events, catalog: catalog)
                == .none, "\(name)")
        }
    }

    @Test("Given the journals saga, when reading the dad's journals, then photos alone, \"\", a space and the first count")
    func journals() async throws {
        let child = try #require(try await saga("journals").players.first?.children.first {
            $0.childID == SagaCases.firstChild.uuidString
        })
        let journal = { (contentID: String) in child.journals.first { $0.contentID == contentID }?.journal }
        #expect(journal("q-w1-rock")?.photoIDs == ["p1", "p2"])
        #expect(journal("q-w1-rock")?.note == nil)
        #expect(journal("q-w1-walk")?.note == "")
        #expect(journal("q-w1-hum")?.note == " ")
        #expect(journal("b-w1-nights") == nil)
        #expect(journal("b-w2-teeth")?.note == "First time")
        #expect(journal("q-w2-pause") == nil)
        #expect(journal("q-w2-wait")?.note == "Under the old id")
    }

    @Test("Given ids that order apart as strings and as signed halves, when counting, then the string decides")
    func journalTies() async throws {
        let events = try #require(DadProgressContract.ownSagas.first { $0.name == "journalTies" }).events
        #expect(SagaCases.ordersDiffer(events[0].id, events[1].id))
        #expect(SagaCases.ordersDiffer(events[2].id, events[3].id))
        let player = try #require(try await saga("journalTies").players.first)
        let journals = try #require(player.children.first).journals
        #expect(journals.first { $0.contentID == "q-w1-rock" }?.journal?.note == "high")
        #expect(journals.first { $0.contentID == "b-w2-teeth" }?.journal?.note == "zero")
        #expect(player.cardsDone == 3)
    }

    @Test("Given the cards and worlds saga, when counting a world, then every card of its home counts, a medal once")
    func cardsAndWorlds() async throws {
        let player = try #require(try await saga("cardsAndWorlds").players.first)
        let child = try #require(player.children.first { $0.childID == SagaCases.firstChild.uuidString })
        let world = { (id: String) in child.worlds.first { $0.worldID == id } }
        // q-w1-hum and q-w1-old (retired, by a former id); b-w1-nights, b-w1-early and b-w1-crew.
        #expect(world("w1-nest") == .init(worldID: "w1-nest", questsDone: 2, bossesDone: 3))
        #expect(world("w2-trail")?.questsDone == 0)
        #expect(world("w0-dock")?.questsDone == 2)
        // b-w1-nights is beaten with all three children: one medal, not three.
        let perChild = player.children.map(\.defeatedBossIDs.count).reduce(0, +)
        #expect(player.children.filter { $0.defeatedBossIDs.contains("b-w1-nights") }.count == 3)
        #expect(player.allDefeatedBossIDs.count < perChild)
        #expect(player.allDefeatedBossIDs.filter { $0 == "b-w1-nights" }.count == 1)
    }

    @Test("Given every recorded skill, when decoding it, then it is from 0 up to below 1, and no skill XP is 0")
    func skillsAreFractions() async throws {
        let players = try await DadProgressContract.recorded().sagas.flatMap(\.players)
        for skill in players.flatMap(\.skills) {
            let bits = try #require(UInt64(skill.value, radix: 16))
            let value = Double(bitPattern: bits)
            #expect(skill.value.count == 16 && value >= 0 && value < 1, "\(skill.value)")
        }
        #expect(!players.flatMap(\.skillXP.values).contains(0))
        #expect(players.contains { !$0.skillXP.isEmpty })
    }

    private func saga(_ name: String) async throws -> DadProgressContract.Saga {
        try #require(try await DadProgressContract.recorded().sagas.first { $0.name == name })
    }
}
