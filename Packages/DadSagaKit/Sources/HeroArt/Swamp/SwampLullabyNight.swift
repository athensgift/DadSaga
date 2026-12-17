import SwiftUI

/// Everything of the night that moves or answers a touch, in the canvas's units.
struct SwampLullabyNight {
    let visible: CGRect
    let scene: SwampLullaby

    private var shore: CGFloat { SwampLullaby.shore }
    private var hush: Double { scene.sleep }

    // MARK: Sky

    func drawSky(in context: inout GraphicsContext) {
        let sky = CGRect(x: visible.minX, y: visible.minY, width: visible.width, height: shore - visible.minY)
        context.fill(Path(sky), with: .color(SwampPalette.skyTop.opacity(0.5 * hush)))
        for index in 0..<70 {
            let side: CGFloat = index.isMultiple(of: 6) ? 2.6 : 1.5
            let x = visible.minX + CGFloat((index * 97) % 391) / 391 * visible.width
            let y = visible.minY + CGFloat((index * 53) % 331) / 331 * (shore - 60 - visible.minY)
            let twinkle = 0.8 + 0.2 * GameMotion.wave(scene.drift / 5 + Double(index) * 0.31)
            context.fill(
                Path(ellipseIn: CGRect(x: x, y: y, width: side, height: side)),
                with: .color(.white.opacity((0.45 + 0.35 * hush) * twinkle))
            )
        }
        for star in scene.stars { drawStar(star, in: &context) }
        if let falling = scene.falling { drawFalling(falling, in: &context) }
        drawMoon(in: &context)
    }

    private func drawStar(_ star: SwampLullaby.Mark, in context: inout GraphicsContext) {
        let shown = SwampTurn.ease(star.age, 0, 0.12) * (1 - SwampTurn.ease(star.age, 0.3, 1))
        glow(CGPoint(x: star.x, y: star.y), 20 * star.size, SwampPalette.moon, 0.5 * shown, in: &context)
        let long = 9 * star.size * (0.5 + 0.5 * shown)
        let shape = Path { path in
            for step in 0..<8 {
                let out = step.isMultiple(of: 2) ? long : long * 0.26, turn = Double(step) * 45 + star.age * 40
                let point = CGPoint(x: star.x + out * SwampTurn.cosine(turn), y: star.y + out * SwampTurn.sine(turn))
                if step == 0 { path.move(to: point) } else { path.addLine(to: point) }
            }
            path.closeSubpath()
        }
        context.fill(shape, with: .color(.white.opacity(0.95 * shown)))
    }

    private func drawFalling(_ star: SwampLullaby.Mark, in context: inout GraphicsContext) {
        let way = star.age, shown = SwampTurn.ease(way, 0, 0.15) * (1 - SwampTurn.ease(way, 0.6, 1))
        let head = CGPoint(x: star.x - 190 * way, y: star.y + 74 * way)
        let end = CGPoint(x: head.x + 70, y: head.y - 27)
        let tail = Path { $0.move(to: head); $0.addLine(to: end) }
        let light = Gradient(colors: [SwampPalette.moon.opacity(0.9 * shown), .clear])
        context.stroke(tail, with: .linearGradient(light, startPoint: head, endPoint: end),
                       style: StrokeStyle(lineWidth: 2.6, lineCap: .round))
        glow(head, 12, SwampPalette.moon, 0.8 * shown, in: &context)
    }

    private func drawMoon(in context: inout GraphicsContext) {
        let moon = SwampLullaby.moon, bright = 1 - 0.3 * hush
        glow(moon, 128 + 26 * scene.moonGlow, SwampPalette.moon, 0.42 * bright + 0.2 * scene.moonGlow, in: &context)
        let radius = 38 + 2 * scene.moonGlow
        context.fill(circle(moon, radius), with: .color(Color(rgb: 0xE9DDB4)))
        context.fill(circle(moon, radius), with: .color(SwampPalette.moon.opacity(min(1, bright + scene.moonGlow * 0.4))))
        for (x, y, size) in [(-14.0, -12.0, 7.5), (15, 14, 5), (8, -18, 3.4), (-9, 17, 4)] {
            context.fill(circle(CGPoint(x: moon.x + x, y: moon.y + y), size), with: .color(SwampPalette.crater.opacity(0.6)))
        }
    }

    // MARK: Water

    func drawFarWater(in context: inout GraphicsContext) {
        let moon = SwampLullaby.moon
        for index in 0..<7 {
            let wide = CGFloat(86 - index * 7) + GameMotion.wave(scene.drift / 3.4 + Double(index) * 0.23) * 10
            let x = moon.x + GameMotion.wave(scene.drift / 4.3 + Double(index) * 0.37) * 5
            let line = CGRect(x: x - wide / 2, y: shore + 10 + CGFloat(index) * 11, width: wide, height: 2.6)
            let light = (0.34 - 0.16 * hush) * (1 - Double(index) * 0.09)
            context.fill(Capsule().path(in: line), with: .color(SwampPalette.moon.opacity(light)))
        }
        for index in 0..<4 {
            let drift = GameMotion.wave(scene.drift / 26 + Double(index) * 0.29) * 34
            var patch = context
            patch.translateBy(
                x: visible.minX + visible.width * (0.1 + 0.28 * CGFloat(index)) + drift, y: shore + 6 + CGFloat(index % 2) * 34
            )
            patch.scaleBy(x: 1, y: 0.16)
            glow(.zero, 150, SwampPalette.mist, 0.16 + 0.1 * hush, in: &patch)
        }
        for ring in scene.rings where ring.y < 408 { drawRing(ring, in: &context) }
    }

    func drawNearWater(in context: inout GraphicsContext) {
        let near = SwampLullaby.deckEnd
        // Everything a little darker as it falls asleep; his light and the fireflies stay over it.
        context.fill(Path(visible), with: .color(SwampPalette.skyTop.opacity(0.10 * hush)))
        let deep = [SwampPalette.waterDeep.opacity(0), SwampPalette.skyTop.opacity(0.34 * hush)]
        context.fill(
            Path(CGRect(x: visible.minX, y: near + 14, width: visible.width, height: max(0, visible.maxY - near - 14))),
            with: .linearGradient(Gradient(colors: deep), startPoint: CGPoint(x: 0, y: near + 14),
                                  endPoint: CGPoint(x: 0, y: near + 60))
        )
        // Long quiet lines on the water.
        for index in 0..<9 {
            let y = near + 24 + CGFloat(index) * 17
            guard y < visible.maxY else { break }
            let wide = CGFloat(36 + (index * 29) % 40)
            let x = visible.minX + CGFloat((index * 137) % 390) / 390 * visible.width
                + GameMotion.wave(scene.drift / 6 + Double(index) * 0.21) * 12
            let line = CGRect(x: x - wide / 2, y: y, width: wide, height: 1.8)
            context.fill(Capsule().path(in: line), with: .color(.white.opacity(0.10)))
        }
        drawFish(in: &context)
        for ring in scene.rings where ring.y >= 408 { drawRing(ring, in: &context) }
        for pad in scene.pads { drawPad(pad, in: &context) }
        for frog in scene.frogs.sorted(by: { $0.y < $1.y }) { drawFrog(frog, in: &context) }
        for glint in scene.glints {
            let light = 0.42 * (1 - glint.age) * (1 - glint.age)
            glow(CGPoint(x: glint.x, y: glint.y), 16 + 26 * glint.age, SwampPalette.moon, light, in: &context)
        }
        for fly in scene.flies { drawFly(fly, in: &context) }
        drawCall(in: &context)
    }

    private func drawRing(_ ring: SwampLullaby.Mark, in context: inout GraphicsContext) {
        for index in 0..<3 {
            let part = ring.age * 1.35 - Double(index) * 0.17
            guard part > 0, part < 1 else { continue }
            let soft = 1 - (1 - part) * (1 - part), wide = (12 + 74 * soft) * ring.size
            let shape = CGRect(x: ring.x - wide / 2, y: ring.y - wide * 0.17, width: wide, height: wide * 0.34)
            let light = (0.75 - Double(index) * 0.15) * (1 - part)
            context.stroke(Path(ellipseIn: shape), with: .color(Color(rgb: 0xDDF5EE).opacity(light)),
                           lineWidth: 2.4 * (1 - part * 0.6))
        }
    }

    private func drawFish(in context: inout GraphicsContext) {
        let fish = scene.fish
        guard fish.shown > 0.01 else { return }
        var water = context
        water.translateBy(x: fish.x, y: fish.y)
        water.scaleBy(x: 1, y: 0.55)
        water.rotate(by: .degrees(fish.angle))
        let body = Path { path in
            path.move(to: CGPoint(x: 17, y: 0))
            path.addCurve(to: CGPoint(x: -13, y: fish.tail * 2), control1: CGPoint(x: 10, y: -11),
                          control2: CGPoint(x: -5, y: -8))
            path.addLine(to: CGPoint(x: -25, y: fish.tail * 9 - 8))
            path.addQuadCurve(to: CGPoint(x: -25, y: fish.tail * 9 + 8), control: CGPoint(x: -20, y: fish.tail * 8))
            path.addLine(to: CGPoint(x: -13, y: fish.tail * 2))
            path.addCurve(to: CGPoint(x: 17, y: 0), control1: CGPoint(x: -5, y: 8), control2: CGPoint(x: 10, y: 11))
        }
        water.fill(body, with: .color(Color(rgb: 0xF2B56B).opacity(0.75 * fish.shown)))
        water.fill(Path(ellipseIn: CGRect(x: -4, y: -3, width: 14, height: 6)), with: .color(.white.opacity(0.35 * fish.shown)))
    }

    private func drawPad(_ pad: SwampLullaby.Pad, in context: inout GraphicsContext) {
        var leaf = context
        leaf.translateBy(x: pad.x, y: pad.y + pad.dip)
        leaf.rotate(by: .degrees(pad.tilt))
        leaf.scaleBy(x: pad.size, y: pad.size)
        leaf.fill(Path(ellipseIn: CGRect(x: -36, y: -7, width: 72, height: 21)), with: .color(.black.opacity(0.2)))
        leaf.fill(Path(ellipseIn: CGRect(x: -35, y: -9, width: 70, height: 20)), with: .color(SwampPalette.frogShade))
        leaf.fill(Path(ellipseIn: CGRect(x: -35, y: -11, width: 70, height: 19)), with: .linearGradient(
            Gradient(colors: [Color(rgb: 0x3E9A62), SwampPalette.lily]), startPoint: CGPoint(x: 0, y: -11),
            endPoint: CGPoint(x: 0, y: 8)
        ))
        for x in [-24.0, -12, 3, 18] {
            let vein = Path { $0.move(to: CGPoint(x: 8, y: -4)); $0.addLine(to: CGPoint(x: x, y: x == 3 ? 6 : 3)) }
            leaf.stroke(vein, with: .color(SwampPalette.frogShade.opacity(0.6)), lineWidth: 1)
        }
    }

    // MARK: A frog

    private func drawFrog(_ frog: SwampLullaby.Frog, in context: inout GraphicsContext) {
        let (skin, shade) = [
            (Color(rgb: 0x5BC47F), Color(rgb: 0x2F8A55)), (Color(rgb: 0x8CCB5A), Color(rgb: 0x5A9636)),
            (Color(rgb: 0x53B8A6), Color(rgb: 0x2E8477))
        ][frog.tone % 3]
        let air = min(1, frog.height / 30)
        let shadow = CGRect(x: frog.x - 20 * frog.size, y: frog.y - 4, width: 40 * frog.size, height: 9)
        context.fill(Path(ellipseIn: shadow), with: .color(.black.opacity(0.22 * (1 - air * 0.7))))
        var body = context
        body.translateBy(x: frog.x, y: frog.y - frog.height)
        body.rotate(by: .degrees(frog.lean))
        body.scaleBy(x: frog.size * (1 - frog.stretch * 0.28), y: frog.size * (1 + frog.stretch * 0.42))
        // Its feet, hanging as it flies. Its own zero is where it sits.
        for side in [-1.0, 1] {
            let leg = Path { path in
                path.move(to: CGPoint(x: side * 13, y: -7))
                path.addQuadCurve(to: CGPoint(x: side * (21 - air * 9), y: air * 13),
                                  control: CGPoint(x: side * (27 - air * 8), y: -8 + air * 6))
            }
            body.stroke(leg, with: .color(shade), style: StrokeStyle(lineWidth: 8, lineCap: .round))
        }
        body.fill(Path(ellipseIn: CGRect(x: -22, y: -31, width: 44, height: 32)), with: .linearGradient(
            Gradient(colors: [skin, shade]), startPoint: CGPoint(x: 0, y: -26), endPoint: CGPoint(x: 0, y: 6)
        ))
        let pouch = 15 + frog.throat * 12
        let throat = CGRect(x: -pouch / 2 - 2, y: -13 - frog.throat * 1.5, width: pouch + 4, height: 11 + frog.throat * 8)
        body.fill(Path(ellipseIn: throat), with: .color(SwampPalette.throat.opacity(0.55 + 0.45 * frog.throat)))
        let mouth = Path { path in
            path.move(to: CGPoint(x: -10, y: -17))
            path.addQuadCurve(to: CGPoint(x: 10, y: -17), control: CGPoint(x: 0, y: -12.5))
        }
        body.stroke(mouth, with: .color(SwampPalette.ink.opacity(0.85)), style: StrokeStyle(lineWidth: 1.8, lineCap: .round))
        for side in [-1.0, 1] {
            let eye = CGPoint(x: side * 11, y: -31)
            body.fill(circle(eye, 8.5), with: .color(skin))
            drawEye(eye, open: side > 0 ? max(frog.eyes, frog.peek) : frog.eyes, look: frog.look, in: &body)
        }
    }

    private func drawEye(_ eye: CGPoint, open: Double, look: CGVector, in body: inout GraphicsContext) {
        if open > 0.08 {
            var white = body
            white.translateBy(x: eye.x, y: eye.y + 2 * (1 - open))
            white.scaleBy(x: 1, y: open)
            white.fill(circle(.zero, 6), with: .color(.white))
            white.fill(circle(CGPoint(x: look.dx * 2.4, y: look.dy * 2.2), 3.3), with: .color(SwampPalette.ink))
        }
        if open < 0.12 {
            let y = eye.y + 3
            let lid = Path { path in
                path.move(to: CGPoint(x: eye.x - 5, y: y - 1.5))
                path.addQuadCurve(to: CGPoint(x: eye.x + 5, y: y - 1.5), control: CGPoint(x: eye.x, y: y + 1.5))
            }
            body.stroke(lid, with: .color(SwampPalette.ink.opacity(0.8)), style: StrokeStyle(lineWidth: 1.7, lineCap: .round))
        }
    }

    // MARK: Light

    private func drawFly(_ fly: SwampLullaby.Firefly, in context: inout GraphicsContext) {
        let point = CGPoint(x: fly.x, y: fly.y), bright = min(1, fly.glow)
        glow(point, 9 + 12 * fly.glow, SwampPalette.firefly, 0.6 * bright, in: &context)
        context.fill(circle(point, 1.7 + 1.2 * fly.glow), with: .color(SwampPalette.firefly.opacity(min(1, 0.25 + bright))))
    }

    private func drawCall(in context: inout GraphicsContext) {
        guard let call = scene.call, call.shown > 0 else { return }
        for (index, point) in scene.callTail.enumerated() {
            let part = 1 - Double(index + 1) / Double(scene.callTail.count + 1)
            context.fill(circle(point, 1 + 4.5 * part), with: .color(SwampPalette.firefly.opacity(0.4 * part * call.shown)))
        }
        glow(call.point, 26, SwampPalette.firefly, 0.75 * call.shown, in: &context)
        context.fill(circle(call.point, 5.5), with: .color(.white.opacity(0.95 * call.shown)))
    }

    private func glow(
        _ centre: CGPoint, _ radius: CGFloat, _ color: Color, _ strength: Double, in context: inout GraphicsContext
    ) {
        guard strength > 0.004 else { return }
        let stops = [(0, 1), (0.3, 0.55), (0.6, 0.18), (1, 0)].map { place, part in
            Gradient.Stop(color: color.opacity(strength * part), location: place)
        }
        context.fill(
            circle(centre, radius),
            with: .radialGradient(Gradient(stops: stops), center: centre, startRadius: 0, endRadius: radius)
        )
    }

    private func circle(_ centre: CGPoint, _ radius: CGFloat) -> Path {
        Path(ellipseIn: CGRect(x: centre.x - radius, y: centre.y - radius, width: radius * 2, height: radius * 2))
    }
}
