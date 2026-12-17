import Application
import Data
import Presentation

/// The last time each was played, while the app stays open, so that the next is another.
@MainActor
struct LastGames {
    let harbourEvening = LastHarbourEvening()
    let plainsMorning = LastPlainsMorning()
    let whyNight = LastWhyNight()
    let rainyDay = LastRainyDay()
}

extension AppContainer {
    /// The worlds' games, in debug builds only until a release carries them (ADR-0133 §11): with `nil`, home has no way
    /// in.
    var makeGame: HomeView.MakeGame? {
        #if DEBUG
        let getSwampNight = DefaultGetSwampNightUseCase(
            scripts: BundledSwampScriptRepository(), soundtracks: soundtrackRepository
        )
        let getHarbourEvening = DefaultGetHarbourEveningUseCase(
            scripts: BundledHarbourScriptRepository(), soundtracks: soundtrackRepository
        )
        let getPlainsMorning = DefaultGetPlainsMorningUseCase(scripts: BundledPlainsScriptRepository())
        let getWhyNight = DefaultGetWhyNightUseCase(scripts: BundledWhyScriptRepository())
        let getRainyDay = DefaultGetRainyDayUseCase(scripts: BundledRainScriptRepository())
        return { game in
            switch game {
            case .harbourEvening(let player):
                .harbourEvening(HarbourEveningViewModel(
                    player: player, getEvening: getHarbourEvening, last: self.lastGames.harbourEvening,
                    music: SagaMusicPreviewer()
                ))
            case .plainsMorning(let players):
                .plainsMorning(PlainsMorningViewModel(
                    players: players, getMorning: getPlainsMorning, last: self.lastGames.plainsMorning
                ))
            case .rainyDay(let players):
                .rainyDay(RainyDayViewModel(players: players, getDay: getRainyDay, last: self.lastGames.rainyDay))
            case .swampNight(let players):
                .swampNight(SwampNightViewModel(
                    players: players, getNight: getSwampNight, sensor: self.rockingSensor, music: SagaMusicPreviewer()
                ))
            case .whyNight(let players):
                .whyNight(WhyNightViewModel(players: players, getNight: getWhyNight, last: self.lastGames.whyNight))
            }
        }
        #else
        return nil
        #endif
    }
}
