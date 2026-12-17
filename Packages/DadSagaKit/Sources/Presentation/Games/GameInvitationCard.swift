import DesignSystem
import SwiftUI
import WorldToys

/// The way into the shown world's game, under the world's header (ADR-0136 §3). An invitation, not a card to complete: it
/// never says whether he has played.
struct GameInvitationCard: View {
    let invitation: GameInvitation
    let onOpen: () -> Void

    var body: some View {
        Button(action: onOpen) {
            HStack(spacing: DSSpacing.m) {
                Image(systemName: invitation.symbol)
                    .font(DSFont.symbol)
                    .foregroundStyle(DSColor.accent)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: DSSpacing.xxs) {
                    Text(invitation.title)
                        .font(DSFont.headline)
                        .foregroundStyle(DSColor.textPrimary)
                    Text(invitation.detail)
                        .font(DSFont.subheadline)
                        .foregroundStyle(DSColor.textSecondary)
                }
                .multilineTextAlignment(.leading)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, alignment: .leading)
                Image(systemName: "chevron.forward")
                    .font(DSFont.smallSymbol)
                    .foregroundStyle(DSColor.textSecondary)
                    .accessibilityHidden(true)
            }
            .padding(DSSpacing.m)
            .background(DSColor.surface, in: RoundedRectangle(cornerRadius: DSRadius.card, style: .continuous))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        // So that the toy's shader, if it has one, is ready as he opens it.
        .task(id: invitation.game) { WorldToy(invitation.game).warmUp() }
    }
}
