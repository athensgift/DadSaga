import DesignSystem
import SwiftUI

/// "When did it happen?" on a card's card-row: the date a quest or a boss is recorded for, today unless he picks
/// another day inside the window (ADR-0053 §3). Shared by the quest and boss sheets and the timeline's editor.
struct EntryDateRow: View {
    let window: EntryDateWindow
    @Binding var date: Date

    var body: some View {
        DateRow(label: window.label, date: $date, range: window.range)
            .font(DSFont.body)
            .foregroundStyle(DSColor.textPrimary)
            .padding(.horizontal, DSSpacing.m)
            .padding(.vertical, DSSpacing.s)
            .frame(minHeight: 50)
            .background(DSColor.surface, in: RoundedRectangle(cornerRadius: DSRadius.card, style: .continuous))
    }
}
