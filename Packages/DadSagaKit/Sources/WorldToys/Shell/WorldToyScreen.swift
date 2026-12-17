#if os(iOS)
import DesignSystem
import SwiftUI

/// A world's toy on the whole screen, with the way out (ADR-0146 §3). To VoiceOver the toy is one element with its name,
/// touched directly once he activates it.
public struct WorldToyScreen: View {
    private let toy: WorldToy
    private let name: String
    private let closeTitle: String
    private let onClose: () -> Void

    public init(_ toy: WorldToy, name: String, closeTitle: String, onClose: @escaping () -> Void) {
        self.toy = toy
        self.name = name
        self.closeTitle = closeTitle
        self.onClose = onClose
    }

    public var body: some View {
        picture
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(name)
            .accessibilityDirectTouch(options: .requiresActivation)
            .overlay(alignment: .topLeading) { closeButton }
            .environment(\.colorScheme, light)
            .statusBarHidden()
            .persistentSystemOverlays(.hidden)
            .accessibilityAction(.escape, onClose)
    }

    @ViewBuilder private var picture: some View {
        switch toy {
        case .harbour(let dad): HarbourToy(dad: dad)
        case .swamp(let cast): SwampToy(cast: cast)
        case .plains(let cast): PlainsToy(cast: cast)
        case .noLand(let cast): PuddlesToy(cast: cast)
        case .whyKingdom(let cast): WhyToy(cast: cast)
        }
    }

    /// The hour of each place: the phone's dark mode changes nothing in it.
    private var light: ColorScheme {
        switch toy {
        case .harbour, .plains, .noLand: .light
        case .swamp, .whyKingdom: .dark
        }
    }

    private var closeButton: some View {
        Button(closeTitle, systemImage: "xmark", action: onClose)
            .labelStyle(.iconOnly)
            .font(DSFont.headline)
            .buttonStyle(.glass)
            .buttonBorderShape(.circle)
            .controlSize(.large)
            .padding(.horizontal, DSSpacing.m)
            .padding(.top, DSSpacing.s)
    }
}
#endif
