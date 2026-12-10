import Domain
import Foundation

/// The cases of `saga-storyboard.json`. Anna is born on 15 January 2022 and an entry is at noon UTC, a number of days
/// after that, unless a case says otherwise. The cards are the recorder's own (`catalog(worlds:)`): the fixture catalog
/// has too few bosses and firsts to fill a film.
enum SagaStoryboardCases {
    /// How the device rated a film's photos, and which it couldn't read.
    struct Choice {
        let name: String
        var ratings: [String: PhotoRating] = [:]
        var unreadable: Set<String> = []
    }

    struct Film {
        let name: String
        var worlds = SagaFilmCases.appWorlds
        var zone = "UTC"
        var child = SagaFilmCases.anna("2022-01-15")
        var events: [ProgressEvent] = []
        var period = SagaPeriod.everything
        var now = "2024-06-01T12:00:00Z"
        var choices: [Choice] = []
    }

    /// One quest, `q1`, bosses `b1` to `b40` and firsts `f1` to `f30`.
    static func catalog(worlds: [World]) -> ContentCatalog {
        let text = LocalizedText(el: "x", en: "x")
        return ContentCatalog(
            worlds: worlds,
            quests: [Quest(id: "q1", worldID: "w-cave", title: text, description: text, skill: .care, xp: 20, minAgeMonths: 0)],
            bosses: (1...40).map {
                BossFight(id: "b\($0)", worldID: "w-cave", title: text, intro: text, guide: [], badge: text, skill: .care,
                          xp: 100, minAgeMonths: 0)
            },
            firsts: (1...30).map { FirstMoment(id: "f\($0)", order: $0, emoji: "x", title: text, xp: 30, companionTrait: nil) }
        )
    }

    static let all = scenes + halves + lengths + periods + zones + choices

    // MARK: Scenes

    private static let scenes: [Film] = [
        Film(name: "twoParentsInTwoWorlds", events: [
            boss(1, 1, day: 300), quest(2, day: 60, "p1"), quest(3, day: 90), first(4, 1, day: 150),
            first(5, 1, day: 140, author: SagaCases.partner), boss(6, 1, day: 310, author: SagaCases.partner),
            boss(7, 1, day: 320), quest(8, day: 100, "p2", author: SagaCases.partner)
        ]),
        Film(name: "othersLeftOut", events: [
            first(1, 1, day: 330, "p1"), first(2, 2, day: 100, child: SagaCases.secondChild), first(3, 99, day: 100),
            first(4, 3, day: 365), first(5, 1, day: 340)
        ], period: .year(1)),
        Film(name: "furtherPhotos", events: [
            first(1, 1, day: 60, "a1", "a2", "a3", "a4", "a5"), quest(2, day: 90, "b1", "b2"),
            boss(3, 1, day: 91, "c1", "c2", "c3")
        ]),
        Film(name: "twoEntriesInAWorld", events: [
            first(1, 1, day: 10), first(2, 2, day: 280), first(3, 3, day: 281), first(4, 4, day: 750)
        ]),
        // The family's first is the earlier capture, in another year: the later one is in no film.
        Film(name: "aFirstCapturedAgainAYearLater", events: [first(1, 1, day: 100), first(2, 1, day: 400), boss(3, 1, day: 410)],
             period: .year(2)),
        // An entry from before the first world has none, and no chapter card.
        Film(name: "noWorldBeforeBirth", worlds: [SagaFilmCases.world("w-a", 1, 0, 8), SagaFilmCases.world("w-b", 2, 9, nil)],
             events: [first(1, 1, day: -20), first(2, 2, day: 20), first(3, 3, day: 300)]),
        Film(name: "oneWorldAndNoneBeforeBirth", worlds: [SagaFilmCases.world("w-a", 1, 0, 8)],
             events: [first(1, 1, day: -20), first(2, 2, day: 20)])
    ]

    // MARK: Rounding

    /// How many are thinned and how many fit, in the films whose places fall on halves that rounding to even would move.
    static let halfCounts: [String: (count: Int, keep: Int)] = [
        "questsOnAHalf": (46, 31), "furtherPhotosOnAHalf": (19, 13), "bossesOnAHalf": (34, 23),
        "bossesWithPhotosBeforeFirsts": (30, 21)
    ]

    private static let halves: [Film] = [
        Film(name: "questsOnAHalf", events: (1...46).map { quest($0, day: $0, "p\($0)") } + [first(47, 1, day: 47)]),
        Film(name: "furtherPhotosOnAHalf", events: (1...19).map { quest($0, day: $0, "c\($0)", "p\($0)") }),
        // 23 bosses end the film at exactly 90 seconds, which fits.
        Film(name: "bossesOnAHalf", events: (1...34).map { boss($0, $0, day: $0) })
    ]

    // MARK: Length

    private static let lengths: [Film] = [
        Film(name: "questsThinnedAcrossWorlds", events: (1...60).map { quest($0, day: $0 * 14, "p\($0)") }),
        Film(name: "quietBossesAfterQuests", events: (1...30).map { boss($0, $0, day: 30 + $0) }
            + [boss(31, 40, day: 90, "p1"), quest(32, day: 60, "p2")]),
        Film(name: "bossesWithPhotosBeforeFirsts", events: (1...30).map { boss($0, $0, day: 30 + $0, "p\($0)") }
            + [first(31, 1, day: 90, "p31")]),
        Film(name: "firstsWithPhotosShortened", events: (1...21).map { first($0, $0, day: $0 * 30, "p\($0)") }
            + [quest(22, day: 31, "p22")]),
        Film(name: "firstsShareTheTimeLeft", events: (1...14).map { first($0, $0, day: $0, "p\($0)") }
            + (15...20).map { first($0, $0, day: $0) }),
        Film(name: "firstsPastTheLength", events: (1...30).map { first($0, $0, day: $0 * 7, "p\($0)") })
    ]

    // MARK: Periods

    private static let periods: [Film] = [
        Film(name: "nothingInAYear", period: .year(1)),
        Film(name: "aYearLeftBehind", events: [first(1, 1, day: 400)], period: .year(2)),
        Film(name: "onTheBirthday", period: .year(2), now: "2024-01-15T00:00:00Z"),
        Film(name: "aYearStillGoing", events: [first(1, 1, day: 740)], period: .year(3)),
        Film(name: "aYearNotStarted", period: .year(4)),
        Film(name: "aWorldLeftBehind", events: [first(1, 1, day: 60), first(2, 2, day: 300)], period: .world(id: "w-cave")),
        Film(name: "anOpenWorld", worlds: [SagaFilmCases.world("w-a", 1, 0, 8), SagaFilmCases.world("w-b", 2, 9, nil)],
             period: .world(id: "w-b")),
        Film(name: "everythingFromTheBirth", events: [first(1, 1, day: 60)]),
        Film(name: "everythingFromAnEarlierEntry", events: [first(1, 1, day: -80), first(2, 2, day: 60)]),
        Film(name: "theWorldBeforeBirth", events: [first(1, 1, day: -80), first(2, 2, day: 60)], period: .world(id: "w-harbour")),
        Film(name: "theWorldBeforeBirthWithNothing", period: .world(id: "w-harbour")),
        Film(name: "birthDayAhead", child: SagaFilmCases.anna("2024-07-01")),
        Film(name: "notBorn", child: SagaFilmCases.anna(nil), events: [first(1, 1, day: 60)]),
        Film(name: "notBornWithNothing", child: SagaFilmCases.anna(nil))
    ]

    /// 00:30 on 10 June in Athens is still 9 June in UTC: after the birth in one zone, before it in the other. A year
    /// that ends at midnight in Los Angeles ends on the birthday in UTC, when the child is a month older.
    private static let zones: [Film] = ["Europe/Athens", "UTC"].map { zone in
        Film(name: "bornTodayInAthens \(zone)", zone: zone, child: SagaFilmCases.anna("2023-06-10"), events: [
            entry(1, .first(id: "f1"), at: "2023-06-09T21:30:00Z"), entry(2, .first(id: "f2"), at: "2023-06-08T21:30:00Z"),
            entry(3, .first(id: "f3"), at: "2023-06-20T12:00:00Z")
        ], now: "2023-07-20T12:00:00Z")
    } + [Film(name: "aYearInLosAngeles", zone: "America/Los_Angeles", period: .year(1))]

    // MARK: Photos chosen

    private static let choices: [Film] = [
        Film(name: "fourFurtherPhotosForThreePlaces", events: [first(1, 1, day: 0, "cover", "a", "b", "c", "d")], choices: [
            Choice(name: "unrated"),
            Choice(name: "bestThree", ratings: rated(0.9, -0.5, 0.1, 0.4)),
            Choice(name: "utilityGoesFirst", ratings: rated(0.9, -0.5, 0.1, 0.4, utility: "a")),
            Choice(name: "equal", ratings: rated(0.2, 0.2, 0.2, 0.2)),
            Choice(name: "equalButOneUtility", ratings: rated(0.2, 0.2, 0.2, 0.2, utility: "b")),
            Choice(name: "oneUnrated", ratings: rated(-1, -1, 1)),
            // Swift holds 0 and -0 equal: one score for all, or a tie that goes to the dad's order.
            Choice(name: "zeros", ratings: rated(-0.0, 0, 0, 0)),
            Choice(name: "zerosTiedForTheLastPlace", ratings: rated(1, 0.5, -0.0, 0)),
            Choice(name: "unreadable", unreadable: ["b"]),
            Choice(name: "unreadableRatedBest", ratings: rated(1, -0.5, 0.1, 0.4), unreadable: ["a"]),
            Choice(name: "twoUnreadable", ratings: rated(1, -0.5, 0.1, 0.4), unreadable: ["a", "c"]),
            Choice(name: "noneReadable", unreadable: ["cover", "a", "b", "c", "d"])
        ]),
        Film(name: "onePlaceOrNone", events: (1...15).map { first($0, $0, day: $0, "a\($0)", "b\($0)", "c\($0)", "d\($0)") },
             choices: [
                Choice(name: "theLastIsBest", ratings: Dictionary(uniqueKeysWithValues: (1...15).flatMap { day in
                    [("b\(day)", -0.5), ("c\(day)", 0), ("d\(day)", 0.5)].map { ($0, PhotoRating(score: $1, isUtility: false)) }
                })),
                Choice(name: "theFirstIsUnreadable", unreadable: Set((1...15).map { "b\($0)" })),
                // A photo that can't be read has no rating, and the others are still chosen among.
                Choice(name: "theFirstIsUnreadableTheOthersRated", ratings: Dictionary(uniqueKeysWithValues: (1...15).flatMap {
                    [("c\($0)", PhotoRating(score: 0, isUtility: false)), ("d\($0)", PhotoRating(score: 0.5, isUtility: false))]
                }), unreadable: Set((1...15).map { "b\($0)" }))
             ]),
        // The sixth shows c and d: b steps in for c, and plays before d.
        Film(name: "twoPlacesForThree", events: (1...7).map { first($0, $0, day: $0, "a\($0)", "b\($0)", "c\($0)", "d\($0)") },
             choices: [Choice(name: "steppingInBeforeOneThatStays", unreadable: ["c6"])]),
        Film(name: "threeWorlds", events: [
            first(1, 1, day: 0, "first"), quest(2, day: 300, "cover", "a"), quest(3, day: 310, "gone"), quest(4, day: 800, "last")
        ], choices: [
            Choice(name: "nothingShownAlone", unreadable: ["first", "elsewhere"]),
            Choice(name: "aCoverWithAFurtherPhoto", unreadable: ["cover"]),
            Choice(name: "theMiddleWorld", unreadable: ["cover", "a", "gone"]),
            Choice(name: "oneWorldLeft", unreadable: ["cover", "a", "gone", "last"])
        ])
    ]

    // MARK: Values

    /// The ratings of `a`, `b`, `c` and `d`, in order.
    private static func rated(_ scores: Double..., utility: String? = nil) -> [String: PhotoRating] {
        Dictionary(uniqueKeysWithValues: zip(["a", "b", "c", "d"], scores).map { id, score in
            (id, PhotoRating(score: score, isUtility: id == utility))
        })
    }

    private static func quest(_ number: Int, day: Int, _ photos: String..., author: UUID = SagaCases.dad) -> ProgressEvent {
        entry(number, .quest(id: "q1"), at: noon(day), photos: photos, author: author)
    }

    private static func boss(
        _ number: Int, _ card: Int, day: Int, _ photos: String..., author: UUID = SagaCases.dad
    ) -> ProgressEvent {
        entry(number, .boss(id: "b\(card)"), at: noon(day), photos: photos, author: author)
    }

    private static func first(
        _ number: Int, _ card: Int, day: Int, _ photos: String..., child: UUID = SagaCases.firstChild,
        author: UUID = SagaCases.dad
    ) -> ProgressEvent {
        entry(number, .first(id: "f\(card)"), at: noon(day), photos: photos, child: child, author: author)
    }

    private static func noon(_ day: Int) -> String {
        let date = SagaCases.instant("2022-01-15T12:00:00Z").addingTimeInterval(TimeInterval(day) * 86_400)
        return date.formatted(.iso8601)
    }

    private static func entry(
        _ number: Int, _ kind: ProgressEvent.Kind, at date: String, photos: [String] = [],
        child: UUID = SagaCases.firstChild, author: UUID = SagaCases.dad
    ) -> ProgressEvent {
        ProgressEvent(id: SagaCases.numbered(0x700 + number), authorID: author, kind: kind, childID: child,
                      date: SagaCases.instant(date), photoIDs: photos)
    }
}
