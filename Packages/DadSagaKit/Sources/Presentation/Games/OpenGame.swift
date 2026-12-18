import SwiftUI
import WorldToys

/// The game being played, whichever world's it is (ADR-0136 §3).
struct OpenGame: Identifiable {
    let game: GameInvitation.Game
    let name: String
    let closeTitle: String

    /// One is open at a time, and each world has one.
    var id: String { name }

    init(_ invitation: GameInvitation) {
        game = invitation.game
        name = invitation.title
        closeTitle = invitation.closeTitle
    }
}

extension View {
    /// Plays `game` full screen while it is set: a tilt or a drag can't pull it down as it would a sheet
    /// (ADR-0133 §7). Closing sets it back to `nil`, as does whatever closes it from outside (a link).
    func openGame(_ game: Binding<OpenGame?>) -> some View {
        #if os(iOS)
        fullScreenCover(item: game) { open in
            WorldToyScreen(WorldToy(open.game), name: open.name, closeTitle: open.closeTitle) { game.wrappedValue = nil }
        }
        #else
        self
        #endif
    }
}
