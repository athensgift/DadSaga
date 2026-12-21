import Domain
import Foundation
import Localization

extension TimelineViewModel {
    /// A quest's or a boss's date, note and photos, open for editing.
    func journalEditor(for entry: TimelineEntry, title: String, worldID: String) -> JournalEditor {
        JournalEditor(
            id: entry.id,
            title: title,
            date: entry.date,
            // The same days as when it was recorded; its own day stays in them.
            dateWindow: EntryDateWindow(
                label: strings.text("When did it happen?"),
                beforeBirth: beforeBirthWorldIDs.contains(worldID),
                child: children.first { $0.id == entry.childID },
                current: entry.date, now: now(), timeZone: calendar.timeZone
            ),
            note: entry.note ?? "",
            photoIDs: entry.photoIDs,
            labels: JournalLabels(locale: locale),
            saveTitle: strings.text("Save")
        )
    }
}
