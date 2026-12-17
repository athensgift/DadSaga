#if os(iOS)
import DesignSystem
import SwiftUI

/// The full screen of a toy: the place behind, the picture that takes the finger, and what lies over both. It gives the
/// toy its frames, his finger and the taps, and takes them away as the app leaves the screen or the toy closes.
struct ToyScreen<T: Toy, Backdrop: View, Picture: View, Front: View>: View {
    let toy: T
    /// How much of an upright screen the picture stands on; below it is room for the thumb. On its side, nearly all of it.
    let height: Double
    /// From a point on the stage to the picture's own units.
    let place: (CGPoint, CGSize) -> CGPoint
    @ViewBuilder let backdrop: (CGRect) -> Backdrop
    @ViewBuilder let picture: (CGRect) -> Picture
    @ViewBuilder let front: () -> Front

    @State private var session = ToySession()
    @State private var clock = FrameClock()
    @State private var haptics = ToyHaptics()
    @State private var stage = CGRect.zero
    @GestureState private var isTouching = false
    @Environment(\.scenePhase) private var phase
    @Environment(\.isHapticsEnabled) private var isHapticsEnabled
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        GeometryReader { proxy in
            let size = proxy.size
            let high = size.height * (size.width > size.height ? 0.97 : height)
            ZStack(alignment: .top) {
                backdrop(stage)
                picture(stage).frame(width: size.width, height: high)
                front()
            }
            .frame(width: size.width, height: size.height, alignment: .top)
            .contentShape(Rectangle())
            .gesture(finger)
            // Also when the system takes the touch away, which `onEnded` doesn't tell.
            .onChange(of: isTouching) { if !isTouching { session.lose(toy) } }
            .onChange(of: size, initial: true) { stage = CGRect(x: 0, y: 0, width: size.width, height: high) }
        }
        .ignoresSafeArea()
        .onChange(of: isHapticsEnabled, initial: true) { haptics.isOn = isHapticsEnabled }
        .onChange(of: reduceMotion, initial: true) { toy.isCalm = reduceMotion }
        .onChange(of: phase, initial: true) { phase == .active ? start() : stop() }
        .onChange(of: session.keepsScreenOn) { _, isOn in UIApplication.shared.isIdleTimerDisabled = isOn }
        .onDisappear {
            stop()
            UIApplication.shared.isIdleTimerDisabled = false
        }
    }

    private var finger: some Gesture {
        DragGesture(minimumDistance: 0)
            .updating($isTouching) { _, isTouching, _ in isTouching = true }
            .onChanged { if phase == .active { session.touch(toy, at: place($0.location, stage.size)) } }
            .onEnded { if phase == .active { session.lift(toy, at: place($0.location, stage.size)) } }
    }

    private func start() {
        toy.tap = { [haptics] in haptics.play($0) }
        session.begin()
        clock.start { [toy, session] in session.tick(toy, $0) }
    }

    private func stop() {
        clock.stop()
        session.end(toy)
    }
}
#endif
