import DesignSystem
import SwiftUI

/// "When did it happen?" on a card's card-row: the date a quest or a boss is recorded for, today unless he picks
/// another day inside the window (ADR-0053 §3). Shared by the quest and boss sheets and the timeline's editor.
struct EntryDateRow: View {
    let window: EntryDateWindow
    /// The day picked; `nil` while none was, which shows the window's last day, today.
    @Binding var picked: Date?

    init(window: EntryDateWindow, date: Binding<Date?>) {
        self.window = window
        _picked = date
    }

    /// For an entry that already has its own day.
    init(window: EntryDateWindow, date: Binding<Date>) {
        self.window = window
        _picked = Binding<Date?>(get: { date.wrappedValue }, set: { date.wrappedValue = $0 ?? date.wrappedValue })
    }

    var body: some View {
        DateRow(
            label: window.label,
            date: Binding(get: { picked ?? window.latest }, set: { picked = $0 }),
            range: window.range
        )
            .font(DSFont.body)
            .foregroundStyle(DSColor.textPrimary)
            .padding(.horizontal, DSSpacing.m)
            .padding(.vertical, DSSpacing.s)
            .frame(minHeight: 50)
            .background(DSColor.surface, in: RoundedRectangle(cornerRadius: DSRadius.card, style: .continuous))
    }
}
