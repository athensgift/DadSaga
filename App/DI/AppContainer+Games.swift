import Application
import Data
import Presentation

extension AppContainer {
    /// The worlds' games, in debug builds only until a release carries them (ADR-0133 §11): with `nil`, home has no way
    /// in.
    var makeGame: HomeView.MakeGame? {
        #if DEBUG
        let getSwampNight = DefaultGetSwampNightUseCase(
            scripts: BundledSwampScriptRepository(), soundtracks: soundtrackRepository
        )
        return { game in
            switch game {
            case .swampNight(let players):
                .swampNight(SwampNightViewModel(
                    players: players, getNight: getSwampNight, sensor: self.rockingSensor, music: SagaMusicPreviewer()
                ))
            }
        }
        #else
        return nil
        #endif
    }
}
