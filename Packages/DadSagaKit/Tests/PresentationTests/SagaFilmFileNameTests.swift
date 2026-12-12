@testable import Presentation
import Testing

/// The film's file name: ASCII, no spaces, the same on both apps (ADR-0126 §3).
@Suite("SagaFilmFileName")
struct SagaFilmFileNameTests {
    @Test("Given a child's name, when naming the film, then the file name is ASCII and the same as Android's", arguments: [
        ("Νίκος", "DadSaga-Nikos.mp4"),
        ("Άννα Μαρία", "DadSaga-Anna-Maria.mp4"),
        ("Zoë", "DadSaga-Zoe.mp4"),
        ("José", "DadSaga-Jose.mp4"),
        ("Θοδωρής", "DadSaga-Thodoris.mp4"),
        ("ΘΟΔΩΡΗΣ", "DadSaga-ThODORIS.mp4"),
        ("Ψάρης", "DadSaga-Psaris.mp4"),
        ("Ἀλέξανδρος", "DadSaga-Alexandros.mp4"),
        ("Χλόη 👶", "DadSaga-Chloi.mp4"),
        ("Άννα 2", "DadSaga-Anna-2.mp4"),
        ("-Άννα-", "DadSaga-Anna.mp4"),
        ("Άννα/Μαρία: η μικρή", "DadSaga-Anna-Maria-i-mikri.mp4"),
        ("Łukasz", "DadSaga-ukasz.mp4"),
        ("👶", "DadSaga.mp4"),
        ("👨‍👩‍👧", "DadSaga.mp4"),
        ("", "DadSaga.mp4"),
        ("   ", "DadSaga.mp4")
    ])
    func fileName(name: String, expected: String) {
        #expect(SagaFilmFileName.forChild(name) == expected)
    }

    @Test("Given a name longer than 40 letters, when naming the film, then it is cut at 40 with no trailing hyphen")
    func longName() {
        let name = SagaFilmFileName.forChild(String(repeating: "Άννα ", count: 60))

        #expect(name == "DadSaga-Anna-Anna-Anna-Anna-Anna-Anna-Anna-Anna.mp4")
    }
}
