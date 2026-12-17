import CoreGraphics

/// What the dad feels, and how strongly, 0 to 1.
enum Tap { case soft(Double), light(Double), medium(Double), heavy(Double) }

/// A world's toy: no words, no steps, no end (ADR-0146 §1). It moves only in `tick`, once for every frame, and answers a
/// touch at once. Its drawn state is `@Observable`, read by its picture alone; everything else is `@ObservationIgnored`.
@MainActor
protocol Toy: AnyObject {
    var tap: (Tap) -> Void { get set }
    /// Reduce Motion is on: nothing moves that he didn't move, but for the faces.
    var isCalm: Bool { get set }
    /// His finger, in the picture's own units: called as it lands, with every move, and where it lets go.
    func touch(at point: CGPoint)
    func lift()
    /// The system took the touch away: nothing comes of it. Also follows every `lift`, and is then nothing.
    func lose()
    /// `seconds` passed. After a long gap the toy goes on from where it was.
    func tick(_ seconds: Double)
}
