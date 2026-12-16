import DesignSystem
import SwiftUI

/// A child's look on their card in "My family": a row closed at first, with the child as drawn now and a menu for each
/// part of the look under it (ADR-0131 §8). Closed, it is only its name: nothing points to it.
struct ChildLookEditor: View {
    let section: ChildLookSection
    let child: ChildDraft
    let stage: CompanionStage
    /// A row's id and the option chosen in it.
    let onSelectOption: (String, String) -> Void
    @State private var isOpen = false

    var body: some View {
        DisclosureGroup(isExpanded: $isOpen) {
            VStack(spacing: 0) {
                CompanionFigure(stage: stage, gender: child.gender, skin: child.skinTone, look: child.look, size: 120)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, DSSpacing.s)
                    .accessibilityHidden(true)
                LookMenuRows(rows: section.rows, onSelectOption: onSelectOption)
            }
        } label: {
            Text(section.title)
                .foregroundStyle(DSColor.textPrimary)
                .frame(maxWidth: .infinity, minHeight: 50, alignment: .leading)
                .contentShape(Rectangle())
        }
    }
}
