import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation

/// The cases of `saga-film-rules.json`. The fixture's worlds: `w0-dock` (once `w0-pier`) before birth, `w1-nest` for
/// months 0–5 and `w2-trail` for 6–11, so `w2-trail` ends on the first birthday. Only past clock changes.
enum SagaFilmCases {
    /// A child at one moment.
    struct Moment {
        let name: String
        var worlds: [World]?
        var zone = "UTC"
        let child: Child
        var events: [ProgressEvent] = []
        let now: String
    }

    struct Look {
        let now: String
        var answered: [String] = []
    }

    /// A family, in its order, looked at on several moments.
    struct Family {
        let name: String
        var worlds: [World]?
        var zone = "UTC"
        let children: [Child]
        let events: [ProgressEvent]
        let looks: [Look]
    }

    // MARK: Periods

    static let intervals: [Moment] = [
        Moment(name: "firstBirthday", child: anna("2024-01-15"), now: "2025-01-15T00:00:00Z"),
        Moment(name: "aSecondBeforeTheBirthday", child: anna("2024-01-15"), now: "2025-01-14T23:59:59Z"),
        Moment(name: "threeYears", child: anna("2021-01-31"), now: "2024-06-01T12:00:00Z"),
        Moment(name: "leapDay", child: anna("2020-02-29"), now: "2024-06-01T12:00:00Z"),
        Moment(name: "notBorn", child: anna(nil), now: "2025-01-15T12:00:00Z"),
        Moment(name: "birthDayAhead", child: anna("2025-02-01"), now: "2025-01-15T12:00:00Z"),
        Moment(name: "theAppsWorlds", worlds: appWorlds, child: anna("2021-01-15"), now: "2024-06-01T12:00:00Z"),
        Moment(name: "openAndReversedWorlds", worlds: [world("w-open", 1, 0, nil), world("w-reversed", 2, 10, 4)],
               child: anna("2024-01-15"), now: "2025-09-15T12:00:00Z"),
        Moment(name: "athens", zone: "Europe/Athens", child: anna("2022-09-28"), now: "2025-09-28T12:00:00Z"),
        Moment(name: "skippedMidnight", zone: "America/Sao_Paulo", child: anna("2017-11-04"), now: "2018-11-04T03:00:00Z")
    ]

    static let available: [Moment] = [
        Moment(name: "noEntries", child: anna("2022-01-15"), now: "2024-03-15T12:00:00Z"),
        Moment(name: "everyStretch", worlds: appWorlds, child: anna("2022-01-15"),
               events: [entry(1, "2022-04-15T12:00:00Z"), entry(2, "2023-03-15T12:00:00Z"), entry(3, "2024-02-15T12:00:00Z")],
               now: "2024-03-15T12:00:00Z"),
        Moment(name: "emptyStretchesLeftOut", worlds: appWorlds, child: anna("2022-01-15"),
               events: [entry(1, "2022-04-15T12:00:00Z"), entry(2, "2023-03-15T12:00:00Z", child: SagaCases.secondChild),
                        entry(3, "2024-02-15T12:00:00Z", .quest(id: "q-gone"))],
               now: "2024-03-15T12:00:00Z"),
        Moment(name: "partnersEntryOnly", child: anna("2022-01-15"),
               events: [entry(1, "2023-03-15T12:00:00Z", author: SagaCases.partner)], now: "2024-03-15T12:00:00Z"),
        Moment(name: "aFirstByBothIsTheEarlier", child: anna("2022-01-15"),
               events: [entry(1, "2023-03-15T12:00:00Z", .first(id: "f-smile")),
                        entry(2, "2022-04-15T12:00:00Z", .first(id: "f-smile"), author: SagaCases.partner)],
               now: "2024-03-15T12:00:00Z"),
        Moment(name: "aBossByBothIsEachOnes", child: anna("2022-01-15"),
               events: [entry(1, "2023-03-15T12:00:00Z", .boss(id: "b-w1-nights")),
                        entry(2, "2022-04-15T12:00:00Z", .boss(id: "b-w1-nights"), author: SagaCases.partner),
                        entry(3, "2024-02-15T12:00:00Z", .boss(id: "b-w1-nights"))],
               now: "2024-03-15T12:00:00Z"),
        Moment(name: "formerCardID", child: anna("2022-01-15"),
               events: [entry(1, "2022-04-15T12:00:00Z", .quest(id: "q-w1-older"))], now: "2024-03-15T12:00:00Z"),
        Moment(name: "aSecondBeforeTheBirthday", child: anna("2022-01-15"), events: [entry(1, "2023-01-14T23:59:59Z")],
               now: "2024-03-15T12:00:00Z"),
        Moment(name: "onTheBirthday", child: anna("2022-01-15"), events: [entry(1, "2023-01-15T00:00:00Z")],
               now: "2024-03-15T12:00:00Z"),
        Moment(name: "notBorn", child: anna(nil), events: [entry(1, "2025-01-05T12:00:00Z", .first(id: "f-news"))],
               now: "2025-01-15T12:00:00Z"),
        // 00:30 on 10 June in Athens is still 9 June in UTC: after the birth in one zone, before it in the other.
        Moment(name: "bornTodayInAthens", zone: "Europe/Athens", child: anna("2025-06-10"),
               events: [entry(1, "2025-06-09T21:30:00Z")], now: "2025-07-20T12:00:00Z"),
        Moment(name: "bornTomorrowInUTC", child: anna("2025-06-10"), events: [entry(1, "2025-06-09T21:30:00Z")],
               now: "2025-07-20T12:00:00Z")
    ]

    // MARK: Offers

    static let offers = days + beforeBirth + families + zones

    private static let days: [Family] = [
        // ADR-0078: `w2-trail` ends on the first birthday, and its entry is in both films.
        Family(name: "birthdayBeforeAWorldsEnd", children: [anna("2024-01-15")], events: [entry(1, "2024-09-01T12:00:00Z")],
               looks: [
                Look(now: "2025-01-14T23:59:59Z"), Look(now: "2025-01-15T00:00:00Z"),
                Look(now: "2025-01-15T00:00:00Z", answered: [annas("birthday/1")]),
                Look(now: "2025-01-15T00:00:00Z", answered: [annas("world/w2-trail")]),
                Look(now: "2025-01-15T00:00:00Z", answered: [annas("birthday/1").lowercased()]),
                Look(now: "2025-02-13T23:59:59Z"), Look(now: "2025-02-14T00:00:00Z")
               ]),
        Family(name: "worldsEnd", children: [anna("2024-01-15")], events: [entry(1, "2024-03-01T12:00:00Z")], looks: [
            Look(now: "2024-07-14T23:59:59Z"), Look(now: "2024-07-15T00:00:00Z"), Look(now: "2024-08-13T23:59:59Z"),
            Look(now: "2024-08-14T00:00:00Z")
        ]),
        Family(name: "worldsEndWithNoBirthdayFilm", worlds: appWorlds, children: [anna("2022-01-15")],
               events: [entry(1, "2022-11-20T12:00:00Z")], looks: [Look(now: "2024-01-15T00:00:00Z")]),
        Family(name: "secondBirthdayBeforeAWorldsEnd", worlds: appWorlds, children: [anna("2022-01-15")],
               events: [entry(1, "2022-11-20T12:00:00Z"), entry(2, "2023-09-20T12:00:00Z")],
               looks: [Look(now: "2024-01-15T00:00:00Z"),
                       Look(now: "2024-01-15T00:00:00Z", answered: [annas("birthday/2")])]),
        // The world ends 28 days after the birthday, whose own days aren't over.
        Family(name: "aWorldsEndTwentyEightDaysLater", worlds: [world("w-long", 1, 0, 12), world("w-next", 2, 13, 20)],
               children: [anna("2024-02-01")], events: [entry(1, "2024-06-01T12:00:00Z")], looks: [
                Look(now: "2025-02-28T23:59:59Z"), Look(now: "2025-03-01T00:00:00Z"),
                Look(now: "2025-03-01T00:00:00Z", answered: [annas("world/w-long")])
               ]),
        Family(name: "twoWorldsEndOnOneDay", worlds: [world("w-a", 2, 2, 5), world("w-b", 1, 0, 5)],
               children: [anna("2024-01-15")], events: [entry(1, "2024-04-01T12:00:00Z")],
               looks: [Look(now: "2024-07-15T00:00:00Z")]),
        Family(name: "openEndedWorld", worlds: [world("w-open", 1, 0, nil)], children: [anna("2022-01-15")],
               events: [entry(1, "2022-04-01T12:00:00Z"), entry(2, "2024-04-01T12:00:00Z")],
               looks: [Look(now: "2022-10-15T12:00:00Z"), Look(now: "2023-01-15T12:00:00Z"),
                       Look(now: "2024-01-15T12:00:00Z"), Look(now: "2025-01-15T12:00:00Z")]),
        Family(name: "bornOnALeapDay", children: [anna("2024-02-29")], events: [entry(1, "2024-10-01T12:00:00Z")],
               looks: [Look(now: "2025-02-27T23:59:59Z"), Look(now: "2025-02-28T00:00:00Z")]),
        Family(name: "aWorldsEndInAShorterMonth", children: [anna("2024-08-31")], events: [entry(1, "2024-10-01T12:00:00Z")],
               looks: [Look(now: "2025-02-27T23:59:59Z"), Look(now: "2025-02-28T00:00:00Z")])
    ]

    private static let beforeBirth: [Family] = [
        Family(name: "birthDay", children: [anna("2025-03-10")],
               events: [entry(1, "2025-03-09T23:59:59Z", .first(id: "f-news"))], looks: [
                Look(now: "2025-03-09T23:59:59Z"), Look(now: "2025-03-10T00:00:00Z"),
                Look(now: "2025-03-10T00:00:00Z", answered: [annas("world/w0-dock")]),
                Look(now: "2025-03-10T00:00:00Z", answered: [annas("world/w0-pier")])
               ]),
        Family(name: "onlyAnEntryOnTheBirthDay", children: [anna("2025-03-10")], events: [entry(1, "2025-03-10T00:00:00Z")],
               looks: [Look(now: "2025-03-10T10:00:00Z")]),
        Family(name: "notBorn", children: [anna(nil)], events: [entry(1, "2025-01-05T12:00:00Z", .first(id: "f-news"))],
               looks: [Look(now: "2025-03-10T10:00:00Z")])
    ]

    private static let families: [Family] = {
        let twins = [anna("2024-01-15"), niko("2024-01-15")]
        let both = [entry(1, "2024-09-01T12:00:00Z"), entry(2, "2024-10-01T12:00:00Z", child: SagaCases.secondChild)]
        let twinLooks = [[], [annas("birthday/1")], [nikos("birthday/1")], [annas("birthday/1"), nikos("birthday/1")]]
            .map { Look(now: "2025-01-18T12:00:00Z", answered: $0) }
        let siblings = [niko("2024-01-05"), anna("2024-01-15")]
        return [
            Family(name: "noChildren", children: [], events: both, looks: [Look(now: "2025-01-18T12:00:00Z")]),
            Family(name: "twins", children: twins, events: both, looks: twinLooks),
            Family(name: "twinsTheOtherWay", children: twins.reversed(), events: both, looks: twinLooks),
            Family(name: "tenDaysApart", children: siblings, events: both, looks: [
                Look(now: "2025-01-14T12:00:00Z"), Look(now: "2025-01-15T12:00:00Z"),
                Look(now: "2025-01-15T12:00:00Z", answered: [annas("birthday/1")])
            ]),
            // The birthday comes first only within one child: between children, the family's order.
            Family(name: "aWorldsEndAndASiblingsBirthday", children: [niko("2024-07-15"), anna("2024-01-15")], events: both,
                   looks: [[], [nikos("world/w1-nest")]].map { Look(now: "2025-01-15T12:00:00Z", answered: $0) }),
            Family(name: "partnersEntryOnly", children: [anna("2024-01-15")],
                   events: [entry(1, "2024-09-01T12:00:00Z", author: SagaCases.partner)],
                   looks: [Look(now: "2025-01-15T12:00:00Z")]),
            Family(name: "theNewerHasNoEntry", children: siblings, events: [both[1]],
                   looks: [Look(now: "2025-01-15T12:00:00Z")])
        ]
    }()

    /// A first birthday across a clock change, at a midnight skipped or repeated, and the same child in two zones.
    private static let zones: [Family] = [
        zoned("Europe/Athens", born: "2024-09-28", [
            "2025-09-27T20:59:59Z", "2025-09-27T21:00:00Z", "2025-10-27T21:00:00Z", "2025-10-27T21:59:59Z",
            "2025-10-27T22:00:00Z"
        ]),
        zoned("Europe/Athens", born: "2024-03-10", [
            "2025-03-09T21:59:59Z", "2025-03-09T22:00:00Z", "2025-04-08T20:59:59Z", "2025-04-08T21:00:00Z"
        ]),
        zoned("America/Sao_Paulo", born: "2017-11-04", ["2018-11-04T02:59:59Z", "2018-11-04T03:00:00Z"]),
        zoned("America/Havana", born: "2024-11-02", ["2025-11-02T03:59:59Z", "2025-11-02T04:00:00Z"]),
        zoned("America/Los_Angeles", born: "2024-03-15", [
            "2025-03-14T11:00:00Z", "2025-03-15T06:59:59Z", "2025-03-15T07:00:00Z"
        ]),
        zoned("Pacific/Auckland", born: "2024-03-15", ["2025-03-14T10:59:59Z", "2025-03-14T11:00:00Z"])
    ]

    private static func zoned(_ zone: String, born: String, _ looks: [String]) -> Family {
        let child = anna(born)
        guard let entryDay = child.day(atMonths: 8) else { preconditionFailure(born) }
        return Family(name: "\(zone) \(born)", zone: zone, children: [child],
                      events: [entry(1, "\(entryDay.contractText)T12:00:00Z")], looks: looks.map { Look(now: $0) })
    }

    static let occasionIDs: [(id: String, childID: UUID)] = [
        (annas("birthday/1"), SagaCases.firstChild), (annas("world/w0-pier"), SagaCases.firstChild),
        (annas("birthday/1"), SagaCases.secondChild), (annas("birthday/1").lowercased(), SagaCases.firstChild),
        (SagaCases.firstChild.uuidString, SagaCases.firstChild), ("", SagaCases.firstChild)
    ]

    // MARK: Values

    /// The app's ages (ADR-0078): the second birthday is the day `w-plains` ends.
    private static let appWorlds = [
        World(id: "w-harbour", order: 0, title: text, tagline: text, span: .beforeBirth), world("w-cave", 1, 0, 8),
        world("w-plains", 2, 9, 23), world("w-no", 3, 24, 41), world("w-why", 4, 42, 71)
    ]

    private static let text = LocalizedText(el: "x", en: "x")

    private static func world(_ id: String, _ order: Int, _ min: Int, _ max: Int?) -> World {
        World(id: id, order: order, title: text, tagline: text, span: .months(min: min, max: max))
    }

    private static func anna(_ birthDay: String?) -> Child { child(SagaCases.firstChild, "Άννα", birthDay) }

    private static func niko(_ birthDay: String?) -> Child { child(SagaCases.secondChild, "Νίκος", birthDay) }

    private static func child(_ id: UUID, _ name: String, _ birthDay: String?) -> Child {
        let day = birthDay.flatMap { try? CalendarDay(contract: $0) }
        guard (day == nil) == (birthDay == nil) else { preconditionFailure(birthDay ?? "") }
        return Child(id: id, name: name, birthDay: day)
    }

    private static func annas(_ occasion: String) -> String { "\(SagaCases.firstChild.uuidString)/\(occasion)" }

    private static func nikos(_ occasion: String) -> String { "\(SagaCases.secondChild.uuidString)/\(occasion)" }

    private static func entry(
        _ number: Int, _ date: String, _ kind: ProgressEvent.Kind = .quest(id: "q-w1-rock"),
        child: UUID = SagaCases.firstChild, author: UUID = SagaCases.dad
    ) -> ProgressEvent {
        ProgressEvent(id: SagaCases.numbered(0x600 + number), authorID: author, kind: kind, childID: child,
                      date: SagaCases.instant(date))
    }
}
