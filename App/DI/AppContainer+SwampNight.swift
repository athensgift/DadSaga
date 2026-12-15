import Application
import Data
import Presentation

extension AppContainer {
    /// The Swamp's night, in debug builds only until a release carries it (ADR-0133 §11): with `nil`, home has no way in.
    var makeSwampNight: HomeView.MakeSwampNight? {
        #if DEBUG
        let getNight = DefaultGetSwampNightUseCase(
            scripts: BundledSwampScriptRepository(), soundtracks: soundtrackRepository
        )
        return { players in
            SwampNightViewModel(
                players: players, getNight: getNight, sensor: self.rockingSensor, music: SagaMusicPreviewer()
            )
        }
        #else
        return nil
        #endif
    }
}
