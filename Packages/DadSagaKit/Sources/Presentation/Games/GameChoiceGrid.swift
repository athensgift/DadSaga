import DesignSystem
import SwiftUI

/// A button for one of the things he can do in a game.
public struct GameChoice<ID: Hashable & Sendable>: Equatable, Identifiable, Sendable {
    public let id: ID
    public let title: String
    public let symbol: String
    /// He is doing it now.
    public let isCurrent: Bool
}

/// What he can choose, three to a row, or one under the other at the accessibility text sizes.
struct GameChoiceGrid<ID: Hashable & Sendable>: View {
    let choices: [GameChoice<ID>]
    let onChoose: (ID) -> Void
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var rows: [ArraySlice<GameChoice<ID>>] {
        stride(from: 0, to: choices.count, by: 3).map { choices[$0..<min($0 + 3, choices.count)] }
    }

    var body: some View {
        VStack(spacing: DSSpacing.s) {
            if dynamicTypeSize.isAccessibilitySize {
                ForEach(choices) { choice in
                    button(choice) {
                        Label(choice.title, systemImage: choice.symbol).font(DSFont.headline)
                    }
                }
            } else {
                ForEach(rows, id: \.first?.id) { row in
                    HStack(spacing: DSSpacing.s) {
                        ForEach(row) { choice in
                            button(choice) {
                                VStack(spacing: DSSpacing.xs) {
                                    Image(systemName: choice.symbol).font(DSFont.symbol).frame(height: 26)
                                    Text(choice.title).font(DSFont.subheadline).lineLimit(1).minimumScaleFactor(0.8)
                                }
                            }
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

/// The fill, the outline and the words are one drawing: they change, press and move together as the panel makes room.
private struct GameChoiceStyle: ButtonStyle {
    let isCurrent: Bool

    func makeBody(configuration: Configuration) -> some View {
        let shape = RoundedRectangle(cornerRadius: DSRadius.card, style: .continuous)
        configuration.label
            .foregroundStyle(DSColor.accent)
            .padding(.vertical, DSSpacing.m)
            .padding(.horizontal, DSSpacing.s)
            .frame(maxWidth: .infinity)
            .background(DSColor.textSecondary.opacity(0.15), in: shape)
            // Always there, so it never arrives apart from its button.
            .overlay { shape.strokeBorder(DSColor.accent, lineWidth: 2).opacity(isCurrent ? 1 : 0) }
            .contentShape(shape)
            .opacity(configuration.isPressed ? 0.6 : 1)
            .geometryGroup()
    }
}
