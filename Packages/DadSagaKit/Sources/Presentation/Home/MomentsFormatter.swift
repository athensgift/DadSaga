import Application
import Domain
import Foundation
import Localization

/// Builds the legendary-moment parts of home: the section, the grid, a first's page and the traits they give a child.
struct MomentsFormatter {
    let strings: HomeStrings
    let locale: Locale
    /// For the start of the child's birth day: a moment can't be dated before it.
    let timeZone: TimeZone

    /// Every captured moment, a retired first's too; "complete" once every first that can be offered at this age is
    /// captured (ADR-0053 §3, §6).
    func section(for child: Child, age: ChildAge, catalog: ContentCatalog, moments: FamilyMoments) -> MomentsSection {
        let captured = moments.capturedFirstIDs(for: child.id)
        let moments = moments.moments(for: child.id)
        let viewer = PhotoViewerLabels(locale: locale)
        return MomentsSection(
            title: strings.text("Legendary moments"),
            progress: "\(moments.count)",
            addTitle: strings.text("Capture a moment"),
            cards: moments.map { card($0, viewer: viewer) },
            emptyText: age == .beforeBirth
                ? strings.text("The day you found out, the first picture… Capture them here.")
                : strings.text("First smile, first steps… Capture them here when they happen."),
            isComplete: UnlockRules.firsts(in: catalog, age: age).allSatisfy { captured.contains($0.id) },
            viewer: viewer
        )
    }

    /// The grid for a new moment: the firsts that can be offered at this age and aren't captured yet (ADR-0104 §1).
    func capture(for child: Child, age: ChildAge, catalog: ContentCatalog, moments: FamilyMoments) -> MomentCapture {
        let captured = moments.capturedFirstIDs(for: child.id)
        let firsts = UnlockRules.firsts(in: catalog, age: age).filter { !captured.contains($0.id) }.map { first in
            MomentOption(id: first.id, emoji: first.emoji, title: first.title.resolved(for: locale))
        }
        return MomentCapture(id: UUID(), childID: child.id, title: child.name, firsts: firsts, page: nil)
    }

    /// A first's page before it is recorded: dated now, from its earliest day, its photos free to date it (ADR-0104 §2).
    func newPage(_ first: FirstMoment, for child: Child, now: Date) -> MomentDetails {
        page(
            .new(firstID: first.id),
            first: first,
            date: now,
            note: "",
            photoIDs: [],
            earliestDate: earliestDate(of: first, for: child, now: now),
            now: now
        )
    }

    /// A recorded first's page, opened to edit.
    func details(_ moment: CapturedMoment, for child: Child, now: Date) -> MomentDetails {
        page(
            .recorded(
                momentID: moment.eventID,
                deletion: .entry(
                    id: moment.eventID,
                    hasPhotos: !moment.photoIDs.isEmpty,
                    hasNote: moment.note != nil,
                    strings: strings.strings
                )
            ),
            first: moment.first,
            date: moment.date,
            note: moment.note ?? "",
            photoIDs: moment.photoIDs,
            earliestDate: min(earliestDate(of: moment.first, for: child, now: now), moment.date),
            now: now
        )
    }

    // swiftlint:disable:next function_parameter_count
    private func page(
        _ entry: MomentDetails.Entry,
        first: FirstMoment,
        date: Date,
        note: String,
        photoIDs: [String],
        earliestDate: Date,
        now: Date
    ) -> MomentDetails {
        MomentDetails(
            entry: entry,
            title: "\(first.emoji) \(first.title.resolved(for: locale))",
            date: date,
            note: note,
            photoIDs: photoIDs,
            dateLabel: dateLabel,
            earliestDate: earliestDate,
            latestDate: now,
            photosMayDate: photoIDs.isEmpty,
            dateFromPhoto: strings.text("Date from your photo"),
            notePlaceholder: strings.text("What happened? (optional)"),
            saveTitle: strings.text("Save"),
            labels: MomentLabels(
                journal: JournalLabels(locale: locale),
                delete: strings.text("Delete moment"),
                locale: locale
            )
        )
    }

    private var dateLabel: String { strings.text("When did it happen?") }

    /// The start of the first's earliest day (`UnlockRules.earliestDay`), for the date picker.
    private func earliestDate(of first: FirstMoment, for child: Child, now: Date) -> Date {
        let today = CalendarDay(now, in: timeZone)
        return UnlockRules.earliestDay(for: first, child: child, today: today)?.start(in: timeZone) ?? .distantPast
    }

    /// Visible changes earned by the child's captured firsts.
    func traits(for child: Child, catalog: ContentCatalog, moments: FamilyMoments) -> Set<CompanionTrait> {
        let captured = moments.capturedFirstIDs(for: child.id)
        return Set(
            catalog.firsts
                .filter { captured.contains($0.id) }
                .compactMap { $0.companionTrait.flatMap(CompanionTrait.init(content:)) }
        )
    }

    private func card(_ moment: CapturedMoment, viewer: PhotoViewerLabels) -> MomentCardModel {
        let date = moment.date.formatted(Date.FormatStyle(date: .abbreviated, time: .omitted).locale(locale))
        return MomentCardModel(
            id: moment.eventID,
            title: "\(moment.first.emoji) \(moment.first.title.resolved(for: locale))",
            subtitle: [date, moment.note].compactMap(\.self).joined(separator: " · "),
            photoIDs: moment.photoIDs,
            photoCount: viewer.photoCount(moment.photoIDs.count)
        )
    }
}
