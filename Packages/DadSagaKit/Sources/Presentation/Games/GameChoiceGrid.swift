import DesignSystem
import SwiftUI

/// What he can choose: up to three to a row, fewer where a title wouldn't fit, and one under the other at the accessibility
/// text sizes.
struct GameChoiceGrid<ID: Hashable & Sendable>: View {
    let choices: [GameChoice<ID>]
    let onChoose: (ID) -> Void
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.verticalSizeClass) private var verticalSizeClass

    var body: some View {
        GameChoiceRows(mostInRow: dynamicTypeSize.isAccessibilitySize ? 1 : 3, spacing: DSSpacing.s) {
            ForEach(choices) { choice in
                button(choice) {
                    if dynamicTypeSize.isAccessibilitySize {
                        // Under its symbol where the two don't fit beside each other: no word is broken in half.
                        ViewThatFits(in: .horizontal) {
                            Label(choice.title, systemImage: choice.symbol).lineLimit(1)
                            VStack(spacing: DSSpacing.xs) {
                                Image(systemName: choice.symbol)
                                Text(choice.title).lineLimit(1).minimumScaleFactor(0.5)
                            }
                        }
                        .font(DSFont.headline)
                    } else {
                        // Beside its title on a phone on its side, where every row counts.
                        let parts = verticalSizeClass == .compact
                            ? AnyLayout(HStackLayout(spacing: DSSpacing.xs)) : AnyLayout(VStackLayout(spacing: DSSpacing.xs))
                        parts {
                            Image(systemName: choice.symbol).font(DSFont.symbol).frame(height: 26)
                            Text(choice.title).font(DSFont.subheadline).lineLimit(1).minimumScaleFactor(0.8)
                        }
                    }
                }
            }
        }
    }

    private func button(_ choice: GameChoice<ID>, @ViewBuilder label: () -> some View) -> some View {
        Button { onChoose(choice.id) } label: { label() }
            .buttonStyle(GameChoiceStyle(isCurrent: choice.isCurrent))
            .accessibilityAddTraits(choice.isCurrent ? .isSelected : [])
    }
}

extension EnvironmentValues {
    /// The game's screen has little height for its picture and its buttons.
    @Entry var isGameScreenShort = false
}

/// The fill, the outline and the words are one drawing: they change, press and move together as the panel makes room.
private struct GameChoiceStyle: ButtonStyle {
    let isCurrent: Bool
    @Environment(\.isGameScreenShort) private var isScreenShort

    func makeBody(configuration: Configuration) -> some View {
        let shape = RoundedRectangle(cornerRadius: DSRadius.card, style: .continuous)
        configuration.label
            .foregroundStyle(DSColor.accent)
            .padding(.vertical, isScreenShort ? DSSpacing.s : DSSpacing.m)
            .padding(.horizontal, DSSpacing.s)
            .frame(maxWidth: .infinity, minHeight: 44)
            .background(DSColor.textSecondary.opacity(0.15), in: shape)
            // Always there, so it never arrives apart from its button.
            .overlay { shape.strokeBorder(DSColor.accent, lineWidth: 2).opacity(isCurrent ? 1 : 0) }
            .contentShape(shape)
            .opacity(configuration.isPressed ? 0.6 : 1)
            .geometryGroup()
    }
}

/// Rows as wide as the panel, whose buttons share each row equally. None is left alone under a row of three.
private struct GameChoiceRows: Layout {
    let mostInRow: Int
    let spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.replacingUnspecifiedDimensions().width
        let heights = rows(of: subviews, in: width).map { height(of: $0, in: width) }
        return CGSize(width: width, height: heights.reduce(0, +) + spacing * CGFloat(max(0, heights.count - 1)))
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var top = bounds.minY
        for row in rows(of: subviews, in: bounds.width) {
            let size = CGSize(width: share(of: row, in: bounds.width), height: height(of: row, in: bounds.width))
            for (index, button) in row.enumerated() {
                let left = bounds.minX + CGFloat(index) * (size.width + spacing)
                button.place(at: CGPoint(x: left, y: top), proposal: ProposedViewSize(size))
            }
            top += size.height + spacing
        }
    }

    private func rows(of subviews: Subviews, in width: CGFloat) -> [Subviews.SubSequence] {
        let widest = subviews.map { $0.sizeThatFits(.unspecified).width }.max() ?? 0
        let inRow = (1...max(1, mostInRow)).last { count in
            count == 1 || (widest * CGFloat(count) + spacing * CGFloat(count - 1) <= width
                && (count < 3 || subviews.count % count != 1))
        } ?? 1
        return stride(from: 0, to: subviews.count, by: inRow).map { subviews[$0..<min($0 + inRow, subviews.count)] }
    }

    private func share(of row: Subviews.SubSequence, in width: CGFloat) -> CGFloat {
        (width - spacing * CGFloat(row.count - 1)) / CGFloat(row.count)
    }

    private func height(of row: Subviews.SubSequence, in width: CGFloat) -> CGFloat {
        let share = share(of: row, in: width)
        return row.map { $0.sizeThatFits(ProposedViewSize(width: share, height: nil)).height }.max() ?? 0
    }
}
