import DesignSystem
import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

/// The full screen of any world's game (ADR-0136 §1): its picture, and under it or beside it the line and the buttons.
/// The game gives the picture, what goes under the line and the place behind; this gives all that isn't the game: the
/// layout and the fold, Close, the passing of time, the soft taps, the screen that stays on, VoiceOver's announcements.
///
/// The three closures run in this view's body, so whatever they read of the game redraws the whole screen. A value that
/// changes 30 times a second, such as a swing, is read inside a view of the picture's own.
struct GameScreen<Game: PlayableGame, Page: Equatable, Picture: View, Controls: View, Backdrop: View>: View {
    let game: Game
    /// The part of the scene that starts the words from their top when it changes.
    let page: KeyPath<Game.Scene, Page>
    /// The hour of the game's place, for what stands on it before the game is there.
    var light = ColorScheme.dark
    let onClose: () -> Void
    /// Reports where its drawing stands on the screen, for the backdrop to meet it.
    @ViewBuilder let picture: (Game.Scene, Binding<CGRect>) -> Picture
    /// What stands under the line, in the same column.
    @ViewBuilder let controls: (Game.Scene) -> Controls
    /// Fills the screen behind, given where the picture's drawing stands.
    @ViewBuilder let backdrop: (CGRect) -> Backdrop

    @State private var size = CGSize.zero
    @State private var fold: HorizontalFold?
    @State private var stage = CGRect.zero
    @State private var panelHeight: CGFloat = 0
    @State private var scroll = ScrollPosition(edge: .top)
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.isHapticsEnabled) private var isHapticsEnabled

    var body: some View {
        Group {
            switch game.state {
            case .loading:
                ProgressView()
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .environment(\.colorScheme, light)
            case .failed(let failure):
                LoadFailureView(failure: failure) { await game.onAppear() }
                    .background(DSColor.background, ignoresSafeAreaEdges: .all)
            case .playing(let scene):
                playing(scene)
            }
        }
        .background {
            backdrop(stage)
                .ignoresSafeArea()
        }
        // Over the picture, never over the words: beside them it is on the other side.
        .overlay(alignment: isWide ? .topLeading : .topTrailing) { closeButton }
        .task { await game.onAppear() }
        .task { await ticks() }
        .onChange(of: scenePhase) { _, phase in game.appIsActive(phase == .active) }
        .onChange(of: game.line) { _, line in
            if let line { AccessibilityNotification.Announcement(line.text).post() }
        }
        .sensoryFeedback(.impact(flexibility: .soft, intensity: 0.5), trigger: game.taps) { _, _ in
            isHapticsEnabled
        }
        .sensoryFeedback(.impact(flexibility: .rigid, intensity: 0.9), trigger: game.clicks) { _, _ in
            isHapticsEnabled
        }
        .onChange(of: game.keepsScreenOn, initial: true) { _, isOn in keepScreenAwake(isOn) }
        .onDisappear {
            keepScreenAwake(false)
            game.close()
        }
        .accessibilityAction(.escape, onClose)
    }

    private var closeButton: some View {
        Button(game.closeTitle, systemImage: "xmark", action: onClose)
            .labelStyle(.iconOnly)
            .font(DSFont.headline)
            .buttonStyle(.glass)
            .buttonBorderShape(.circle)
            .controlSize(.large)
            .padding(.horizontal, DSSpacing.m)
            .padding(.top, DSSpacing.s)
            // Read after the picture, the words and the buttons.
            .accessibilitySortPriority(-1)
    }

    // MARK: Layout

    /// The outer screen of a folding phone, or a small one: what the buttons take, the picture loses.
    private var isShort: Bool { size.height > 0 && size.height < 700 }
    private var isWide: Bool { fold == nil && size.width > size.height }

    private func playing(_ scene: Game.Scene) -> some View {
        let panes = fold.map { AnyLayout(FoldedStackLayout(fold: $0)) }
            ?? (isWide ? AnyLayout(HStackLayout(spacing: 0)) : AnyLayout(VStackLayout(spacing: 0)))
        return panes {
            picture(scene, $stage)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            panel(scene)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                // Its own height, not at most that: the column would share itself out in halves and cut a taller one.
                .frame(height: fold == nil && !isWide ? columnPanelHeight : nil)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .onGeometryChange(for: CGSize.self) { $0.size } action: { size = $0 }
        .onHorizontalFoldChange(minimumAbove: foldPaneMinimum, minimumBelow: foldActingPaneMinimum) { fold = $0 }
    }

    /// Steady while the buttons come and go, so the picture doesn't jump, and no more than a line and a button need: the rest
    /// is the picture's. Larger text gets more, and then it scrolls.
    private var columnPanelHeight: CGFloat? {
        guard size.height > 0 else { return nil }
        return min(size.height * 0.62, max(size.height * 0.36, panelHeight))
    }

    // MARK: Words and buttons

    private var card: some Shape { RoundedRectangle(cornerRadius: DSRadius.card, style: .continuous) }

    private func panel(_ scene: Game.Scene) -> some View {
        ScrollView {
            VStack(spacing: DSSpacing.m) {
                if let line = game.line {
                    Text(line.text)
                        .font(DSFont.headline)
                        .foregroundStyle(DSColor.textPrimary)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .frame(maxWidth: .infinity)
                        .contentTransition(.opacity)
                        .accessibilityAction(named: game.goOnTitle) { game.goOn() }
                }
                controls(scene)
                    .environment(\.isGameScreenShort, isShort)
            }
            .padding(DSSpacing.m)
            .background(DSColor.surface, in: card)
            // The words go on at once when he taps anywhere on their card; a button on it keeps its own tap.
            .contentShape(card)
            .onTapGesture { game.goOn() }
            .padding(DSSpacing.m)
            .frame(maxWidth: 560)
            .frame(maxWidth: .infinity)
            .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { panelHeight = $0 }
            .motion(.easeInOut(duration: 0.3), value: game.line)
        }
        .scrollBounceBehavior(.basedOnSize)
        .scrollPosition($scroll)
        // Beside the picture the words stand across from it, not up in the corner.
        .defaultScrollAnchor(isWide ? .center : .top, for: .alignment)
        // Each step's words, like a game's first and last, are read from their start, at any text size.
        .onChange(of: scene[keyPath: page]) { scroll.scrollTo(edge: .top) }
    }

    // MARK: Time

    /// Tells the game how much time passed, about 30 times a second, for as long as the screen is there.
    private func ticks() async {
        let clock = ContinuousClock()
        var last = clock.now
        while !Task.isCancelled {
            try? await clock.sleep(for: .milliseconds(33))
            let now = clock.now
            let seconds = last.duration(to: now) / .seconds(1)
            last = now
            // After a pause, such as the app in the background, the game goes on from where it was.
            game.tick(seconds: min(seconds, 0.5))
        }
    }

    private func keepScreenAwake(_ isAwake: Bool) {
        #if canImport(UIKit)
        UIApplication.shared.isIdleTimerDisabled = isAwake
        #endif
    }
}
