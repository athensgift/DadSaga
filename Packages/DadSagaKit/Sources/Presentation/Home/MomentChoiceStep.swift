import DesignSystem
import SwiftUI

/// The grid of firsts for a new moment (ADR-0104 §1). A tap opens the first's page; nothing is recorded until its Save.
struct MomentChoiceStep: View {
    /// The child's name.
    let title: String
    let options: [MomentOption]
    let onPick: (_ firstID: String) -> Void
    let onClose: () -> Void

    /// Grows with the text, so large sizes get fewer, wider tiles instead of words broken mid-word.
    @ScaledMetric(relativeTo: .caption) private var tileMinimumWidth: CGFloat = 104

    var body: some View {
        ScrollView {
            let columns = [GridItem(.adaptive(minimum: max(104, tileMinimumWidth)), spacing: DSSpacing.s)]
            LazyVGrid(columns: columns, spacing: DSSpacing.s) {
                ForEach(options) { option in
                    optionButton(option)
                }
            }
            .frame(maxWidth: readableWidth)
            .padding(DSSpacing.m)
            .frame(maxWidth: .infinity)
        }
        .background(DSColor.background)
        .navigationTitle(title)
        .toolbarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button(role: .close, action: onClose)
            }
        }
    }

    private func optionButton(_ option: MomentOption) -> some View {
        let shape = RoundedRectangle(cornerRadius: DSRadius.tile + 4, style: .continuous)
        return Button {
            onPick(option.id)
        } label: {
            VStack(spacing: DSSpacing.xs) {
                Text(option.emoji).font(DSFont.emoji)
                Text(option.title)
                    .font(DSFont.caption)
                    .foregroundStyle(DSColor.textPrimary)
                    .multilineTextAlignment(.center)
                    // Every word of a long first, on as many lines as it takes.
                    .fixedSize(horizontal: false, vertical: true)
            }
            // As tall as the row's tallest, so the tiles in a row line up.
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .padding(.vertical, DSSpacing.s)
            .padding(.horizontal, DSSpacing.xs)
            .background(DSColor.surface, in: shape)
            .contentShape(shape)
        }
        .buttonStyle(.plain)
    }
}
