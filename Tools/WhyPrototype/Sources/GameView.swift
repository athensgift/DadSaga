import HeroArt
import SwiftUI

struct GameView: View {
    @State private var game = Game()
    @State private var isTouching = false

    var body: some View {
        GeometryReader { geometry in
            let full = CGSize(width: geometry.size.width + geometry.safeAreaInsets.leading + geometry.safeAreaInsets.trailing,
                              height: geometry.size.height + geometry.safeAreaInsets.top + geometry.safeAreaInsets.bottom)
            let tall = full.height * 0.6
            VStack(spacing: 0) {
                Picture(game: game, size: CGSize(width: full.width, height: tall))
                    .frame(width: full.width, height: tall)
                    .clipped()
                    .contentShape(Rectangle())
                    .gesture(finger(full.width / Room.width, extra: tall / (full.width / Room.width) - Room.height))
                words
                    .padding(.bottom, max(12, geometry.safeAreaInsets.bottom))
                    .frame(width: full.width, height: full.height - tall, alignment: .top)
            }
            .ignoresSafeArea()
        }
        .background(Color(red: 0.07, green: 0.08, blue: 0.16).ignoresSafeArea())
        .onAppear { game.start() }
        .defersSystemGestures(on: .all)
        .persistentSystemOverlays(.hidden)
        .statusBarHidden()
    }

    private func finger(_ k: Double, extra: Double) -> some Gesture {
        DragGesture(minimumDistance: 0, coordinateSpace: .local)
            .onChanged { value in
                let at = CGPoint(x: value.location.x / k, y: value.location.y / k - extra)
                if isTouching { game.night.touchMoved(at) } else { game.night.touchBegan(at) }
                isTouching = true
            }
            .onEnded { _ in
                isTouching = false
                game.night.touchEnded()
            }
    }

    // MARK: The words, on their own dark card: nothing is ever behind them

    private var words: some View {
        VStack(spacing: 10) {
            Button { game.night.wordsTapped() } label: { card }
                .buttonStyle(.plain)
            if game.isOver {
                ScrollView {
                    VStack(spacing: 12) {
                        big("Άλλη μια νύχτα") { game.newNight() }
                        LastScreen(game: game)
                    }
                }
                .scrollIndicators(.hidden)
            } else if game.canAsk {
                big("Εσύ τι λες;") { game.night.ask() }
            }
        }
        .padding(.horizontal, 14)
        .padding(.top, 10)
    }

    private var card: some View {
        VStack(spacing: 6) {
            Text(game.line ?? "")
                .font(.system(.title3, design: .rounded, weight: .semibold))
                .foregroundStyle(Color(red: 0.98, green: 0.96, blue: 0.91))
            if let hint = game.hint {
                Label(hint, systemImage: "hand.point.up.left.fill")
                    .font(.system(.callout, design: .rounded))
                    .foregroundStyle(Color(red: 1, green: 0.86, blue: 0.56))
            }
        }
        .multilineTextAlignment(.center)
        .fixedSize(horizontal: false, vertical: true)
        .frame(maxWidth: .infinity, minHeight: game.isOver ? 56 : 92)
        .padding(.vertical, 10)
        .padding(.horizontal, 20)
        .overlay(alignment: .bottomTrailing) {
            // A tap goes on.
            Image(systemName: "chevron.right").font(.footnote.bold()).foregroundStyle(.white.opacity(0.6)).padding(10)
                .opacity(game.canGoOn ? 1 : 0)
        }
        .background(Color(red: 0.14, green: 0.16, blue: 0.28), in: .rect(cornerRadius: 20))
        .contentShape(Rectangle())
    }

    private func big(_ title: String, _ action: @escaping () -> Void) -> some View {
        Button(title, action: action)
            .font(.system(.headline, design: .rounded))
            .foregroundStyle(Color(red: 0.16, green: 0.11, blue: 0.10))
            .buttonStyle(.borderedProminent)
            .tint(Color(red: 1, green: 0.80, blue: 0.45))
            .controlSize(.large)
    }
}

/// The picture, drawn again every frame. The dad and the child are HeroArt's, between two drawings.
private struct Picture: View {
    let game: Game
    let size: CGSize

    private var k: Double { size.width / Room.width }
    private var extra: Double { size.height / k - Room.height }

    var body: some View {
        let frame = game.frame
        let night = game.night
        ZStack(alignment: .topLeading) {
            canvas(frame) { night.drawBack($0, extra: extra) }
            child
                .scaleEffect(k, anchor: .topLeading)
                .rotationEffect(.degrees(13 * night.lean.value), anchor: UnitPoint(x: 0.5, y: 0.9))
                .offset(x: (Room.child.x - 77 + 26 * night.lean.value) * k, y: (Room.child.y - 172 + extra) * k)
            canvas(frame) { night.drawFront($0, extra: extra) }
            dad
                .scaleEffect(k, anchor: .topLeading)
                .offset(x: 330 * k, y: (277 + extra) * k)
            canvas(frame) { night.drawOver($0, extra: extra) }
        }
        .allowsHitTesting(false)
    }

    private func canvas(_ frame: Int, _ draw: @escaping @MainActor (GraphicsContext) -> Void) -> some View {
        Canvas { context, _ in
            _ = frame
            var context = context
            context.scaleBy(x: k, y: k)
            context.translateBy(x: 0, y: extra)
            MainActor.assumeIsolated { draw(context) }
        }
        .frame(width: size.width, height: size.height)
    }

    private var child: some View {
        ChildAvatar(stage: .preschooler, gender: .girl, skin: .medium, size: 230).frame(width: 154, height: 230)
    }

    /// Cut at the waist by the bottom of the picture.
    private var dad: some View {
        HeroAvatar(style: .hero, size: 170, skin: .mediumLight).frame(width: 120, height: 170)
    }
}

/// For us only.
private struct LastScreen: View {
    let game: Game

    var body: some View {
        let report = game.night.report
        Grid(alignment: .leading, horizontalSpacing: 14, verticalSpacing: 5) {
            row("Όλη η νύχτα", "\(Int(report.seconds.rounded())) δευτ.")
            row("Ο δρόμος", report.way.map(name).joined(separator: ", "))
            row("Από το «γιατί» ως το άφημα", report.steps.map { $0.formatted(.number.precision(.fractionLength(1))) }.joined(separator: " · "))
            row("Μέσα κι έξω από το φως", "\(report.inAndOut)")
            row("Ρώτησες", report.answersBeforeAsking == 3 ? "μετά την τρίτη απάντηση" : "πιο νωρίς, μετά την \(report.answersBeforeAsking)η")
            row("Πάτησες τις λέξεις", "\(report.wordsTapped)")
            row("Νύχτες ως τώρα", "\(game.nights)")
        }
        .font(.system(.footnote, design: .rounded))
        .foregroundStyle(.white.opacity(0.85))
    }

    private func row(_ title: String, _ value: String) -> some View {
        GridRow(alignment: .top) {
            Text(title)
            Text(value).bold().monospacedDigit()
        }
    }

    private func name(_ thing: Thing) -> String {
        switch thing {
        case .bucket: "κουβάς"
        case .teddy: "αρκούδος"
        case .box: "μουσική"
        case .stick: "ξυλάκι"
        }
    }
}
