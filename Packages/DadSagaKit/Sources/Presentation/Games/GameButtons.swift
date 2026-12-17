import DesignSystem
import SwiftUI

/// What his finger does now, and for what has one, the button that does it for him.
struct GameHelpView: View {
    let help: GameHelp
    let onAct: () -> Void

    var body: some View {
        VStack(spacing: DSSpacing.s) {
            if let hint = help.hint {
                Text(hint)
                    .font(DSFont.subheadline)
                    .foregroundStyle(DSColor.textSecondary)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }
            if let action = help.action {
                Button(action, action: onAct)
                    .font(DSFont.headline)
                    .buttonStyle(.bordered)
            }
        }
    }
}

/// Leave, or play another.
struct GameEndingButtons: View {
    let ending: GameEnding
    let onLeave: () -> Void
    let onPlayAnother: () -> Void

    var body: some View {
        PrimaryButton(ending.leave, action: onLeave)
        Button(action: onPlayAnother) {
            Text(ending.another).font(DSFont.headline).frame(maxWidth: .infinity)
        }
        .buttonStyle(.bordered)
        .buttonBorderShape(.capsule)
        .controlSize(.large)
    }
}
