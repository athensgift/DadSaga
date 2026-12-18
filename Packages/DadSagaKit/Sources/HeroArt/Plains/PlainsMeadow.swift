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

    private let turf: PlainsGrass
    private let passes: MetalPasses?
    private let cast: PlainsCast
    private let scene: Scene

    /// `passes`: the grass's shader, once it is compiled; until then the lawn shows under the sky alone.
    package init(grass: PlainsGrass, passes: MetalPasses?, cast: PlainsCast, scene: Scene) {
        turf = grass
        self.passes = passes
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
            PlainsTurfLayer(blades: grass.all, ovals: grass.behind, light: light, passes: passes)
            figures
            PlainsTurfLayer(blades: grass.front, ovals: grass.inFront, light: light, passes: passes)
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
                let scale = PlainsCrawler.size * turf.scale(at: child.place.y)
                PlainsCrawlerArt(cast: cast, pose: child, scale: scale).draw(in: context)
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
        var standing = [PlainsGrass.Standing(place: child.place, half: 50 * size, high: 78 * size)]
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
        light.top = Float(PlainsGrass.top(in: size))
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
        let size = 34 * turf.scale(at: scene.patch.y), shown = scene.patchShown, centre = scene.patch
        context.oval(centre.x, centre.y, size * 1.5, size * 1.5, .white.opacity(0.28 * shown))
        context.oval(centre.x, centre.y, size, size, .white.opacity(0.78 * shown))
        guard scene.patchRing < 1 else { return }
        let wide = size * (1 + 2.6 * scene.patchRing)
        let ring = CGRect(x: centre.x - wide / 2, y: centre.y - wide / 2, width: wide, height: wide)
        context.stroke(Path(ellipseIn: ring), with: .color(.white.opacity(0.85 * shown * (1 - scene.patchRing))), lineWidth: 3)
    }

    private static let bow = [
        Color(red: 1, green: 0.62, blue: 0.60), Color(red: 1, green: 0.80, blue: 0.56), Color(red: 1, green: 0.96, blue: 0.62),
        Color(red: 0.70, green: 0.96, blue: 0.66), Color(red: 0.64, green: 0.88, blue: 1), Color(red: 0.84, green: 0.72, blue: 1)
    ]

    private func drawBow(in context: GraphicsContext) {
        guard scene.bowShown > 0.01 else { return }
        for (index, color) in Self.bow.enumerated() {
            var arc = Path()
            arc.addArc(
                center: scene.bow, radius: 92 - Double(index) * 4.6, startAngle: .degrees(196), endAngle: .degrees(344),
                clockwise: false
            )
            context.stroke(arc, with: .linearGradient(
                Gradient(colors: [color.opacity(0.72 * scene.bowShown), color.opacity(0)]),
                startPoint: CGPoint(x: 0, y: scene.bow.y - 92), endPoint: CGPoint(x: 0, y: scene.bow.y - 18)
            ), style: StrokeStyle(lineWidth: 5.4))
        }
    }
}
