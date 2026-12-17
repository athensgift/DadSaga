import SwiftUI

/// The four things of the night and the owl that is the night light (ADR-0144 §5). Each thing stands with the middle of its
/// foot at zero.
enum WhyThings {
    /// How far the widest thing and the owl go to each side of their middle.
    static let bucketReach = 30.0, owlReach = 28.0
    /// How much larger the bucket looks over the music box, where it comes nearer to us.
    static let coverSize = 1.2

    /// `flip`: 0 on its foot, 1 upside down. Light plastic, for the beach; its handle hangs free.
    static func bucket(_ context: GraphicsContext, flip: Double, isWide: Bool) {
        var context = context
        if isWide { context.scaleBy(x: coverSize, y: 1.06) }
        context.translateBy(x: 0, y: -22)
        context.rotate(by: .degrees(180 * flip))
        context.polygon([
            CGPoint(x: -26, y: -20), CGPoint(x: 26, y: -20), CGPoint(x: 18, y: 21), CGPoint(x: -18, y: 21)
        ], WhyPalette.bucket)
        context.polygon([
            CGPoint(x: 13, y: -18), CGPoint(x: 26, y: -18), CGPoint(x: 18, y: 21), CGPoint(x: 9, y: 21)
        ], WhyPalette.bucketShade)
        let handle = Path {
            $0.addArc(
                center: CGPoint(x: 0, y: -18), radius: 25, startAngle: .degrees(12), endAngle: .degrees(168), clockwise: false
            )
        }
        context.stroke(handle, with: .color(.white.opacity(0.9)), style: StrokeStyle(lineWidth: 3, lineCap: .round))
        context.box(CGRect(x: -bucketReach, y: -24, width: 2 * bucketReach, height: 8), radius: 4, WhyPalette.bucketRim)
    }

    /// Wooden, its handle on the side away from the light.
    static func musicBox(_ context: GraphicsContext, knob: CGPoint) {
        let axle = WhyPicture.axle
        context.box(CGRect(x: -23, y: -34, width: 48, height: 34), radius: 5, WhyPalette.boxWood)
        context.box(CGRect(x: -25, y: -37, width: 52, height: 8), radius: 4, WhyPalette.boxLid)
        context.oval(1, -15, 18, 18, WhyPalette.boxBadge)
        context.draw(
            Text(Image(systemName: "music.note")).font(.system(size: 11, weight: .bold)).foregroundStyle(WhyPalette.ink),
            at: CGPoint(x: 1, y: -15)
        )
        let end = CGPoint(x: axle.x + knob.x, y: axle.y + knob.y)
        context.line([CGPoint(x: -23, y: axle.y), axle, end], width: 4, WhyPalette.crank)
        context.oval(end.x, end.y, 14, 14, WhyPalette.bucketShade)
        context.oval(end.x - 1.5, end.y - 1.5, 9, 9, WhyPalette.bucketRim)
    }

    /// Short, thick, with round ends.
    static func stick(_ context: GraphicsContext) {
        context.box(CGRect(x: -28, y: -11, width: 56, height: 12), radius: 6, WhyPalette.stickShade)
        context.box(CGRect(x: -27, y: -10, width: 54, height: 9), radius: 4.5, WhyPalette.stick)
        context.line([CGPoint(x: -15, y: -7), CGPoint(x: -5, y: -6.4)], width: 1.4, WhyPalette.stickShade)
        context.line([CGPoint(x: 6, y: -4.6), CGPoint(x: 18, y: -5)], width: 1.4, WhyPalette.stickShade)
    }

    /// A toy that glows, in the shape of an owl: no bulb, shade, flame, plug, cord or battery door.
    static func owl(_ context: GraphicsContext, eyes: [Double]) {
        let spot = WhyRoom.owl
        for side in [-1.0, 1] {
            context.polygon([
                CGPoint(x: spot.x + side * 23, y: spot.y - 18), CGPoint(x: spot.x + side * 22, y: spot.y - 43),
                CGPoint(x: spot.x + side * 6, y: spot.y - 33)
            ], WhyPalette.owl)
        }
        let body = CGRect(x: spot.x - owlReach, y: spot.y - 37, width: 2 * owlReach, height: 68)
        context.fill(Path(roundedRect: body, cornerRadius: 27), with: .radialGradient(
            Gradient(colors: [WhyPalette.owlLight, WhyPalette.owl]), center: spot, startRadius: 4, endRadius: 46
        ))
        for side in [-1.0, 1] {
            let wing = Path(ellipseIn: CGRect(x: spot.x + side * 22 - 6, y: spot.y - 8, width: 12, height: 32))
            context.fill(wing, with: .color(WhyPalette.owlShade.opacity(0.55)))
        }
        for (side, open) in zip([-1.0, 1], eyes) { eye(context, CGPoint(x: spot.x + side * 11.5, y: spot.y - 12), open: open) }
        context.polygon([
            CGPoint(x: spot.x - 4, y: spot.y - 2), CGPoint(x: spot.x + 4, y: spot.y - 2), CGPoint(x: spot.x, y: spot.y + 6)
        ], WhyPalette.beak)
    }

    private static func eye(_ context: GraphicsContext, _ spot: CGPoint, open: Double) {
        context.oval(spot.x, spot.y, 21, 21, .white)
        context.oval(spot.x, spot.y, 10, 10, WhyPalette.ink)
        context.oval(spot.x + 2, spot.y - 2, 3, 3, .white)
        // The lid comes down over it.
        let whole = CGRect(x: spot.x - 11, y: spot.y - 11, width: 22, height: 22)
        var lid = context
        lid.clip(to: Path(ellipseIn: whole))
        lid.fill(
            Path(CGRect(x: whole.minX, y: whole.minY, width: 22, height: 22 * (1 - min(1, max(0, open))))),
            with: .color(WhyPalette.owlShade)
        )
    }

    /// Open, without a lid: we look down into it.
    static func basket(_ context: GraphicsContext, tip: Double) {
        let spot = WhyRoom.basket
        context.placed(at: CGPoint(x: spot.x + 26, y: spot.y), turn: tip * 26) { context in
            context.translateBy(x: -26, y: 0)
            context.polygon([
                CGPoint(x: -33, y: -41), CGPoint(x: 33, y: -41), CGPoint(x: 26, y: 2), CGPoint(x: -26, y: 2)
            ], WhyPalette.basket)
            for (height, half) in [(-29.0, 30.0), (-17, 28), (-5, 26)] {
                context.line([CGPoint(x: -half, y: height), CGPoint(x: half, y: height)], width: 2.5, WhyPalette.basketWeave)
            }
            context.oval(0, -41, 74, 22, WhyPalette.basketRim)
            context.oval(0, -41, 62, 13, WhyPalette.basketInside)
        }
    }
}
