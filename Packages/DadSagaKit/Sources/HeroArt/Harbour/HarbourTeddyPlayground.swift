#if DEBUG
import DesignSystem
import SwiftUI

/// The pier with nothing on it but the teddy, to carry it, swing it and let it fall: how it feels in the hand, before the
/// game has a screen (ADR-0136 §2). In debug builds only; the Harbour's own pull request with the screen removes it.
public struct HarbourTeddyPlayground: View {
    private static let planks = 206.0
    /// Somewhere on the planks, with the gull's post to its right.
    private static let start = CGPoint(x: 170, y: planks - HarbourTeddyMotion.sittingHeight)
    @GestureState private var finger: CGPoint?
    @State private var landings = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    public init() {}

    public var body: some View {
        GeometryReader { proxy in
            let size = proxy.size
            GameCanvas(isResting: true) { _ in
                ZStack {
                    HarbourPier()
                    HarbourPost().position(x: 348, y: 254)
                    HarbourGull(activity: .watching).frame(width: 1, height: 1).position(x: 348, y: 254)
                    HarbourCarriedTeddy(
                        start: HarbourTeddyMotion(sittingAt: Self.start), support: support, isResting: reduceMotion
                    ) { landings += 1 }
                }
            }
            .contentShape(Rectangle())
            .gesture(DragGesture(minimumDistance: 0).updating($finger) { drag, finger, _ in
                finger = GameStage.place(of: drag.location, in: size)
            })
            .background {
                HarbourBackdrop(clearing: 0.8, horizon: proxy.safeAreaInsets.top + GameStage.horizon(in: size)).ignoresSafeArea()
            }
        }
        .sensoryFeedback(.impact(flexibility: .soft), trigger: landings)
    }

    /// On the planks between the edge of the picture and the gull.
    private var support: HarbourTeddyMotion.Support {
        if let finger { .finger(finger) } else { .ground(y: Self.planks, sides: 56...256) }
    }
}
#endif
