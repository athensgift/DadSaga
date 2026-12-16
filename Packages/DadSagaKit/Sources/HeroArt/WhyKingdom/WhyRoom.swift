import CoreGraphics

/// The measures of the child's room at night (ADR-0144 §5), in units of its own: 452 wide, y down, 400 at the bottom edge
/// of the picture. A taller picture has more wall above 0.
public enum WhyRoom {
    nonisolated public static let width = 452.0
    nonisolated public static let height = 400.0
    /// Where the floor meets the wall. Anything let go above it is in the light.
    nonisolated public static let floor = 318.0
    /// Where things stand on the table, against the wall and a little nearer to us.
    nonisolated public static let back = 238.0
    nonisolated public static let front = 256.0
    /// Nothing stands nearer to the light than this, so that nothing is ever on it or over it.
    nonisolated public static let nearest = 354.0
    /// The middle of the owl.
    nonisolated public static let owl = CGPoint(x: 418, y: 208)
    /// The foot of the toy basket, and the rug's two places beside it.
    nonisolated public static let basket = CGPoint(x: 44, y: 386)
    nonisolated public static let rug = [CGPoint(x: 128, y: 384), CGPoint(x: 212, y: 384)]
    nonisolated public static let window = CGPoint(x: 72, y: 34)

    /// From the room's units to the stage's.
    static let scale = GameStage.width / width

    /// How large one of the room's units is in a stage of `size`.
    static func scale(in size: CGSize) -> CGFloat { GameStage.width(in: size) / width }

    /// A finger at `point` in a stage of `size`, in the room's units.
    public static func place(of point: CGPoint, in size: CGSize) -> CGPoint {
        let scale = scale(in: size)
        guard scale > 0 else { return .zero }
        return CGPoint(x: width / 2 + (point.x - size.width / 2) / scale, y: height + (point.y - size.height) / scale)
    }

    /// How far down a stage of `size` the floor begins, for the game's backdrop.
    static func floor(in size: CGSize) -> CGFloat { size.height - (height - floor) * scale(in: size) }
}
