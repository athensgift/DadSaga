import Foundation
import SwiftUI

/// The child in the grass, every joint between all fours and sitting, so that no pose ever jumps into the next.
public struct PlainsCrawler {
    /// Where its knees or its bottom are on the meadow.
    public var place = CGPoint.zero
    /// 0 on all fours, 1 on its bottom.
    public var up = 1.0
    /// Which way it faces: -1 left, 0 towards us, 1 right.
    public var turn = 0.4
    /// Turns of its gait, and how much it is under way, 0 to 1.
    public var stride = 0.0
    public var going = 0.0
    /// Where it looks: -1 to 1 across, up (-1) or down (1).
    public var look = CGVector.zero
    /// 0 to 1, and the bounce of it.
    public var laugh = 0.0
    public var bounce = 0.0
    /// 1 open, 0 shut.
    public var eyes = 1.0
    /// Degrees, sitting.
    public var lean = 0.0
    /// Where its left and right hands are wanted, on the meadow, and how much (0 to 1).
    public var hands = [CGPoint.zero, .zero]
    public var reach = [0.0, 0.0]
    /// How closed the hands are on something.
    public var grip = 0.0

    public init() {}

    /// The middle of its head from where it is, in its own units, before it bobs.
    var head: CGPoint {
        CGPoint(x: 22 * turn + (2 * turn + look.dx * 2 - 22 * turn) * up, y: -49 - 5 * up)
    }

    /// Its face on the meadow, drawn `scale` large.
    public func face(_ scale: Double) -> CGPoint {
        CGPoint(x: place.x + (head.x + look.dx * 5) * scale, y: place.y + (head.y + 8) * scale)
    }

    /// The middle of its tummy and how far round it a touch is on the child, in its own units.
    public static let size = 1.5
    /// How far its hand reaches from its middle.
    public static let reach = 43.0
}

struct PlainsCrawlerArt {
    let cast: PlainsCast
    let pose: PlainsCrawler
    let scale: Double

    private var clothes: Color { ArtColor.clothes(cast.childStage, .base).color }
    private var shade: Color { ArtColor.clothes(cast.childStage, .shade).color }
    private var skin: Color { ArtColor.skin(cast.childSkin, .base).color }
    private var skinShade: Color { ArtColor.skin(cast.childSkin, .shade).color }

    private func mix(_ crawling: Double, _ sitting: Double) -> Double { crawling + (sitting - crawling) * pose.up }
    private func mix(_ crawling: CGPoint, _ sitting: CGPoint) -> CGPoint {
        CGPoint(x: mix(crawling.x, sitting.x), y: mix(crawling.y, sitting.y))
    }

    func draw(in context: GraphicsContext) {
        var context = context
        let turn = pose.turn, wide = 1 - abs(turn), up = pose.up
        context.translateBy(x: pose.place.x, y: pose.place.y)
        context.scaleBy(x: scale, y: scale)
        // The shade it sits in.
        context.oval(5, 1, mix(66, 60), 17, Color(red: 0.06, green: 0.22, blue: 0.12).opacity(0.38))
        context.rotate(by: .degrees(pose.lean * up))

        let gait = pose.stride * 2 * .pi, going = pose.going * (1 - up)
        let bob = abs(sin(gait)) * 1.8 * going + pose.bounce * 1.8 * pose.laugh
        let hip = CGPoint(x: mix(-14 * turn, -turn), y: mix(-25, -14) - bob * 0.5)
        let chest = CGPoint(x: mix(11 * turn, 1.5 * turn), y: mix(-30, -26) - bob)
        let head = CGPoint(x: pose.head.x, y: pose.head.y - bob * 1.2)

        // Sitting, both legs lie in front of it.
        if up < 0.5 { for side in order(near: false) { leg(side, hip, gait, going, wide, in: context) } }
        let hands = [-1.0, 1].map { hand($0, chest, head, gait, going, wide) }
        func arm(_ side: Double, overFace: Bool) {
            let hand = hands[side < 0 ? 0 : 1]
            guard (hand.tip.y < head.y + 21 && up > 0.5) == overFace else { return }
            self.arm(side, hand, in: context)
        }
        // The far arm goes behind the body only while it crawls.
        if up < 0.5 { for side in order(near: false) { arm(side, overFace: false) } }
        let parts = headParts
        for part in parts where part.part == "hairBehind" { paintHead(part, head, in: context) }
        body(from: hip, to: chest, in: context)
        for side in up < 0.5 ? order(near: true) : [-1, 1] { leg(side, hip, gait, going, wide, in: context) }
        if up < 0.5 {
            for side in order(near: true) { arm(side, overFace: false) }
        } else {
            for side in [-1.0, 1] { arm(side, overFace: false) }
        }
        for part in parts where part.part != "hairBehind" { paintHead(part, head, in: context) }
        for side in [-1.0, 1] { arm(side, overFace: true) }
    }

    /// Facing right, its own right side is towards us: the one drawn on the left when it sits.
    private func order(near: Bool) -> [Double] { [(pose.turn >= 0) == near ? -1 : 1] }
    private func isFar(_ side: Double) -> Bool { side * pose.turn > 0 }

    private func body(from hip: CGPoint, to chest: CGPoint, in context: GraphicsContext) {
        let width = mix(25, 31)
        let shading = GraphicsContext.Shading.linearGradient(
            Gradient(colors: [clothes, shade]), startPoint: CGPoint(x: 0, y: chest.y - 16), endPoint: CGPoint(x: 0, y: hip.y + 20)
        )
        var path = Path()
        path.move(to: hip)
        path.addQuadCurve(to: chest, control: CGPoint(x: (hip.x + chest.x) / 2, y: (hip.y + chest.y) / 2 + mix(2.5, 0)))
        context.stroke(path, with: shading, style: StrokeStyle(lineWidth: width, lineCap: .round))
        // The nappy makes it round behind.
        let round = mix(27, 33)
        context.fill(Path(ellipseIn: CGRect(x: hip.x - round / 2, y: hip.y - round / 2 + 1, width: round, height: round * 0.94)), with: shading)
        // The star on its front, seen when it sits up.
        var star = Path()
        for index in 0..<10 {
            let out = index.isMultiple(of: 2) ? 5.4 : 2.4, around = Double(index) * .pi / 5 - .pi / 2
            let point = CGPoint(x: chest.x + pose.turn * 4 + cos(around) * out, y: chest.y + 9 + sin(around) * out)
            if index == 0 { star.move(to: point) } else { star.addLine(to: point) }
        }
        star.closeSubpath()
        context.fill(star, with: .color(.white.opacity(0.9 * max(0, pose.up * 1.6 - 0.6))))
    }

    private func leg(_ side: Double, _ hip: CGPoint, _ gait: Double, _ going: Double, _ wide: Double, in context: GraphicsContext) {
        let turn = pose.turn, far = isFar(side) ? 1.0 : 0
        let step = sin(gait + (side < 0 ? 0 : .pi)) * going, lift = max(0, cos(gait + (side < 0 ? 0 : .pi))) * 3 * going
        let from = CGPoint(x: hip.x + mix(side * 6 * wide + far * 3 * turn, side * 8), y: hip.y + mix(4, 4))
        // On all fours the knee is under the hip and the foot trails; on its bottom the knees stand up and the soles face us.
        let knee = mix(
            CGPoint(x: (-9 + step * 7 + far * 4) * turn + side * 11 * wide, y: -5 - lift - far * 1.5),
            CGPoint(x: side * 18, y: -14)
        )
        let foot = mix(
            CGPoint(x: (-31 + step * 6 + far * 4) * turn + side * 12 * wide, y: -5 - far * 1.5 - lift * 0.6),
            CGPoint(x: side * 30, y: -7)
        )
        let isBack = far > 0 && pose.up < 0.5
        let color = isBack ? shade : clothes, edge = shade.opacity(isBack ? 0 : 0.9)
        let cuff = CGPoint(x: knee.x + (foot.x - knee.x) * 0.72, y: knee.y + (foot.y - knee.y) * 0.72)
        // A darker edge keeps the leg apart from the tummy, also where both are yellow.
        context.line([from, knee], 14.5, edge)
        context.line([knee, cuff], 12.5, edge)
        context.line([from, knee], 12.2, color)
        context.line([knee, cuff], 10.2, color)
        // The knee, round, with the light on it.
        context.oval(knee.x, knee.y, 13.5, 13.5, color)
        context.oval(knee.x - 1, knee.y - 2.4, 7, 5, .white.opacity(isBack ? 0.1 : 0.28))
        context.line([cuff, CGPoint(x: cuff.x + (foot.x - knee.x) * 0.04, y: cuff.y + (foot.y - knee.y) * 0.04)], 10.6, shade)
        // A whole foot: behind it on its toes, in front of it sole to us.
        let toes = max(0, pose.up * 2 - 1), behind = 1 - pose.up
        var context = context
        context.translateBy(x: foot.x + (foot.x - knee.x) * 0.1, y: foot.y - 1)
        context.rotate(by: .radians(side * 0.3 * pose.up - turn * 0.5 * behind))
        for toe in -2...2 {
            let out = Double(toe)
            context.oval(out * 2.7, -7.6 + abs(out) * 0.9, 3.6, 4, skin.opacity(toes))
        }
        context.oval(0, 0, mix(9.5, 13), mix(14, 15.5), skinShade)
        context.oval(0, -0.5, mix(8.6, 12), mix(13, 14.5), skin)
        context.oval(0, 2.6, 6, 5, skinShade.opacity(0.55 * toes))
        context.oval(0, -3.6, 7.6, 3.4, skinShade.opacity(0.35 * toes))
    }

    private struct Arm { let shoulder, bend, tip: CGPoint, isReaching: Double }

    private func hand(_ side: Double, _ chest: CGPoint, _ head: CGPoint, _ gait: Double, _ going: Double, _ wide: Double) -> Arm {
        let turn = pose.turn, index = side < 0 ? 0 : 1
        // A hand goes with the knee of the other side.
        let phase = gait + (side < 0 ? .pi : 0)
        let step = sin(phase) * going, lift = max(0, cos(phase)) * 5 * going
        let shoulder = CGPoint(x: chest.x + mix(side * 11 * wide + (isFar(side) ? 3 * turn : -turn), side * 13), y: chest.y + mix(1, -3))
        let rest = mix(
            CGPoint(x: (17 + step * 8) * turn + side * 11 * wide, y: -3 - lift - (isFar(side) ? 1.5 : 0)),
            CGPoint(x: side * 15, y: -10 + chest.y + 26)
        )
        let reach = pose.reach[index]
        var wish = CGPoint(x: (pose.hands[index].x - pose.place.x) / scale, y: (pose.hands[index].y - pose.place.y) / scale)
        let away = hypot(wish.x - shoulder.x, wish.y - shoulder.y), longest = 30.0
        if away > longest {
            wish = CGPoint(x: shoulder.x + (wish.x - shoulder.x) / away * longest, y: shoulder.y + (wish.y - shoulder.y) / away * longest)
        }
        var tip = CGPoint(x: rest.x + (wish.x - rest.x) * reach, y: rest.y + (wish.y - rest.y) * reach)
        // Beside its head, never at its face: nothing goes near the mouth.
        let level = min(1, max(0, (-24 - tip.y) / 10)), clear = head.x + side * 29 * level + side * (1 - level) * -60
        if side * (tip.x - clear) < 0 { tip.x = clear }
        let length = hypot(tip.x - shoulder.x, tip.y - shoulder.y), slack = max(0, 26 - length) * 0.55
        let bend = CGPoint(x: (shoulder.x + tip.x) / 2 + side * slack, y: (shoulder.y + tip.y) / 2 + slack * 0.35)
        return Arm(shoulder: shoulder, bend: bend, tip: tip, isReaching: reach)
    }

    private func arm(_ side: Double, _ arm: Arm, in context: GraphicsContext) {
        let tip = arm.tip, from = arm.bend
        let length = max(0.1, hypot(tip.x - from.x, tip.y - from.y))
        let way = CGVector(dx: (tip.x - from.x) / length, dy: (tip.y - from.y) / length)
        let open = arm.isReaching * (1 - pose.grip)
        for finger in -1...1 {
            let spread = Double(finger) * 0.55, x = way.dx * cos(spread) - way.dy * sin(spread), y = way.dx * sin(spread) + way.dy * cos(spread)
            context.line([tip, CGPoint(x: tip.x + x * (2.5 + 5 * open), y: tip.y + y * (2.5 + 5 * open))], 3.1, skin)
        }
        context.oval(tip.x, tip.y, 9.6, 9.6, skin)
        // The knuckles, round what it holds.
        for finger in 0..<3 {
            let across = (Double(finger) - 1) * 2.7
            context.oval(tip.x + way.dx * 2.6 - way.dy * across, tip.y + way.dy * 2.6 + way.dx * across, 1, 2.6,
                         skinShade.opacity(pose.grip * arm.isReaching), turn: atan2(way.dy, way.dx) + .pi / 2)
        }
        let wrist = CGPoint(x: tip.x - way.dx * 5.5, y: tip.y - way.dy * 5.5)
        context.line([arm.shoulder, arm.bend, wrist], 9.6, shade)
        context.line([arm.shoulder, arm.bend, wrist].map { CGPoint(x: $0.x - 0.8, y: $0.y - 1) }, 6.4, clothes.opacity(0.75))
    }

    // MARK: Its head, as it is drawn everywhere

    private var headParts: [ArtNode] {
        var idle = HeroPose()
        idle.eyeScale = max(0.12, pose.eyes * (1 - 0.45 * pose.laugh))
        idle.look = pose.look.dx * 1.2
        idle.sway = sin(pose.stride * 2 * .pi) * 3 * pose.going + pose.bounce * 3 * pose.laugh
        let parts = GameChildHead.parts(
            stage: cast.childStage, gender: cast.childGender, skin: cast.childSkin, features: cast.childFeatures,
            look: ArtVector(x: pose.look.dx, y: pose.look.dy), isLaughing: false, idle: idle
        )
        let laugh = pose.laugh
        return parts.map { part in
            guard part.part == "face" else { return part }
            return part.replacing(["mouth"]) { mouth in
                var mouth = mouth
                mouth.content = .shape(.mouth(openness: 0.12 + 0.83 * laugh), size: ArtSize(width: 9 + 2.5 * laugh, height: 6 + 1.5 * laugh),
                                       paint: .solid(.ink(.ink, 0.85)))
                return mouth
            }
        }
    }

    private func paintHead(_ part: ArtNode, _ place: CGPoint, in context: GraphicsContext) {
        var context = context
        context.translateBy(x: place.x, y: place.y)
        context.rotate(by: .degrees(pose.look.dx * 6 + pose.bounce * 2.5 * pose.laugh))
        context.paint(part)
    }
}
