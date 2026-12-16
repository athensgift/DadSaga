import SwiftUI

struct GameView: View {
    @State private var game = Game()
    @State private var showsSettings = false

    var body: some View {
        GeometryReader { geometry in
            ZStack(alignment: .top) {
                Picture(game: game)
                    .contentShape(Rectangle())
                    .gesture(finger)
                words
            }
            .onAppear { game.start(in: geometry.size) }
            .onChange(of: geometry.size) { _, size in game.start(in: size) }
        }
        .overlay(alignment: .bottom) {
            if game.isOver { LastScreen(game: game).transition(.move(edge: .bottom).combined(with: .opacity)) }
        }
        .ignoresSafeArea()
        .overlay(alignment: .topTrailing) {
            Button("Ρυθμίσεις", systemImage: "slider.horizontal.3") { showsSettings = true }
                .labelStyle(.iconOnly)
                .font(.title3)
                .foregroundStyle(Color.white.opacity(0.5))
                .frame(width: 48, height: 44)
                .padding(.trailing, 8)
        }
        .animation(.spring(duration: 0.6), value: game.isOver)
        .sheet(isPresented: $showsSettings) { SettingsView(game: game) }
        .onChange(of: showsSettings) { _, shown in game.isPaused = shown }
        .defersSystemGestures(on: .all)
        .persistentSystemOverlays(.hidden)
        .statusBarHidden()
    }

    private var finger: some Gesture {
        DragGesture(minimumDistance: 0, coordinateSpace: .local)
            .onChanged { value in
                guard let night = game.night else { return }
                if night.finger != nil { night.touchMoved(value.location) } else { night.touchBegan(value.location) }
            }
            .onEnded { _ in game.night?.touchEnded() }
    }

    private var words: some View {
        Text(game.line ?? "")
            .font(.system(.title3, design: .rounded, weight: .semibold))
            .multilineTextAlignment(.center)
            .foregroundStyle(Color(red: 0.95, green: 0.93, blue: 0.88))
            .padding(.horizontal, 40)
            .padding(.top, 68)
            .id(game.line)
            .transition(.opacity)
            .animation(.easeInOut(duration: 0.35), value: game.line)
            .allowsHitTesting(false)
    }
}

/// The picture, drawn again every frame.
private struct Picture: View {
    let game: Game

    var body: some View {
        let frame = game.frame
        Canvas { context, size in
            _ = frame
            context.fill(Path(CGRect(origin: .zero, size: size)), with: .linearGradient(
                Gradient(colors: [Color(red: 0.035, green: 0.05, blue: 0.13), Color(red: 0.085, green: 0.11, blue: 0.23)]),
                startPoint: .zero, endPoint: CGPoint(x: 0, y: size.height)
            ))
            game.night?.draw(in: context)
        }
    }
}

// MARK: - Behind the button, and at the end

private struct SettingsView: View {
    @Bindable var game: Game
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            Form {
                Section("Πώς έρχεται η φιγούρα") {
                    Picker("Πώς έρχεται η φιγούρα", selection: $game.tuning.arrival) {
                        Text("Φυτρώνει πάνω στις γραμμές σου").tag(Arrival.fitted)
                        Text("Τα αστέρια σου γλιστράνε στο σχήμα της").tag(Arrival.slid)
                    }
                    .pickerStyle(.inline)
                    .labelsHidden()
                }
                Section("Και μετά") {
                    Picker("Και μετά", selection: $game.tuning.goesToEdge) {
                        Text("Μικραίνει και πάει στην άκρη").tag(true)
                        Text("Μένει εκεί που τη ζωγράφισες").tag(false)
                    }
                    .pickerStyle(.inline)
                    .labelsHidden()
                }
                Section {
                    Button("Νέα νύχτα τώρα") {
                        game.newNight()
                        dismiss()
                    }
                } footer: {
                    Text("Ό,τι αλλάξεις ισχύει από την επόμενη φιγούρα. Τίποτα δεν αποθηκεύεται.")
                }
            }
            .navigationTitle("Ρυθμίσεις")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { Button("Τέλος") { dismiss() } }
        }
        .presentationDetents([.large])
    }
}

/// For us only.
private struct LastScreen: View {
    let game: Game

    var body: some View {
        if let night = game.night {
            // Read every frame: he may still poke them.
            let frame = game.frame
            VStack(spacing: 12) {
                Grid(alignment: .trailing, horizontalSpacing: 14, verticalSpacing: 6) {
                    GridRow {
                        Text("Σχέδιο").gridColumnAlignment(.leading)
                        Text("Δευτ.")
                        Text("Αστέρια")
                        Text("Σκουντιές")
                    }
                    .foregroundStyle(.white.opacity(0.6))
                    .font(.system(.footnote, design: .rounded))
                    ForEach(night.drawings) { drawing in
                        GridRow {
                            Text("\(drawing.id + 1). \(name(drawing.kind))")
                            Text(drawing.his > 0 ? drawing.seconds.formatted(.number.precision(.fractionLength(1))) : "–")
                            Text(drawing.his == drawing.stars ? "\(drawing.stars)" : "\(drawing.his) + \(drawing.stars - drawing.his) μόνα")
                            Text("\(frame < 0 ? 0 : night.figures[drawing.id].pokes)")
                        }
                        .monospacedDigit()
                    }
                }
                .font(.system(.subheadline, design: .rounded))
                Button("Άλλη μια νύχτα") { game.newNight() }
                    .font(.system(.headline, design: .rounded))
                    .buttonStyle(.borderedProminent)
                    .tint(Color(red: 0.30, green: 0.38, blue: 0.68))
                    .controlSize(.large)
            }
            .padding(16)
            .background(Color(red: 0.12, green: 0.15, blue: 0.29).opacity(0.96), in: .rect(cornerRadius: 24))
            .foregroundStyle(.white)
            .padding(.bottom, 30)
        }
    }

    private func name(_ kind: Kind) -> String {
        switch kind {
        case .sun: "Ήλιος"
        case .moon: "Φεγγάρι"
        case .cloud: "Σύννεφο"
        }
    }
}
