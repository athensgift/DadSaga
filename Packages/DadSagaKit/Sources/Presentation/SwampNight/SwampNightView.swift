import DesignSystem
import HeroArt
import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

/// The Swamp's night, full screen (ADR-0133): the picture, and under it or beside it the words and the buttons.
/// Present it with `swampNight(_:)`.
struct SwampNightView: View {
    @State var viewModel: SwampNightViewModel
    let onClose: () -> Void
    @State private var size = CGSize.zero
    @State private var fold: HorizontalFold?
    /// Where the picture stands on the screen: the water behind it meets the deck.
    @State private var stage = CGRect.zero
    @State private var panelHeight: CGFloat = 0
    @State private var scroll = ScrollPosition(edge: .top)
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.isHapticsEnabled) private var isHapticsEnabled

    var body: some View {
        Group {
            switch viewModel.state {
            case .loading:
                ProgressView()
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .environment(\.colorScheme, .dark)
            case .failed(let failure):
                LoadFailureView(failure: failure) { await viewModel.onAppear() }
                    .background(DSColor.background, ignoresSafeAreaEdges: .all)
            case .playing(let scene):
                playing(scene)
            }
        }
        .background {
            SwampBackdrop(calm: viewModel.calm, horizon: stage.minY + SwampStage.horizon(in: stage.size))
                .motion(.easeInOut(duration: 0.8), value: viewModel.calm)
                .ignoresSafeArea()
        }
        // Over the picture, never over the words: beside them it is on the other side.
        .overlay(alignment: isWide ? .topLeading : .topTrailing) { closeButton }
        .task { await viewModel.onAppear() }
        .task { await ticks() }
        .onChange(of: scenePhase) { _, phase in viewModel.appIsActive(phase == .active) }
        .onChange(of: viewModel.line) { _, line in
            if let line { AccessibilityNotification.Announcement(line.text).post() }
        }
        .sensoryFeedback(.impact(flexibility: .soft, intensity: 0.5), trigger: viewModel.taps) { _, _ in
            isHapticsEnabled
        }
        .onChange(of: viewModel.isPlaying, initial: true) { _, isPlaying in keepScreenAwake(isPlaying) }
        .onDisappear {
            keepScreenAwake(false)
            viewModel.close()
        }
        .accessibilityAction(.escape, onClose)
    }

    private var closeButton: some View {
        Button(viewModel.closeTitle, systemImage: "xmark", action: onClose)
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

    private var isWide: Bool { fold == nil && size.width > size.height }

    private func playing(_ scene: SwampNightScene) -> some View {
        let panes = fold.map { AnyLayout(FoldedStackLayout(fold: $0)) }
            ?? (isWide ? AnyLayout(HStackLayout(spacing: 0)) : AnyLayout(VStackLayout(spacing: 0)))
        return panes {
            SwampNightPicture(
                viewModel: viewModel, cast: SwampCast(viewModel.players), scene: scene, stage: $stage
            )
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            panel(scene)
                .frame(maxWidth: .infinity, maxHeight: fold == nil && !isWide ? columnPanelHeight : .infinity)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .onGeometryChange(for: CGSize.self) { $0.size } action: { size = $0 }
        .onHorizontalFoldChange(minimumAbove: foldPaneMinimum, minimumBelow: foldActingPaneMinimum) { fold = $0 }
    }

    /// Steady while the buttons come and go, so the picture doesn't jump; larger text gets more, and then it scrolls.
    private var columnPanelHeight: CGFloat {
        guard size.height > 0 else { return .infinity }
        return min(size.height * 0.62, max(size.height * 0.45, panelHeight))
    }

    // MARK: Words and buttons

    private func panel(_ scene: SwampNightScene) -> some View {
        ScrollView {
            VStack(spacing: DSSpacing.m) {
                if let line = viewModel.line {
                    Text(line.text)
                        .font(DSFont.headline)
                        .foregroundStyle(DSColor.textPrimary)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .frame(maxWidth: .infinity)
                        .contentTransition(.opacity)
                }
                if let help = scene.help { gesture(help) }
                if !scene.comforts.isEmpty { comforts(scene.comforts) }
                if let layDown = scene.layDown {
                    PrimaryButton(layDown) { viewModel.layDown() }
                }
                if let ending = scene.ending {
                    PrimaryButton(ending.goodNight, action: onClose)
                    Button { viewModel.anotherNight() } label: {
                        Text(ending.another).font(DSFont.headline).frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.bordered)
                    .buttonBorderShape(.capsule)
                    .controlSize(.large)
                }
            }
            .padding(DSSpacing.m)
            .background(DSColor.surface, in: RoundedRectangle(cornerRadius: DSRadius.card, style: .continuous))
            .padding(DSSpacing.m)
            .frame(maxWidth: 560)
            .frame(maxWidth: .infinity)
            .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { panelHeight = $0 }
            .motion(.easeInOut(duration: 0.3), value: viewModel.line)
        }
        .scrollBounceBehavior(.basedOnSize)
        .scrollPosition($scroll)
        // Beside the picture the words stand across from it, not up in the corner.
        .defaultScrollAnchor(isWide ? .center : .top, for: .alignment)
        // Each step's words, like a night's first and last, are read from their start, at any text size.
        .onChange(of: scene.picture) { scroll.scrollTo(edge: .top) }
    }

    private func gesture(_ help: SwampNightScene.Help) -> some View {
        VStack(spacing: DSSpacing.s) {
            Text(help.hint)
                .font(DSFont.subheadline)
                .foregroundStyle(DSColor.textSecondary)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
            if let rockOnce = help.rockOnce {
                Button(rockOnce) { viewModel.rockOnce() }
                    .font(DSFont.headline)
                    .buttonStyle(.bordered)
            }
        }
    }

    private func comforts(_ choices: [SwampComfortChoice]) -> some View {
        SwampComfortGrid(choices: choices) { viewModel.choose($0) }
    }

    // MARK: Time

    /// Tells the night how much time passed, about 30 times a second, for as long as the screen is there.
    private func ticks() async {
        let clock = ContinuousClock()
        var last = clock.now
        while !Task.isCancelled {
            try? await clock.sleep(for: .milliseconds(33))
            let now = clock.now
            let seconds = last.duration(to: now) / .seconds(1)
            last = now
            // After a pause, such as the app in the background, the night goes on from where it was.
            viewModel.tick(seconds: min(seconds, 0.5))
        }
    }

    private func keepScreenAwake(_ isAwake: Bool) {
        #if canImport(UIKit)
        UIApplication.shared.isIdleTimerDisabled = isAwake
        #endif
    }
}

/// The comforts three to a row, or one under the other at the accessibility text sizes.
private struct SwampComfortGrid: View {
    let choices: [SwampComfortChoice]
    let onChoose: (SwampComfort) -> Void
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var rows: [ArraySlice<SwampComfortChoice>] {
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

    private func button(_ choice: SwampComfortChoice, @ViewBuilder label: () -> some View) -> some View {
        Button { onChoose(choice.id) } label: { label() }
            .buttonStyle(SwampComfortStyle(isCurrent: choice.isCurrent))
            .accessibilityAddTraits(choice.isCurrent ? .isSelected : [])
    }
}

/// The fill, the outline and the words are one drawing: they change, press and move together as the panel makes room.
private struct SwampComfortStyle: ButtonStyle {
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

// MARK: - Presenting

extension View {
    /// Plays the Swamp's night full screen while `viewModel` is set: a tilt or a drag can't pull it down as it would a
    /// sheet (ADR-0133 §7). Closing sets it back to `nil`, as does whatever closes it from outside (a link).
    func swampNight(_ viewModel: Binding<SwampNightViewModel?>) -> some View {
        #if os(iOS)
        fullScreenCover(item: viewModel) { shown in
            SwampNightView(viewModel: shown) { viewModel.wrappedValue = nil }
        }
        #else
        self
        #endif
    }
}
