#if DEBUG
import HeroArt
import SwiftUI

public extension View {
    /// In debug builds, the link `dadsaga://teddy` opens the Harbour's teddy to play with, until its game has a screen.
    func harbourTeddyDoor() -> some View { modifier(HarbourTeddyDoor()) }
}

private struct HarbourTeddyDoor: ViewModifier {
    @State private var isOpen = false

    func body(content: Content) -> some View {
        content
            .onOpenURL { url in
                if url.host() == "teddy" { isOpen = true }
            }
            #if os(iOS)
            .fullScreenCover(isPresented: $isOpen) {
                HarbourTeddyPlayground()
                    .overlay(alignment: .topTrailing) {
                        Button("Close", systemImage: "xmark") { isOpen = false }
                            .labelStyle(.iconOnly)
                            .buttonStyle(.glass)
                            .buttonBorderShape(.circle)
                            .controlSize(.large)
                            .padding()
                    }
            }
            #endif
    }
}
#endif
