import DesignSystem
import SwiftUI

/// The notes that leave his finger as he sings: each rises a little and fades. With Reduce Motion it only fades.
struct GameNoteTrail: View {
    /// How many have left; a new number is a new note at the finger.
    let note: Int
    let finger: CGPoint
    @State private var notes: [Note] = []

    private struct Note: Identifiable {
        let id: Int
        let place: CGPoint
    }

    var body: some View {
        ZStack {
            ForEach(notes) { note in
                RisingNote(symbol: note.id.isMultiple(of: 3) ? "music.quarternote.3" : "music.note")
                    .position(note.place)
            }
        }
        .onChange(of: note) { _, note in
            notes.append(Note(id: note, place: CGPoint(x: finger.x, y: finger.y - 34)))
            // By now the oldest has faded.
            if notes.count > 6 { notes.removeFirst() }
        }
        .allowsHitTesting(false)
    }
}

private struct RisingNote: View {
    let symbol: String
    @State private var hasRisen = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Image(systemName: symbol)
            .font(DSFont.symbol)
            .foregroundStyle(DSColor.legendary)
            .opacity(hasRisen ? 0 : 1)
            .offset(y: hasRisen && !reduceMotion ? -90 : 0)
            .onAppear { withAnimation(.easeOut(duration: 1.8)) { hasRisen = true } }
    }
}
