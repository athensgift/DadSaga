import SwiftUI

/// The things and the room, rough: a few flat shapes each, in the room's units.
enum Draw {
    static let ink = Color(red: 0.13, green: 0.10, blue: 0.16)
    static let wood = Color(red: 0.55, green: 0.37, blue: 0.25)
    static let fur = Color(red: 0.72, green: 0.50, blue: 0.32)
    static let cream = Color(red: 0.93, green: 0.80, blue: 0.62)
    static let yellow = Color(red: 0.98, green: 0.78, blue: 0.26)

    static func oval(_ c: GraphicsContext, _ x: Double, _ y: Double, _ w: Double, _ h: Double, _ color: Color) {
        c.fill(Path(ellipseIn: CGRect(x: x - w / 2, y: y - h / 2, width: w, height: h)), with: .color(color))
    }

    static func box(_ c: GraphicsContext, _ x: Double, _ y: Double, _ w: Double, _ h: Double, _ r: Double, _ color: Color) {
        c.fill(Path(roundedRect: CGRect(x: x, y: y, width: w, height: h), cornerRadius: r), with: .color(color))
    }

    static func line(_ c: GraphicsContext, _ points: [CGPoint], _ color: Color, _ width: Double) {
        var path = Path()
        path.addLines(points)
        c.stroke(path, with: .color(color), style: StrokeStyle(lineWidth: width, lineCap: .round, lineJoin: .round))
    }

    // MARK: The things, their foot at zero

    /// `flip` 0 stands on its foot, 1 is upside down. The same bucket either way: no lid, no hole.
    static func bucket(_ c: GraphicsContext, flip: Double) {
        var c = c
        c.translateBy(x: 0, y: -22)
        c.rotate(by: .degrees(180 * flip))
        var body = Path()
        body.addLines([CGPoint(x: -27, y: -20), CGPoint(x: 27, y: -20), CGPoint(x: 19, y: 22), CGPoint(x: -19, y: 22)])
        body.closeSubpath()
        c.fill(body, with: .color(yellow))
        var handle = Path()
        // It hangs free, down the front.
        handle.addArc(center: CGPoint(x: 0, y: -18), radius: 25, startAngle: .degrees(12), endAngle: .degrees(168), clockwise: false)
        c.stroke(handle, with: .color(.white.opacity(0.85)), lineWidth: 3)
        box(c, -30, -24, 60, 8, 4, Color(red: 1, green: 0.87, blue: 0.45))
    }

    /// `hang` 1 dangles from a finger, 0 sits. `face` from -1, towards the bed, to 1, towards the light.
    static func teddy(_ c: GraphicsContext, hang: Double, legs: Double, ear: Double, face: Double, paw: CGPoint? = nil, half: Double = 0) {
        let dark = Color(red: 0.58, green: 0.38, blue: 0.23)
        for side in [-1.0, 1] {
            var leg = c
            leg.translateBy(x: side * 9, y: -12)
            leg.rotate(by: .degrees(mix(side * -58, legs * (side > 0 ? 1 : 0.8), hang)))
            box(leg, -6.5, -2, 13, 24, 6.5, fur)
            oval(leg, 0, 18, 10, 9, cream)
        }
        for side in [-1.0, 1] {
            if side > 0, let paw { line(c, [CGPoint(x: 10, y: -25), paw], fur, 10); continue }
            var arm = c
            arm.translateBy(x: side * 12, y: -27)
            arm.rotate(by: .degrees(mix(side * -22, side * -14 + legs * 0.6, hang)))
            box(arm, -5, -2, 10, 20, 5, fur)
        }
        oval(c, 0, -19, 32, 35, fur)
        oval(c, face * 3, -17, 20, 23, cream)
        for side in [-1.0, 1] {
            var e = c
            e.translateBy(x: side * 13 - face * 2, y: -54)
            e.rotate(by: .degrees(side > 0 ? ear * 14 : 0))
            oval(e, 0, 0, 14, 14, fur)
            oval(e, 0, 1, 7, 7, cream)
        }
        oval(c, 0, -44, 37, 32, fur)
        oval(c, face * 8, -38, 17, 13, cream)
        oval(c, face * 10, -41, 6, 4.5, dark)
        // Wide open, all night.
        for side in [-1.0, 1] {
            let x = side * 7.5 + face * 6
            oval(c, x, -47.5, 9.5, 10, .white)
            oval(c, x + face * 1.6, -47, 4.6, 5, ink)
        }
        if half > 0.01 {
            // His back is dark, his nose is lit.
            var shade = Path(ellipseIn: CGRect(x: -18.5, y: -60, width: 37, height: 32))
            shade.addEllipse(in: CGRect(x: -16, y: -36.5, width: 32, height: 35))
            c.fill(shade, with: .linearGradient(Gradient(colors: [Color(red: 0.02, green: 0.03, blue: 0.10).opacity(0.85 * half), .clear]),
                                                startPoint: CGPoint(x: -8, y: 0), endPoint: CGPoint(x: 5, y: 0)))
        }
    }

    /// The handle is on its left, away from the light.
    static func music(_ c: GraphicsContext, handle: Double) {
        box(c, -23, -34, 48, 34, 5, Color(red: 0.70, green: 0.32, blue: 0.33))
        box(c, -25, -37, 52, 8, 4, Color(red: 0.80, green: 0.42, blue: 0.40))
        oval(c, 1, -15, 17, 17, Color(red: 0.95, green: 0.80, blue: 0.55))
        c.draw(Text("♪").font(.system(size: 14, weight: .bold)).foregroundStyle(ink), at: CGPoint(x: 1, y: -15))
        let knob = CGPoint(x: -33 + 13 * cos(handle), y: -19 + 13 * sin(handle))
        line(c, [CGPoint(x: -23, y: -19), CGPoint(x: -33, y: -19), knob], Color(red: 0.86, green: 0.84, blue: 0.80), 4)
        oval(c, knob.x, knob.y, 14, 14, yellow)
    }

    static func stick(_ c: GraphicsContext) {
        box(c, -28, -10, 56, 11, 5.5, Color(red: 0.45, green: 0.28, blue: 0.17))
        box(c, -26, -9, 52, 8, 4, Color(red: 0.66, green: 0.45, blue: 0.28))
    }

    // MARK: The room

    static func owl(_ c: GraphicsContext, eyes: [Double], bright: Double) {
        let at = Room.owl
        let box = CGRect(x: at.x - 28, y: at.y - 37, width: 56, height: 68)
        for side in [-1.0, 1] {
            var ear = Path()
            ear.addLines([CGPoint(x: at.x + side * 24, y: at.y - 18), CGPoint(x: at.x + side * 23, y: at.y - 45), CGPoint(x: at.x + side * 6, y: at.y - 34)])
            c.fill(ear, with: .color(Color(red: 1, green: 0.76, blue: 0.40)))
        }
        c.fill(Path(roundedRect: box, cornerRadius: 27), with: .radialGradient(
            Gradient(colors: [Color(red: 1, green: 0.95, blue: 0.76), Color(red: 1, green: 0.75, blue: 0.38)]), center: at, startRadius: 4, endRadius: 46
        ))
        for (index, side) in [-1.0, 1].enumerated() {
            let x = at.x + side * 11.5, y = at.y - 12
            oval(c, x, y, 21, 21, .white)
            oval(c, x, y, 10, 10, ink)
            // The lid comes down over it.
            var lid = c
            lid.clip(to: Path(ellipseIn: CGRect(x: x - 11, y: y - 11, width: 22, height: 22)))
            lid.fill(Path(CGRect(x: x - 11, y: y - 11, width: 22, height: 22 * (1 - eyes[index].clamped(0, 1)))), with: .color(Color(red: 0.93, green: 0.64, blue: 0.32)))
        }
        var beak = Path()
        beak.addLines([CGPoint(x: at.x - 5, y: at.y - 2), CGPoint(x: at.x + 5, y: at.y - 2), CGPoint(x: at.x, y: at.y + 7)])
        c.fill(beak, with: .color(Color(red: 0.85, green: 0.47, blue: 0.20)))
    }

    static func halo(_ c: GraphicsContext, _ at: CGPoint, _ radius: Double, _ color: Color) {
        c.fill(Path(ellipseIn: CGRect(x: at.x - radius, y: at.y - radius, width: 2 * radius, height: 2 * radius)), with: .radialGradient(
            Gradient(stops: [.init(color: color, location: 0), .init(color: color.opacity(0.45), location: 0.35), .init(color: color.opacity(0), location: 1)]),
            center: at, startRadius: 0, endRadius: radius
        ))
    }

    static func basket(_ c: GraphicsContext, tip: Double) {
        var c = c
        c.translateBy(x: Room.basket.x + 26, y: Room.basket.y)
        c.rotate(by: .degrees(tip * 26))
        c.translateBy(x: -26, y: 0)
        oval(c, 0, -42, 66, 16, Color(red: 0.30, green: 0.19, blue: 0.13))
        var body = Path()
        body.addLines([CGPoint(x: -34, y: -42), CGPoint(x: 34, y: -42), CGPoint(x: 27, y: 3), CGPoint(x: -27, y: 3)])
        body.closeSubpath()
        c.fill(body, with: .color(Color(red: 0.62, green: 0.43, blue: 0.27)))
        for y in [-30.0, -17, -4] { line(c, [CGPoint(x: -29, y: y), CGPoint(x: 29, y: y)], Color(red: 0.50, green: 0.33, blue: 0.20), 3) }
        line(c, [CGPoint(x: -34, y: -42), CGPoint(x: 34, y: -42)], Color(red: 0.72, green: 0.52, blue: 0.33), 6)
    }
}

/// The night, drawn in two parts: what is behind the child, and what is in front of it.
extension Night {
    private var windowAt: CGPoint { CGPoint(x: 72, y: 62) }

    func windowPlace(_ extra: Double) -> CGPoint { windowAt - CGPoint(x: 0, y: extra * 0.45) }

    private var tableOrder: [Thing] {
        Thing.allCases.filter { items[$0]?.place == .light }.sorted { depth($0) < depth($1) }
    }

    private func depth(_ thing: Thing) -> Double {
        guard let item = items[thing] else { return 0 }
        if let on = item.on, thing == .bucket { return depth(on) + 0.5 }
        if item.on == .bucket { return Room.back + 0.4 }
        return item.goal.y + (thing == .bucket ? 0 : 0.2)
    }

    private func draw(_ thing: Thing, _ c: GraphicsContext) {
        guard let item = items[thing] else { return }
        var c = c
        c.translateBy(x: item.at.value.x, y: item.at.value.y)
        // A held teddy turns around the finger above him, and everything else around its foot.
        let pivot = item.place == .held && thing == .teddy ? -58.0 : thing == .stick ? -5 : 0
        c.translateBy(x: 0, y: pivot)
        c.rotate(by: .degrees(item.angle.value))
        c.translateBy(x: 0, y: -pivot)
        switch thing {
        case .bucket:
            if isBoxCovered { c.scaleBy(x: 1.2, y: 1.06) }
            Draw.bucket(c, flip: item.flip.value)
        case .teddy:
            let atHandle = item.on == .box
            // The knob, from where he sits.
            let knob = crank + CGPoint(x: 13 * cos(handle.value), y: 13 * sin(handle.value)) - item.at.value
            Draw.teddy(c, hang: item.place == .held ? 1 : 0, legs: item.legs.value, ear: ear.value, face: face.value,
                       paw: atHandle && item.at.value.distance(to: item.goal) < 8 ? knob : nil, half: isTurned ? face.value.clamped(0, 1) : 0)
        case .box: Draw.music(c, handle: handle.value)
        case .stick: Draw.stick(c)
        }
    }

    /// Each thing again in black on the wall, on the line from the owl through it: the nearer the owl, the bigger.
    private func shadow(_ thing: Thing, _ c: GraphicsContext) {
        guard let item = items[thing], item.place == .light || item.place == .held else { return }
        let root = items[item.on ?? thing]?.at.value ?? item.at.value
        let strength = item.place == .held ? Night.beam(item.at.value) : 1
        guard strength > 0.01 else { return }
        let near = ((root.x - 232) / (Room.nearest - 232)).clamped(0, 1)
        let size = mix(1.15, 2.7, near)
        var layer = c
        layer.opacity = 0.5 * strength
        layer.addFilter(.blur(radius: 2 + 2.5 * near))
        layer.addFilter(.colorMultiply(.black))
        // It stands on the bed's line behind the table, and slides away from the light as it grows.
        layer.translateBy(x: root.x - 66 - near * 74, y: 248 + (root.y - Room.back) * 1.25)
        layer.scaleBy(x: size, y: size)
        layer.translateBy(x: -root.x, y: -root.y)
        layer.drawLayer { draw(thing, $0) }
    }

    func drawBack(_ c: GraphicsContext, extra: Double) {
        let wall = CGRect(x: 0, y: -extra - 2, width: Room.width, height: Room.height + extra + 2)
        c.fill(Path(wall), with: .linearGradient(Gradient(colors: [Color(red: 0.14, green: 0.18, blue: 0.36), Color(red: 0.24, green: 0.27, blue: 0.47)]),
                                                 startPoint: CGPoint(x: 0, y: -extra), endPoint: CGPoint(x: 0, y: 320)))
        Draw.halo(c, Room.owl, 330, Color(red: 1, green: 0.74, blue: 0.40).opacity(0.62))
        // The window, high in the wall: one fixed pane.
        let window = windowPlace(extra)
        Draw.box(c, window.x - 47, window.y - 41, 94, 82, 8, Color(red: 0.62, green: 0.52, blue: 0.48))
        Draw.box(c, window.x - 40, window.y - 34, 80, 68, 4, Color(red: 0.05, green: 0.07, blue: 0.17))
        // The bed's head, and the pillow.
        Draw.box(c, 8, 168, 206, 130, 22, Color(red: 0.44, green: 0.31, blue: 0.28))
        Draw.box(c, 40, 190, 146, 84, 30, Color(red: 0.86, green: 0.85, blue: 0.90))
        for thing in Thing.allCases { shadow(thing, c) }
    }

    func drawFront(_ c: GraphicsContext, extra: Double) {
        // The blanket, and the foot of the bed.
        var blanket = Path()
        blanket.move(to: CGPoint(x: 12, y: 330))
        blanket.addLine(to: CGPoint(x: 12, y: 262))
        blanket.addQuadCurve(to: CGPoint(x: 210, y: 262), control: CGPoint(x: 111, y: 244))
        blanket.addLine(to: CGPoint(x: 210, y: 330))
        blanket.closeSubpath()
        c.fill(blanket, with: .color(Color(red: 0.34, green: 0.50, blue: 0.56)))
        var fold = Path()
        fold.move(to: CGPoint(x: 12, y: 266))
        fold.addQuadCurve(to: CGPoint(x: 210, y: 266), control: CGPoint(x: 111, y: 248))
        c.stroke(fold, with: .color(Color(red: 0.80, green: 0.86, blue: 0.86)), style: StrokeStyle(lineWidth: 13, lineCap: .round))
        Draw.box(c, 4, 302, 214, 26, 8, Color(red: 0.50, green: 0.36, blue: 0.32))

        // The rug.
        Draw.box(c, -10, Room.rugTop, 472, 100, 0, Color(red: 0.28, green: 0.22, blue: 0.30))
        Draw.oval(c, 226, 372, 470, 88, Color(red: 0.47, green: 0.30, blue: 0.36))
        Draw.oval(c, 226, 372, 430, 72, Color(red: 0.53, green: 0.35, blue: 0.40))

        // The dark: everything on the bucket's far side, softer towards it, and the rug a little.
        let d = dark.value
        let edge = (items[.bucket]?.at.value.x ?? 300) - 4
        let night = Color(red: 0.015, green: 0.02, blue: 0.07)
        c.fill(Path(CGRect(x: 0, y: -extra - 2, width: Room.width, height: Room.rugTop + extra + 2)), with: .linearGradient(
            Gradient(colors: [night.opacity(d), night.opacity(d * 0.35)]), startPoint: CGPoint(x: edge - 110, y: 0), endPoint: CGPoint(x: edge + 40, y: 0)
        ))
        c.fill(Path(CGRect(x: 0, y: Room.rugTop, width: Room.width, height: 90)), with: .color(night.opacity(d * 0.45)))
        // Seven stars, as bright as the room is dark.
        let window = windowPlace(extra)
        for (index, place) in [(-26, -20), (4, -24), (25, -12), (-9, -3), (-29, 14), (12, 10), (28, 22)].enumerated() {
            let at = window + CGPoint(x: Double(place.0), y: Double(place.1)), on = stars[index]
            Draw.halo(c, at, 13, Color(red: 1, green: 0.93, blue: 0.72).opacity(0.6 * on))
            Draw.oval(c, at.x, at.y, 3 + 2.6 * on, 3 + 2.6 * on, Color(red: 1, green: 0.96, blue: 0.84).opacity(0.25 + 0.75 * on))
        }

        // The table, and the light at its far end.
        Draw.box(c, 222, 262, 12, 62, 3, Color(red: 0.38, green: 0.25, blue: 0.18))
        Draw.box(c, 428, 262, 12, 62, 3, Color(red: 0.38, green: 0.25, blue: 0.18))
        Draw.box(c, 206, 230, 250, 32, 8, Draw.wood)
        Draw.box(c, 206, 256, 250, 12, 5, Color(red: 0.43, green: 0.28, blue: 0.19))
        Draw.owl(c, eyes: eyes.map(\.value), bright: 1)
        for thing in tableOrder { draw(thing, c) }
        if isBoxCovered { draw(.bucket, c) }

        if armShown > 0.01 {
            var arm = c
            arm.opacity = armShown
            let shoulder = Room.child + CGPoint(x: 26 + 46 * lean.value, y: -36)
            Draw.line(arm, [shoulder, arm_(shoulder, 0.8)], Self.sleeve, 15)
            Draw.line(arm, [arm_(shoulder, 0.8), self.arm.value], Self.skin, 10)
            Draw.oval(arm, self.arm.value.x, self.arm.value.y, 15, 15, Self.skin)
        }

        for thing in Thing.allCases where items[thing]?.place == .basket && (items[thing]?.at.value.distance(to: Room.basket) ?? 0) > 6 { draw(thing, c) }
        Draw.basket(c, tip: basketTip.value)
        for thing in Thing.allCases { if case .rug = items[thing]?.place { draw(thing, c) } }
    }

    private func arm_(_ shoulder: CGPoint, _ t: Double) -> CGPoint { shoulder.mixed(arm.value, t) }

    static let sleeve = Color(red: 0.24, green: 0.62, blue: 0.42)
    static let skin = Color(red: 0.87, green: 0.67, blue: 0.50)

    /// What is in his hand, the look, and the music: over everything in the picture.
    func drawOver(_ c: GraphicsContext, extra: Double) {
        for thing in Thing.allCases where items[thing]?.place == .held { draw(thing, c) }
        for note in notes {
            let shown = (note.age / 0.15).eased * ((2 - note.age) / 0.9).eased
            if note.size == 0 {
                // Tok: a ring that opens on the bucket.
                let r = 8 + 20 * (note.age / 0.4).eased
                c.stroke(Path(ellipseIn: CGRect(x: note.from.x - r, y: note.from.y - r * 0.4, width: 2 * r, height: 0.8 * r)),
                         with: .color(.white.opacity(0.55 * (1 - note.age / 0.45).clamped(0, 1))), lineWidth: 2)
                continue
            }
            let rise = (note.up ? -62 : 34) * (note.age / 2)
            c.draw(Text("♪").font(.system(size: 26 * note.size, weight: .bold)).foregroundStyle(Color(red: 1, green: 0.90, blue: 0.66).opacity(shown)),
                   at: note.from + CGPoint(x: note.side * 22 * (note.age / 2) + 5 * sin(note.age * 4), y: rise))
        }
        if ring > 0.01 {
            let at = looksAtWindow ? windowPlace(extra) : ringAt
            let r = looksAtWindow ? 50.0 : 25.0
            c.stroke(Path(ellipseIn: CGRect(x: at.x - r, y: at.y - r, width: 2 * r, height: 2 * r)), with: .color(.white.opacity(0.75 * ring)), lineWidth: 2.5)
        }
    }
}
