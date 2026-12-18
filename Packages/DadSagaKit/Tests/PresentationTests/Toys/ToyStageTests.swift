import CoreGraphics
import Testing
@testable import WorldToys

/// ADR-0146 §3: where a toy's picture stands, such as the Swamp's and the Plains', which fill the screen.
@Suite("A toy's stage")
struct ToyStageTests {
    @Test(
        "Given any screen, upright, on its side or the Duo half open, then a picture that fills it reaches every edge",
        arguments: [
            CGSize(width: 393, height: 852), CGSize(width: 852, height: 393), CGSize(width: 951, height: 669),
            CGSize(width: 669, height: 951), CGSize(width: 1000, height: 744)
        ]
    )
    func everyEdge(_ screen: CGSize) {
        #expect(ToyStage.frame(in: screen, height: 1) == CGRect(origin: .zero, size: screen))
        // A toy with room for the thumb keeps it upright, and nearly all of the screen on its side.
        let puddles = ToyStage.frame(in: screen, height: 0.81)
        #expect(puddles.height == screen.height * (screen.width > screen.height ? 0.97 : 0.81))
    }
}
