import SwiftUI

/// The game being played, whichever world's it is (ADR-0136 §3).
public enum OpenGame: Identifiable {
    case harbourEvening(HarbourEveningViewModel)
    case plainsMorning(PlainsMorningViewModel)
    case rainyDay(RainyDayViewModel)
    case swampNight(SwampNightViewModel)
    case whyNight(WhyNightViewModel)

    public var id: ObjectIdentifier {
        switch self {
        case .harbourEvening(let viewModel): ObjectIdentifier(viewModel)
        case .plainsMorning(let viewModel): ObjectIdentifier(viewModel)
        case .rainyDay(let viewModel): ObjectIdentifier(viewModel)
        case .swampNight(let viewModel): ObjectIdentifier(viewModel)
        case .whyNight(let viewModel): ObjectIdentifier(viewModel)
        }
    }
}

extension View {
    /// Plays `game` full screen while it is set: a tilt or a drag can't pull it down as it would a sheet
    /// (ADR-0133 §7). Closing sets it back to `nil`, as does whatever closes it from outside (a link).
    func openGame(_ game: Binding<OpenGame?>) -> some View {
        #if os(iOS)
        fullScreenCover(item: game) { shown in
            switch shown {
            case .harbourEvening(let viewModel): HarbourEveningView(viewModel: viewModel) { game.wrappedValue = nil }
            case .plainsMorning(let viewModel): PlainsMorningView(viewModel: viewModel) { game.wrappedValue = nil }
            case .rainyDay(let viewModel): RainyDayView(viewModel: viewModel) { game.wrappedValue = nil }
            case .swampNight(let viewModel): SwampNightView(viewModel: viewModel) { game.wrappedValue = nil }
            case .whyNight(let viewModel): WhyNightView(viewModel: viewModel) { game.wrappedValue = nil }
            }
        }
        #else
        self
        #endif
    }
}
