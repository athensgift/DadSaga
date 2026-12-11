import ContractTestSupport
import FilmKit
import Testing
@testable import Presentation

/// `contract/rules/saga-film-camera.json`, replayed by Android's suite of the same name. `.serialized`, as a suite
/// that records (ADR-0084 §3).
@Suite("Contract saga film camera", .serialized)
struct ContractSagaFilmCameraTests {
    /// The one test that writes `contract/rules/saga-film-camera.json`.
    @Test("Given photos, formats, subjects and glides, when aimed, then the motion is what saga-film-camera.json records")
    func recordedCamera() throws {
        try Contract.check(SagaFilmCameraContract.recorded(), at: "rules/saga-film-camera.json")
    }

    @Test("Given the cases, when read, then every one starts or ends on the whole photo, and a child's always ends close")
    func checklist() {
        let recorded = SagaFilmCameraContract.recorded()
        let whole = SagaFilmCameraContract.Camera(FilmCamera())
        #expect(recorded.cases.count == 6 * 2 * (1 + 7 * 2) * 2)
        for item in recorded.cases {
            #expect(item.start == whole || item.end == whole)
            if item.subject?.showsChild == true {
                #expect(item.start == whole)
            }
            if item.subject == nil {
                #expect([item.start, item.end].contains(recorded.closeUp))
            }
        }
    }
}
