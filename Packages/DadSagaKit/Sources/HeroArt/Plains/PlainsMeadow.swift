import Foundation
import SwiftUI

/// A dewy meadow early in the morning, filling the screen: the toy's picture. Everything that moves is told to it.
public struct PlainsMeadow: View {
    public struct Scene {
        public var child = PlainsCrawler()
        public var critters: [PlainsCritter] = []
        /// The shade of his hand, and how much of it there is.
        public var hand = CGPoint.zero
        public var handShown = 0.0
        /// A patch of sun that strokes the grass when nobody does.
        public var patch = CGPoint.zero
        public var patchShown = 0.0
        /// The ring where it lands, 0 to 1 of its way out.
        public var patchRing = 1.0
        /// How high the sun is, 0 to 1.
        public var sun = 0.3
        /// The small bow in the spray.
        public var bow = CGPoint.zero
        public var bowShown = 0.0

        public init() {}
    }

    private let turf: PlainsTurf
    private let cast: PlainsCast
    private let scene: Scene

    public init(turf: PlainsTurf, cast: PlainsCast, scene: Scene) {
        self.turf = turf
        self.cast = cast
        self.scene = scene
    }

    /// Points for each of the meadow's units, on a screen of `size`.
    public static func unit(in size: CGSize) -> Double { max(0.1, min(size.width, size.height) / 390) }

    public var body: some View {
        ZStack {
            // The sky only now and then: the sun is slow.
            PlainsSky(sun: (scene.sun * 120).rounded() / 120).equatable()
            #if canImport(UIKit)
            let grass = grass
            PlainsTurfLayer(blades: grass.all, ovals: grass.behind, light: light)
            figures
            PlainsTurfLayer(blades: grass.front, ovals: grass.inFront, light: light)
            #endif
        }
        .environment(\.colorScheme, .light)
        .accessibilityHidden(true)
    }

    private var figures: some View {
        Canvas { context, size in
            let unit = Self.unit(in: size)
            context.scaleBy(x: unit, y: unit)
            drawBow(in: context)
            drawCall(in: context)
            let context = context
            var actors: [(y: Double, draw: () -> Void)] = scene.critters.map { critter in
                (critter.ground.y, {
                    PlainsCritterArt(critter: critter, scale: turf.scale(at: critter.ground.y)).draw(in: context)
                })
            }
            let child = scene.child
            actors.append((child.place.y, {
                PlainsCrawlerArt(cast: cast, pose: child, scale: PlainsCrawler.size * turf.scale(at: child.place.y)).draw(in: context)
            }))
            for actor in actors.sorted(by: { $0.y < $1.y }) { actor.draw() }
        }
    }

    // MARK: The grass round them

    private struct Grass {
        var all: [PlainsBladeInstance] = [], front: [PlainsBladeInstance] = []
        var behind: [PlainsOvalInstance] = [], inFront: [PlainsOvalInstance] = []
    }

    private var grass: Grass {
        var grass = Grass()
        let child = scene.child, size = PlainsCrawler.size * turf.scale(at: child.place.y)
        var standing = [PlainsTurf.Standing(place: child.place, half: 50 * size, high: 78 * size)]
        for critter in scene.critters where critter.height < 60 {
            let scale = turf.scale(at: critter.ground.y)
            let (half, high) = critter.kind == .hedgehog ? (44.0, 34.0) : (18, 22)
            standing.append(.init(place: critter.ground, half: half * scale, high: high * scale + critter.height))
        }
        turf.blades(inFrontOf: nil, into: &grass.all)
        turf.blades(inFrontOf: standing, into: &grass.front)
        turf.daisies(where: { $0.y <= child.place.y }, into: &grass.behind)
        turf.daisies(where: { $0.y > child.place.y }, into: &grass.inFront)
        // None over its face: only what falls nearer to us than it sits.
        turf.drops(where: { $0.y > child.place.y + 4 }, into: &grass.inFront)
        turf.drops(where: { $0.y <= child.place.y + 4 }, into: &grass.behind)
        return grass
    }

    private var light: PlainsLight {
        let size = turf.size, sun = PlainsSky.sun(scene.sun, in: size)
        func point(_ point: CGPoint) -> SIMD2<Float> { SIMD2(Float(point.x), Float(point.y)) }
        var light = PlainsLight()
        light.size = SIMD2(Float(size.width), Float(size.height))
        light.sun = point(sun)
        light.hand = point(scene.hand)
        light.patch = point(scene.patch)
        light.top = Float(PlainsTurf.top(in: size))
        light.high = Float(scene.sun)
        light.handShown = Float(scene.handShown)
        light.handScale = Float(turf.scale(at: scene.hand.y) * 1.05)
        light.patchShown = Float(scene.patchShown)
        light.patchReach = Float(70 * turf.scale(at: scene.patch.y))
        light.time = Float(turf.clock.truncatingRemainder(dividingBy: 6283.185))
        return light
    }

    /// Where a fingertip could go: a soft round light that lands and strokes.
    private func drawCall(in context: GraphicsContext) {
        guard scene.patchShown > 0.01 else { return }
        let size = 34 * turf.scale(at: scene.patch.y), shown = scene.patchShown, at = scene.patch
        context.oval(at.x, at.y, size * 1.5, size * 1.5, .white.opacity(0.28 * shown))
        context.oval(at.x, at.y, size, size, .white.opacity(0.78 * shown))
        guard scene.patchRing < 1 else { return }
        let wide = size * (1 + 2.6 * scene.patchRing)
        context.stroke(Path(ellipseIn: CGRect(x: at.x - wide / 2, y: at.y - wide / 2, width: wide, height: wide)),
                       with: .color(.white.opacity(0.85 * shown * (1 - scene.patchRing))), lineWidth: 3)
    }

    private func drawBow(in context: GraphicsContext) {
        guard scene.bowShown > 0.01 else { return }
        let colors: [Color] = [(1, 0.62, 0.60), (1, 0.80, 0.56), (1, 0.96, 0.62), (0.70, 0.96, 0.66), (0.64, 0.88, 1), (0.84, 0.72, 1)]
            .map { (color: (Double, Double, Double)) in Color(red: color.0, green: color.1, blue: color.2) }
        for (index, color) in colors.enumerated() {
            var arc = Path()
            arc.addArc(center: scene.bow, radius: 92 - Double(index) * 4.6, startAngle: .degrees(196), endAngle: .degrees(344), clockwise: false)
            context.stroke(arc, with: .linearGradient(
                Gradient(colors: [color.opacity(0.72 * scene.bowShown), color.opacity(0)]),
                startPoint: CGPoint(x: 0, y: scene.bow.y - 92), endPoint: CGPoint(x: 0, y: scene.bow.y - 18)
            ), style: StrokeStyle(lineWidth: 5.4))
        }
    }
}

/// The sky, the hills and the hedge, with the sun where it is.
struct PlainsSky: View, Equatable {
    let sun: Double

    static func sun(_ high: Double, in size: CGSize) -> CGPoint {
        let top = PlainsTurf.top(in: size)
        return CGPoint(x: size.width * (0.66 + 0.12 * high), y: top * (0.62 - 0.38 * high))
    }

    var body: some View {
        Canvas { context, whole in
            let unit = PlainsMeadow.unit(in: whole), size = CGSize(width: whole.width / unit, height: whole.height / unit)
            context.scaleBy(x: unit, y: unit)
            draw(in: context, size)
        }
    }

    private func blend(_ low: (Double, Double, Double), _ high: (Double, Double, Double)) -> Color {
        Color(red: low.0 + (high.0 - low.0) * sun, green: low.1 + (high.1 - low.1) * sun, blue: low.2 + (high.2 - low.2) * sun)
    }

    private func draw(in context: GraphicsContext, _ size: CGSize) {
        let top = PlainsTurf.top(in: size), all = Path(CGRect(origin: .zero, size: size))
        context.fill(all, with: .linearGradient(
            Gradient(colors: [blend((0.62, 0.78, 0.90), (0.49, 0.76, 0.94)), blend((1, 0.84, 0.66), (0.93, 0.95, 0.88))]),
            startPoint: .zero, endPoint: CGPoint(x: 0, y: top * 0.95)
        ))
        let sun = Self.sun(self.sun, in: size)
        context.fill(all, with: .radialGradient(
            Gradient(colors: [Color(red: 1, green: 0.93, blue: 0.68).opacity(0.95), Color(red: 1, green: 0.88, blue: 0.6).opacity(0.35), .clear]),
            center: sun, startRadius: 12, endRadius: 170
        ))
        context.oval(sun.x, sun.y, 38, 38, Color(red: 1, green: 0.97, blue: 0.84))
        for (x, y, wide) in [(0.36, 0.30, 70.0), (0.93, 0.22, 56), (0.12, 0.62, 48)] {
            for (across, rise, part, high) in [(0.0, 0.0, 1.0, 0.2), (-0.16, -0.08, 0.42, 0.28), (0.14, -0.11, 0.5, 0.34)] {
                context.oval(size.width * x + across * wide, top * y + rise * wide, part * wide, high * wide, .white.opacity(0.7))
            }
        }
        hills(context, size, y: top - 46, wide: 250, shift: 30, blend((0.74, 0.82, 0.74), (0.72, 0.85, 0.76)))
        hills(context, size, y: top - 33, wide: 190, shift: -60, blend((0.62, 0.76, 0.62), (0.60, 0.79, 0.62)))
        // The hedge, its lighter clumps where the sun is.
        for (row, color) in [
            Color(red: 0.36, green: 0.58, blue: 0.40), Color(red: 0.44, green: 0.67, blue: 0.44), Color(red: 0.54, green: 0.76, blue: 0.50)
        ].enumerated() {
            for index in -1...Int(size.width / 17) + 1 {
                let dice = Double((index * 7 + row * 5 + 22) % 11) / 11
                let radius = [16.0, 12, 8][row] + dice * 6
                context.oval(Double(index) * 17 + dice * 12, top - [12.0, 5, 10][row] - dice * [9.0, 5, 11][row], radius * 2.1, radius * 1.8, color)
            }
        }
        context.fill(Path(CGRect(x: 0, y: top - 8, width: size.width, height: size.height)), with: .linearGradient(
            Gradient(colors: [Color(red: 0.62, green: 0.76, blue: 0.56), Color(red: 0.28, green: 0.52, blue: 0.32), Color(red: 0.12, green: 0.36, blue: 0.2)]), startPoint: CGPoint(x: 0, y: top - 8), endPoint: CGPoint(x: 0, y: size.height)
        ))
        // The last of the night's mist, along the hedge.
        context.fill(Path(CGRect(x: 0, y: top - 42, width: size.width, height: 60)), with: .linearGradient(
            Gradient(colors: [.white.opacity(0), .white.opacity(0.42 - 0.25 * self.sun), .white.opacity(0)]),
            startPoint: CGPoint(x: 0, y: top - 42), endPoint: CGPoint(x: 0, y: top + 18)
        ))
    }

    private func hills(_ context: GraphicsContext, _ size: CGSize, y: Double, wide: Double, shift: Double, _ color: Color) {
        var path = Path()
        for index in -1...Int(size.width / wide * 1.6) + 1 {
            path.addEllipse(in: CGRect(x: shift + Double(index) * wide * 0.66 - wide / 2, y: y, width: wide, height: 90))
        }
        context.fill(path, with: .color(color))
    }
}
