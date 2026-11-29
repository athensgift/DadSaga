import ContractCatalogSupport
import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/weekly-quest.json`, replayed by Android's suite of the same name. The other tests are the record's
/// own checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract weekly quest", .serialized)
struct ContractWeeklyQuestTests {
    /// The one test that writes `contract/rules/weekly-quest.json`.
    @Test("Given the runs, when picking each week's quest, then it is what contract/rules/weekly-quest.json records")
    func recordedWeeklyQuest() async throws {
        try Contract.check(try await WeeklyQuestContract.recorded(), at: "rules/weekly-quest.json")
    }

    @Test("Given the ranks, when reading them, then they fall in both halves of 64 bits and NFC and NFD hash apart")
    func ranks() async throws {
        let ranks = try await WeeklyQuestContract.recorded().ranks
        let top = ranks.map { UInt64($0.rank, radix: 16).map { $0 >> 63 } }
        #expect(top.contains(0) && top.contains(1))
        #expect(ranks.allSatisfy { $0.rank.count == 16 })
        for child in WeeklyQuestContract.rankChildren {
            // Swift's `==` on strings is canonical equivalence, so the two are told apart by their scalars.
            let rank = { (id: String) in
                ranks.first { $0.childID == child && $0.questID.unicodeScalars.elementsEqual(id.unicodeScalars) }?.rank
            }
            #expect(rank("q-\u{E9}") != nil && rank("q-\u{E9}") != rank("q-e\u{301}"))
        }
        #expect(ranks.contains { $0.questID == "q-🚀" } && ranks.contains { $0.questID.isEmpty })
    }

    @Test("Given the runs, when reading the picks, then the birth week's is World 1's and no unweekly or retired card shows")
    func picksStayOnOffer() async throws {
        let catalog = try await ContractCatalog.load()
        let record = try await WeeklyQuestContract.recorded()
        let picked = record.picks.filter { $0.overlay == nil }.flatMap(\.weeks).compactMap(\.questID)
        #expect(picked.allSatisfy { catalog.quest(id: $0).map { $0.isWeekly && !$0.isRetired } == true })
        #expect(!picked.contains("q-w0-list"))
        // The birth week (the seventh) picks at the age on the birth day: a card World 1 offers a newborn, though the
        // week starts before the birth; the week after is World 1's own.
        let only = try #require(record.picks.first).weeks.map(\.questID)
        let world = try #require(catalog.world(id: "w1-nest"))
        let newborn = UnlockRules.quests(for: world, in: catalog, age: .months(0), family: FamilyFacts(
            hasPartner: true, hasOlderSibling: false, hasYoungerSibling: false
        )).map(\.id)
        #expect(only[6].map(newborn.contains) == true)
        #expect(only[7].flatMap(catalog.quest(id:))?.worldID == "w1-nest")
        let twins = record.picks.filter { ["onlyChild", "twin"].contains($0.name) }
        #expect(twins[0].weeks.dropFirst(6).prefix(26).map(\.questID) != twins[1].weeks.map(\.questID))
    }

    /// ADR-0072: from the birth week on, a card comes back only once every other card on offer that week has come up
    /// since it last did. Checked on the record itself, so the record is the rule's answer and not only a copy of it.
    @Test("Given the runs from their birth weeks, when a card comes back, then every other card on offer came up between")
    func longestAgoComesBack() async throws {
        let catalog = try await ContractCatalog.load()
        let record = try await WeeklyQuestContract.recorded()
        for (run, item) in zip(record.picks, WeeklyQuestContract.runCases) where item.overlay == nil && item.days.isEmpty {
            guard let birthText = item.birthDay else { continue }
            let birthDay = try CalendarDay(contract: birthText)
            let zone = try ContractValues.zone(item.zone)
            let dates = try WeeklyQuestContract.weekDates(item)
            let calendar = try ContractValues.calendar(zone: item.zone, firstWeekday: item.firstWeekday)
            let birthStart = WeeklyQuest.week(containing: birthDay.start(in: zone), calendar: calendar).start
            guard WeeklyQuest.week(containing: dates[0], calendar: calendar).start <= birthStart else { continue }
            var lastShown: [String: Int] = [:]
            for (index, week) in run.weeks.enumerated() {
                let start = WeeklyQuest.week(containing: dates[index], calendar: calendar).start
                guard start >= birthStart, let questID = week.questID else { continue }
                let pool = offered(catalog, item: item, weekStart: start, zone: zone)
                if let last = lastShown[questID] {
                    for other in pool where other != questID {
                        #expect((lastShown[other] ?? -1) > last, "\(run.name) week \(index): \(other)")
                    }
                }
                lastShown[questID] = index
            }
        }
    }

    @Test("Given the done cases, when reading them, then both answers are there, at the bounds of odd weeks too")
    func doneCases() async throws {
        let done = try await WeeklyQuestContract.recorded().done
        #expect(done.contains { $0.done } && done.contains { !$0.done })
        let answer = { (name: String) in done.first { $0.name == name }?.done }
        #expect(answer("atTheStart") == true && answer("atTheEnd") == false)
        #expect(answer("aSkippedMidnightsStart") == true && answer("aSecondBeforeASkippedMidnightsStart") == false)
        #expect(answer("aLongWeeksLastHour") == true && answer("underAFormerID") == true)
        #expect(answer("aSiblings") == false && answer("aBossOfTheSameID") == false)
    }

    @Test("Given other calendar systems, when picking the same weeks, then each answer is the Gregorian one")
    func everyCalendarIsGregorian() async throws {
        let record = try await WeeklyQuestContract.recorded()
        let gregorian = try #require(record.picks.first).weeks
        for other in record.calendars {
            #expect(other.weeks.allSatisfy { week in gregorian.contains(week) }, "\(other.calendar)")
        }
    }

    /// The Kotlin walk steps by calendar days; Foundation's by `.weekOfYear`, which Apple doesn't document across a
    /// skipped midnight. Both must land on the same first day, on every week every run walks.
    @Test("Given every walked week, when stepping back by weeks, then it lands on the day seven days at a time gives")
    func walkStepsByDays() throws {
        for item in WeeklyQuestContract.runCases {
            guard let birthText = item.birthDay else { continue }
            let zone = try ContractValues.zone(item.zone)
            let calendar = try ContractValues.calendar(zone: item.zone, firstWeekday: item.firstWeekday)
            let birthWeek = WeeklyQuest.week(
                containing: try CalendarDay(contract: birthText).start(in: zone), calendar: calendar
            )
            let first = WeeklyQuest.weekNumber(of: birthWeek, calendar: calendar)
            for date in try WeeklyQuestContract.weekDates(item) {
                let week = WeeklyQuest.week(containing: date, calendar: calendar)
                let number = WeeklyQuest.weekNumber(of: week, calendar: calendar)
                for past in first..<max(first, number) {
                    let stepped = try #require(calendar.date(byAdding: .weekOfYear, value: past - number, to: week.start))
                    #expect(CalendarDay(stepped, in: zone)
                        == CalendarDay(week.start, in: zone).adding(days: 7 * (past - number)), "\(item.name)")
                }
            }
        }
    }

    /// The weekly cards on offer in a week, as `WeeklyQuest` picks them: at the age on the week's first day, or on the
    /// birth day in the birth week.
    private func offered(
        _ catalog: ContentCatalog, item: WeeklyQuestContract.RunCase, weekStart: Date, zone: TimeZone
    ) -> [String] {
        guard let birthDay = item.birthDay.flatMap({ try? CalendarDay(contract: $0) }) else { return [] }
        let child = Child(name: "", birthDay: birthDay)
        let firstDay = CalendarDay(weekStart, in: zone)
        let day = birthDay > firstDay && birthDay < firstDay.adding(days: 7) ? birthDay : firstDay
        let age = child.age(on: day)
        guard !UnlockRules.isBeyondContent(catalog, age: age),
              let world = UnlockRules.currentWorld(in: catalog, age: age) else { return [] }
        let facts = FamilyFacts(hasPartner: item.family.hasPartner, hasOlderSibling: item.family.hasOlderSibling,
                                hasYoungerSibling: item.family.hasYoungerSibling)
        return UnlockRules.quests(for: world, in: catalog, age: age, family: facts).filter(\.isWeekly).map(\.id)
    }
}
