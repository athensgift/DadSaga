import Foundation
import SwiftUI

/// The small life of the meadow. Nobody catches it: it goes when it likes.
public struct PlainsCritter: Identifiable {
    public enum Kind: Sendable { case ladybird, snail, butterfly, grasshopper, hedgehog }

    public let id: Int
    public let kind: Kind
    /// Where it is on the meadow: the rows in front of it cover its feet.
    public var ground: CGPoint
    /// How high over it.
    public var height = 0.0
    /// Which way it faces: -1 left, 1 right.
    public var side = 1.0
    /// Its steps or its wings' beat, in turns.
    public var phase = 0.0
    /// Wings spread, legs stretched, or out of its shell: 0 to 1.
    public var open = 0.0
    public var horns = 0.0
    /// Radians, clockwise.
    public var tilt = 0.0
    /// 0 to 1: out of the grass.
    public var shown = 0.0
    /// Which of its colours.
    public var look = 0

    public init(id: Int, kind: Kind, ground: CGPoint) {
        self.id = id
        self.kind = kind
        self.ground = ground
    }
}

struct PlainsCritterArt {
    let critter: PlainsCritter
    let scale: Double

    private static let ink = Color(red: 0.16, green: 0.14, blue: 0.16)

    func draw(in context: GraphicsContext) {
        var context = context
        let shown = min(1, max(0, critter.shown))
        guard shown > 0.01 else { return }
        if critter.kind != .ladybird, critter.kind != .hedgehog {
            // Its shade, fainter the higher it is.
            let near = max(0, 1 - critter.height / 190)
            context.oval(critter.ground.x + 2, critter.ground.y, 30 * scale * (0.5 + near * 0.5), 8 * scale,
                         Color(red: 0.06, green: 0.22, blue: 0.12).opacity(0.3 * near * shown))
        }
        context.translateBy(x: critter.ground.x, y: critter.ground.y - critter.height)
        context.opacity = min(1, shown * 2.5)
        let size = scale * (0.45 + 0.55 * shown)
        context.scaleBy(x: size, y: size)
        switch critter.kind {
        case .ladybird: ladybird(context)
        case .snail: snail(context)
        case .butterfly: butterfly(context)
        case .grasshopper: grasshopper(context)
        case .hedgehog:
            context.translateBy(x: 0, y: -13)
            context.scaleBy(x: critter.side * 1.95, y: 1.95)
            context.paint(PlainsThings.hedgehog(stride: critter.phase, glance: critter.open))
        }
    }

    /// From above, walking up.
    private func ladybird(_ base: GraphicsContext) {
        var context = base
        context.rotate(by: .radians(critter.tilt))
        context.scaleBy(x: 1.35, y: 1.35)
        let open = critter.open
        for side in [-1.0, 1] {
            for leg in 0..<3 {
                let step = sin(critter.phase * 2 * .pi + Double(leg) * 2.1 + side) * 1.1 * (1 - open)
                let hip = CGPoint(x: side * 4, y: Double(leg) * 3.4 - 3)
                context.line([hip, CGPoint(x: side * 7.6, y: Double(leg) * 3.9 - 4 + step)], 1, Self.ink)
            }
        }
        if open > 0.02 {
            let beat = 0.75 + 0.25 * sin(critter.phase * 2 * .pi)
            for side in [-1.0, 1] {
                context.oval(
                    side * 7.5 * open, 4, 8 * open * beat + 1, 15, Color(white: 0.96).opacity(0.75), turn: -side * 0.75 * open
                )
            }
            context.oval(0, 1.5, 7, 12, Self.ink)
        }
        context.oval(0, -6.4, 7.4, 6, Self.ink)
        context.oval(-2.2, -7.3, 1.7, 1.7, .white)
        context.oval(2.2, -7.3, 1.7, 1.7, .white)
        for side in [-1.0, 1] {
            context.line([CGPoint(x: side * 1.4, y: -9), CGPoint(x: side * 3, y: -11.6)], 0.8, Self.ink)
            // One half of its back, hinged at the neck.
            var half = context
            half.translateBy(x: side * 0.4, y: -4.4)
            half.rotate(by: .radians(-side * 1.05 * open))
            var shell = Path()
            shell.move(to: .zero)
            shell.addCurve(
                to: CGPoint(x: 0, y: 12.6), control1: CGPoint(x: side * 8.6, y: 0), control2: CGPoint(x: side * 8, y: 12)
            )
            shell.closeSubpath()
            half.fill(shell, with: .linearGradient(
                Gradient(colors: [Color(red: 0.95, green: 0.31, blue: 0.22), Color(red: 0.80, green: 0.15, blue: 0.14)]),
                startPoint: .zero, endPoint: CGPoint(x: 0, y: 13)
            ))
            half.oval(side * 3.3, 3.6, 2.5, 2.7, Self.ink)
            half.oval(side * 2.4, 8.4, 2.5, 2.7, Self.ink)
            half.oval(side * 2, 1.9, 2.6, 1, .white.opacity(0.5), turn: side * 0.4)
        }
        if open < 0.4 { context.line([CGPoint(x: 0, y: -4), CGPoint(x: 0, y: 8)], 0.8, Self.ink.opacity(1 - open * 2.5)) }
    }

    private func snail(_ base: GraphicsContext) {
        var context = base
        context.translateBy(x: 0, y: -5)
        context.scaleBy(x: critter.side * 1.25, y: 1.25)
        let out = critter.open, horns = critter.horns
        let flesh = Color(red: 0.93, green: 0.79, blue: 0.60), dark = Color(red: 0.78, green: 0.60, blue: 0.42)
        let ripple = sin(critter.phase * 2 * .pi) * 1.2
        // Its foot along the ground, its neck up.
        context.line([CGPoint(x: -13 * out - 2 - ripple, y: -2.5), CGPoint(x: 11 * out + ripple, y: -2.5)], 5.5, dark)
        context.line([CGPoint(x: -11 * out - 2, y: -3.4), CGPoint(x: 10 * out, y: -3.6)], 5, flesh)
        let head = CGPoint(x: 6 + 12 * out, y: -5 - 9 * out)
        for (index, side) in [-1.0, 1].enumerated() {
            let long = 10 * horns, sway = sin(critter.phase * 2.4 + Double(index)) * 0.8
            let tip = CGPoint(x: head.x + 1.5 + side * 2.6 * horns + sway, y: head.y - 2 - long)
            context.line([CGPoint(x: head.x + side, y: head.y - 1), tip], 1.7, dark)
            context.oval(tip.x, tip.y, 2 + 1.6 * horns, 2 + 1.6 * horns, Self.ink)
            context.oval(tip.x + 0.4, tip.y - 0.5, 1 * horns, 1 * horns, .white)
        }
        context.line([CGPoint(x: 5 * out, y: -4), CGPoint(x: 12 * out + 2, y: -3), head], 6.6, flesh)
        context.oval(head.x, head.y, 8.4 * (0.5 + out * 0.5), 7.4 * (0.5 + out * 0.5), flesh)
        if out > 0.5 {
            context.line([
                CGPoint(x: head.x + 1, y: head.y + 1.4), CGPoint(x: head.x + 2.5, y: head.y + 2.3),
                CGPoint(x: head.x + 3.6, y: head.y + 1)
            ], 0.9, Self.ink.opacity(out * 2 - 1))
        }
        // The shell, a sun-warmed swirl.
        let shell = CGRect(x: -14, y: -24, width: 24, height: 23)
        context.fill(Path(ellipseIn: shell), with: .linearGradient(
            Gradient(colors: [Color(red: 0.96, green: 0.66, blue: 0.36), Color(red: 0.72, green: 0.38, blue: 0.24)]),
            startPoint: CGPoint(x: -6, y: -24), endPoint: CGPoint(x: 2, y: 0)
        ))
        var swirl = Path()
        for step in 0...34 {
            let part = Double(step) / 34, around = part * 4.4 * .pi + 0.6, far = 10.2 * (1 - part * 0.92)
            let point = CGPoint(x: -2 + cos(around) * far, y: -12.5 + sin(around) * far * 0.96)
            if step == 0 { swirl.move(to: point) } else { swirl.addLine(to: point) }
        }
        context.stroke(
            swirl, with: .color(Color(red: 0.55, green: 0.26, blue: 0.18).opacity(0.75)),
            style: StrokeStyle(lineWidth: 1.7, lineCap: .round)
        )
        context.oval(-7, -19, 6, 3, .white.opacity(0.45), turn: -0.6)
    }

    private static let wings: [(Color, Color)] = [
        (Color(red: 1.0, green: 0.62, blue: 0.22), Color(red: 0.86, green: 0.36, blue: 0.16)),
        (Color(red: 0.45, green: 0.68, blue: 0.98), Color(red: 0.25, green: 0.42, blue: 0.82)),
        (Color(red: 1.0, green: 0.93, blue: 0.55), Color(red: 0.95, green: 0.70, blue: 0.25))
    ]

    private func butterfly(_ base: GraphicsContext) {
        var context = base
        let (light, dark) = Self.wings[critter.look % Self.wings.count]
        context.rotate(by: .radians(critter.tilt))
        context.scaleBy(x: 1.3, y: 1.3)
        let spread = 0.28 + 0.72 * critter.open
        for side in [-1.0, 1] {
            var wing = context
            wing.scaleBy(x: side * spread, y: 1)
            wing.oval(8.5, 6, 11, 12.5, dark, turn: -0.5)
            wing.oval(8, 5.6, 7.6, 9, light, turn: -0.5)
            wing.oval(9.6, -6, 14, 17.5, dark, turn: 0.75)
            wing.oval(9, -5.4, 10.4, 13.6, light, turn: 0.75)
            wing.oval(12.4, -9.4, 2.8, 2.8, .white.opacity(0.85))
            wing.oval(10, 8, 2.4, 2.4, .white.opacity(0.7))
        }
        for side in [-1.0, 1] {
            context.line([CGPoint(x: 0, y: -8), CGPoint(x: side * 1.4, y: -13), CGPoint(x: side * 4.4, y: -15)], 0.8, Self.ink)
        }
        context.oval(0, 0.5, 3.2, 16, Self.ink)
        context.oval(0, -8, 4.2, 4.2, Self.ink)
    }

    private func grasshopper(_ base: GraphicsContext) {
        var context = base
        context.scaleBy(x: critter.side * 1.2, y: 1.2)
        context.rotate(by: .radians(critter.tilt))
        let open = critter.open
        let light = Color(red: 0.80, green: 0.87, blue: 0.30), green = Color(red: 0.50, green: 0.68, blue: 0.16)
        let dark = Color(red: 0.31, green: 0.48, blue: 0.13)
        // Folded, its long legs stand over its back; stretched, they trail behind it.
        func hind(_ color: Color, _ shift: Double) {
            let hip = CGPoint(x: -3 + shift, y: -7), knee = CGPoint(x: -11 - 6 * open + shift, y: -20 + 15 * open)
            let foot = CGPoint(x: -15 - 17 * open + shift, y: 0 - open)
            context.line([knee, foot], 1.8, color)
            context.line([hip, knee], 4.2, color)
        }
        hind(dark, 3)
        for x in [4.0, 9] { context.line([CGPoint(x: x, y: -6), CGPoint(x: x + 3 - 5 * open, y: -0.5 - open * 2)], 1.6, dark) }
        context.oval(-3, -8, 30, 8.4, green, turn: -0.1)
        context.oval(-6, -10, 24, 5, light, turn: -0.08)
        context.oval(12, -11, 9.5, 11, green, turn: -0.25)
        context.oval(13.4, -13, 3.8, 4.4, Self.ink)
        context.oval(14, -14, 1.4, 1.4, .white)
        context.line([CGPoint(x: 13, y: -9.4), CGPoint(x: 14.6, y: -8.2), CGPoint(x: 16, y: -9.2)], 0.8, Self.ink.opacity(0.7))
        context.line([
            CGPoint(x: 13.5, y: -16), CGPoint(x: 17 - 8 * open, y: -23), CGPoint(x: 23 - 22 * open, y: -24 + 4 * open)
        ], 0.9, dark)
        hind(light, 0)
    }
}
