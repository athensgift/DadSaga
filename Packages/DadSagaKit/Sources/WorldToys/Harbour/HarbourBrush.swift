import SwiftUI

/// Draws what stands in the harbour. What sleeps has the evening's colours; its own come with its light.
@MainActor
struct HarbourBrush {
    let harbour: Harbour
    let map: HarbourMap
    let u: Double
    private let night: Double

    init(_ harbour: Harbour) {
        self.harbour = harbour
        map = harbour.map
        u = map.unit
        night = harbour.night
    }

    // MARK: Colour

    func color(_ hex: Int, _ lit: Double = 0, _ opacity: Double = 1) -> Color {
        let warm = min(1, max(0, lit)), dark = night
        func part(_ shift: Int, _ dusk: Double, _ late: Double, _ light: Double) -> Double {
            Double((hex >> shift) & 255) / 255 * ((dusk + (late - dusk) * dark) * (1 - warm) + light * warm)
        }
        return Color(
            .sRGB, red: min(1, part(16, 0.62, 0.36, 1.03)), green: min(1, part(8, 0.52, 0.35, 0.95)),
            blue: min(1, part(0, 0.74, 0.58, 0.84)), opacity: opacity
        )
    }

    private func fall(_ top: Color, _ bottom: Color, _ from: Double, _ to: Double) -> GraphicsContext.Shading {
        .linearGradient(Gradient(colors: [top, bottom]), startPoint: CGPoint(x: 0, y: from), endPoint: CGPoint(x: 0, y: to))
    }

    private func box(_ x: Double, _ y: Double, _ w: Double, _ h: Double, _ round: Double = 0) -> Path {
        Path(roundedRect: CGRect(x: x - w / 2, y: y - h / 2, width: w, height: h), cornerRadius: round)
    }
    private func oval(_ x: Double, _ y: Double, _ w: Double, _ h: Double) -> Path {
        Path(ellipseIn: CGRect(x: x - w / 2, y: y - h / 2, width: w, height: h))
    }
    private func line(_ points: CGPoint...) -> Path { Path { $0.addLines(points) } }
    private func at(_ x: Double, _ y: Double) -> CGPoint { CGPoint(x: x, y: y) }

    private func shine(_ context: inout GraphicsContext, _ place: CGPoint, _ radius: Double, _ level: Double, _ hex: Int = 0xFFC261) {
        guard level > 0.005 else { return }
        var glow = context
        glow.blendMode = .plusLighter
        let tone = Color(.sRGB, red: Double(hex >> 16 & 255) / 255, green: Double(hex >> 8 & 255) / 255, blue: Double(hex & 255) / 255)
        glow.fill(oval(place.x, place.y, radius * 2, radius * 2), with: .radialGradient(
            Gradient(stops: [(0, 1), (0.25, 0.55), (0.55, 0.17), (0.8, 0.04), (1, 0)].map {
                .init(color: tone.opacity($1 * level), location: $0)
            }), center: place, startRadius: 0, endRadius: radius
        ))
    }

    // MARK: Behind him

    func drawFar(in context: inout GraphicsContext) {
        drawStars(in: &context)
        drawShore(in: &context)
        drawTower(in: &context)
        drawShoal(in: &context)
        if harbour.gull.place.y < map.horizon + 0.3 * map.deep, harbour.gull.size < 0.7 { drawGull(in: &context) }
        for boat in harbour.boats.sorted(by: { $0.place.y < $1.place.y }) { draw(boat, in: &context) }
        drawPier(in: &context)
    }

    private func drawStars(in context: inout GraphicsContext) {
        for star in harbour.stars {
            let level = max(star.ember.level, star.rank > 0.86 ? 0.35 : 0)
            guard level > 0.01 else { continue }
            let twinkle = 0.8 + 0.2 * sin(harbour.time * (0.8 + star.phase) + star.phase * 20)
            let size = star.size * (0.5 + 0.8 * level)
            // They fade into the light by the horizon.
            let clear = min(1, 1.35 * (1 - star.place.y / map.horizon))
            context.fill(oval(star.place.x, star.place.y, size, size), with: .color(.white.opacity(level * twinkle * clear)))
            if star.size > 2 * u {
                context.fill(oval(star.place.x, star.place.y, size * 4.5, size * 4.5), with: .radialGradient(
                    Gradient(colors: [Color(red: 1, green: 0.95, blue: 0.82).opacity(0.4 * level * twinkle * clear), .clear]),
                    center: star.place, startRadius: 0, endRadius: size * 2.25
                ))
            }
        }
    }

    private func drawShore(in context: inout GraphicsContext) {
        let foot = map.horizon + 1.5
        for (index, house) in harbour.houses.enumerated() {
            let wall = color([0x6C5B86, 0x7A5F80, 0x5F5584][index % 3]), roof = color([0x7E4660, 0x5A4470, 0x8A4F5C][index % 3])
            let x = house.x, top = foot - house.height, w = house.width
            let rise = (house.isSteep ? 8.5 : 5) * u
            if house.hasChimney { context.fill(box(x + w * 0.72, top - rise * 0.62, 3 * u, 7 * u), with: .color(roof)) }
            context.fill(Path(CGRect(x: x, y: top, width: w, height: house.height)), with: .color(wall))
            context.fill(Path { path in
                path.addLines([at(x - 1.5 * u, top), at(x + w * 0.5, top - rise), at(x + w + 1.5 * u, top)])
                path.closeSubpath()
            }, with: .color(roof))
        }
        for window in harbour.windows {
            let pane = box(window.place.x, window.place.y, window.size, window.size * 1.25, 0.6 * u)
            context.fill(pane, with: .color(color(0x3A3560)))
            context.fill(pane, with: .color(Color(red: 1, green: 0.85, blue: 0.52).opacity(window.ember.level)))
        }
        // A quay under them, out of the water.
        let w = map.size.width, villages = map.villages
        for (from, to) in [(-0.02 * w, villages[0].upperBound + 12 * u), (villages[1].lowerBound - 7 * u, 1.02 * w)] {
            context.fill(
                Path(roundedRect: CGRect(
                    x: from, y: foot - 1.2 * u, width: to - from, height: 3.4 * u
                ), cornerRadius: 1.6 * u), with: .color(color(0x53477A))
            )
        }
    }

    private func drawTower(in context: inout GraphicsContext) {
        var c = context
        c.translateBy(x: map.lamp.x, y: map.lamp.y)
        c.scaleBy(x: u, y: u)
        let lit = harbour.lamp * 0.35
        // Itself upside down in the water, in strips.
        for index in 0..<9 {
            let down = Double(index), drift = sin(harbour.time * 1.3 + down * 1.1) * (0.6 + down * 0.45)
            c.fill(box(drift, 92 + down * 5.2, 23 - down * 1.1, 3.2, 1.6), with: .color(
                color([3, 4, 7, 8].contains(index) ? 0xDD5560 : 0xFFF6F4, lit, 0.24 - down * 0.02)
            ))
        }
        // Its rock.
        c.fill(Path { path in
            path.move(to: at(-50, 87))
            path.addCurve(to: at(-12, 70), control1: at(-44, 76), control2: at(-26, 72))
            path.addCurve(to: at(22, 71), control1: at(0, 67), control2: at(12, 67))
            path.addCurve(to: at(47, 87), control1: at(34, 74), control2: at(42, 80))
            path.closeSubpath()
        }, with: fall(color(0x6B5E8E), color(0x40365F), 68, 87))
        c.fill(Path { path in
            path.move(to: at(-34, 80))
            path.addQuadCurve(to: at(0, 73), control: at(-20, 70))
            path.addQuadCurve(to: at(-34, 80), control: at(-12, 80))
        }, with: .color(color(0x8577A6, 0, 0.7)))
        // The keeper's house.
        c.fill(box(21, 66, 17, 11), with: .color(color(0xD9CBD8, lit)))
        c.fill(Path { $0.addLines([at(11, 61), at(21, 54), at(32, 61)]) }, with: .color(color(0xA84653, lit)))
        let tower = Path { path in
            path.addLines([at(-8.5, 9), at(8.5, 9), at(13, 73), at(-13, 73)])
            path.closeSubpath()
        }
        c.fill(tower, with: .linearGradient(
            Gradient(colors: [color(0xC9B8CF, lit), color(0xFFF6F4, lit), color(0xB7A4C4, lit)]),
            startPoint: at(-12, 0), endPoint: at(12, 0)
        ))
        var bands = c
        bands.clip(to: tower)
        for y in [23.0, 47] {
            bands.fill(box(0, y, 40, 11), with: .linearGradient(
                Gradient(colors: [color(0xA63B4F, lit), color(0xDD5560, lit), color(0x8F3350, lit)]),
                startPoint: at(-12, 0), endPoint: at(12, 0)
            ))
        }
        c.fill(box(0, 35, 4, 6, 2), with: .color(color(0x453A63)))
        c.fill(Path { path in
            path.move(to: at(-3.5, 73))
            path.addLine(to: at(-3.5, 66))
            path.addQuadCurve(to: at(3.5, 66), control: at(0, 61))
            path.addLine(to: at(3.5, 73))
        }, with: .color(color(0x453A63)))
        // The lamp's room.
        let glass = box(0, 0, 13, 14, 1.5)
        c.fill(glass, with: .color(color(0x7F88B5)))
        c.fill(glass, with: .color(Color(red: 1, green: 0.95, blue: 0.76).opacity(0.25 + 0.75 * harbour.lamp)))
        for x in [-6.5, 0, 6.5] { c.fill(box(x, 0, 1.2, 14), with: .color(color(0x453A63))) }
        c.fill(box(0, 8, 24, 3, 1.5), with: .color(color(0x453A63)))
        c.fill(Path { path in
            path.move(to: at(-9.5, -7))
            path.addQuadCurve(to: at(0, -17), control: at(-7, -15))
            path.addQuadCurve(to: at(9.5, -7), control: at(7, -15))
            path.closeSubpath()
        }, with: .color(color(0xC64A55, lit)))
        c.fill(oval(0, -18, 3.4, 3.4), with: .color(color(0xC64A55, lit)))
    }

    // MARK: The fish

    private func drawShoal(in context: inout GraphicsContext) {
        for (index, fish) in harbour.shoal.enumerated() where fish.leap == nil {
            let size = map.depth(fish.place.y) * u
            let near = exp(-hypot(fish.place.x - harbour.light.x, (fish.place.y - harbour.light.y) * 1.5) / (74 * u)) * harbour.power
            guard near > 0.02 else { continue }
            var c = context
            c.translateBy(x: fish.place.x, y: fish.place.y)
            c.scaleBy(x: 1, y: 0.62)
            c.rotate(by: .radians(atan2(fish.speed.dy / 0.62, fish.speed.dx)))
            c.scaleBy(x: size, y: size)
            let wag = sin(harbour.time * 9 + Double(index) * 2) * 4
            c.fill(fishOutline(wag), with: .color(Color(red: 0.98, green: 0.56, blue: 0.28).opacity(min(0.62, near * 1.1))))
            c.fill(oval(5, -1.5, 13, 2.6), with: .color(Color(red: 1, green: 0.8, blue: 0.5).opacity(min(0.5, near * 0.8))))
        }
    }

    /// Nose to the right, its middle at the origin.
    private func fishOutline(_ wag: Double) -> Path {
        Path { path in
            path.move(to: at(15, 0))
            path.addCurve(to: at(-11, -1 + wag * 0.3), control1: at(8, -8), control2: at(-3, -6))
            path.addQuadCurve(to: at(-20, -6 + wag), control: at(-15, -3 + wag * 0.6))
            path.addQuadCurve(to: at(-20, 6 + wag), control: at(-16, wag))
            path.addQuadCurve(to: at(-11, 1 + wag * 0.3), control: at(-15, 3 + wag * 0.6))
            path.addCurve(to: at(15, 0), control1: at(-3, 6), control2: at(8, 8))
        }
    }

    private func drawLeaps(in context: inout GraphicsContext) {
        for fish in harbour.shoal {
            guard let leap = fish.leap, leap.time > 0 else { continue }
            let part = min(1, leap.time / leap.seconds), size = map.depth(leap.from.y) * u
            let x = leap.from.x + (leap.to.x - leap.from.x) * part, y = leap.from.y + (leap.to.y - leap.from.y) * part
            let up = 4 * part * (1 - part) * leap.high
            let rise = -4 * (1 - 2 * part) * leap.high
            var c = context
            // Out of the water and into it again: nothing of it shows under the surface.
            c.clip(to: Path(CGRect(x: x - 60 * u, y: y - 300 * u, width: 120 * u, height: 300 * u)))
            c.translateBy(x: x, y: y - up + 6 * size)
            c.rotate(by: .radians(atan2(rise, leap.to.x - leap.from.x)))
            if leap.to.x < leap.from.x { c.scaleBy(x: 1, y: -1) }
            c.scaleBy(x: size * 1.12, y: size * 1.12)
            let outline = fishOutline(sin(leap.time * 22) * 4)
            c.fill(Path { path in
                path.move(to: at(3, -5))
                path.addQuadCurve(to: at(-7, -8), control: at(-2, -11))
                path.addLine(to: at(-5, -3))
            }, with: .color(Color(red: 0.89, green: 0.48, blue: 0.30)))
            c.fill(outline, with: .linearGradient(
                Gradient(colors: [Color(red: 0.98, green: 0.62, blue: 0.34), Color(red: 1, green: 0.86, blue: 0.60), Color(red: 1, green: 0.96, blue: 0.86)]),
                startPoint: at(0, -6), endPoint: at(0, 6)
            ))
            c.fill(Path { path in
                path.move(to: at(4, 1))
                path.addQuadCurve(to: at(-5, 6), control: at(-2, 2))
                path.addQuadCurve(to: at(4, 1), control: at(2, 5))
            }, with: .color(Color(red: 0.89, green: 0.48, blue: 0.30)))
            c.fill(oval(9.5, -1.6, 2.8, 2.8), with: .color(Color(red: 0.13, green: 0.11, blue: 0.2)))
            c.fill(oval(9.9, -2.1, 1, 1), with: .color(.white))
        }
    }

    // MARK: The boats

    /// How a boat stands: `side` 1 from the side, 0 bow on, and what its breadth adds as it turns.
    private struct Stand {
        let side: Double, across: Double
        /// How wide something as deep as it is broad looks, as a part of its length.
        var part: Double { side + 0.42 * across }

        init(_ facing: Double) {
            side = min(1, abs(facing))
            across = (1 - side * side).squareRoot()
        }
    }

    /// A boat's outline, its bow to the right, turning towards us. Bow on it is the same left and right, so it can go over to
    /// its other side there with nothing to see.
    private struct Hull {
        let wide: Double, high: Double, bow: Double, foot: Double, dip: Double
        let stand: Stand

        private func at(_ x: Double, _ y: Double, _ bowX: Double, _ bowY: Double) -> CGPoint {
            CGPoint(x: x * stand.side + bowX * wide * 0.42 * stand.across, y: y * stand.side + bowY * (1 - stand.side))
        }

        var outline: Path {
            Path { path in
                addRim(to: &path)
                path.addCurve(
                    to: at(wide * 0.3, foot, 0.28, foot), control1: at(wide * 0.47, -high * 0.3, 0.5, -high * 0.35),
                    control2: at(wide * 0.4, foot, 0.42, foot)
                )
                path.addLine(to: at(-wide * 0.36, foot, -0.28, foot))
                path.addCurve(
                    to: at(-wide / 2, -high, -0.5, -high), control1: at(-wide * 0.447, foot - 1.5, -0.42, foot),
                    control2: at(-wide * 0.493, -high * 0.3, -0.5, -high * 0.35)
                )
            }
        }

        var rim: Path { Path { addRim(to: &$0) } }

        private func addRim(to path: inout Path) {
            path.move(to: at(-wide / 2, -high, -0.5, -high))
            path.addQuadCurve(to: at(wide / 2 + 3, -high - bow, 0.5, -high), control: at(wide * 0.1, -high + dip, 0, -high - bow * 1.2))
        }

        /// Its stem: at the end from the side, down the middle bow on.
        var stem: Path {
            Path { path in
                path.move(to: at(wide / 2 + 2, -high - bow, 0, -high - bow * 0.6))
                path.addQuadCurve(to: at(wide * 0.3, foot, 0, foot), control: at(wide * 0.45, -high * 0.2, 0, -high * 0.3))
            }
        }
    }

    private func hull(_ wide: Double, _ high: Double, bow: Double, _ stand: Stand) -> Hull {
        Hull(wide: wide, high: high, bow: bow, foot: 4, dip: bow * 0.9 + 2, stand: stand)
    }

    private func drawHull(_ c: inout GraphicsContext, _ hull: Hull, _ hex: Int, _ shade: Int, _ lit: Double) {
        let path = hull.outline, wide = hull.wide, high = hull.high
        c.fill(path, with: fall(color(hex, lit), color(shade, lit * 0.8), -high - 2, 4))
        var inside = c
        inside.clip(to: path)
        // Wet at the foot.
        inside.fill(box(0, 3, wide * 1.2, 5), with: .color(color(0x141B42, 0, 0.5)))
        inside.stroke(hull.stem, with: .color(color(shade, lit, hull.stand.across)), lineWidth: 2)
        c.stroke(hull.rim, with: .color(color(0xF7E7C8, lit)), style: StrokeStyle(lineWidth: 2.6, lineCap: .round))
        inside.stroke(hull.rim.offsetBy(dx: 0, dy: 4.4), with: .color(color(shade, lit)), style: StrokeStyle(lineWidth: 1.1, lineCap: .round))
    }

    private func placed(_ context: GraphicsContext, _ boat: Harbour.Boat) -> GraphicsContext {
        var c = context
        let size = map.depth(boat.place.y) * u
        c.translateBy(x: boat.place.x, y: boat.place.y - boat.heave.value * map.depth(boat.place.y))
        c.rotate(by: .radians(boat.roll.value))
        c.scaleBy(x: size, y: size)
        return c
    }

    /// The dark it lays on the water, and the light line where the water touches it.
    private func drawShade(_ context: GraphicsContext, _ boat: Harbour.Boat, wide: Double) {
        let size = map.depth(boat.place.y) * u
        context.fill(oval(boat.place.x, boat.place.y + 4 * size, wide * 1.1 * size, 11 * size), with: .radialGradient(
            Gradient(colors: [color(0x0E1436, 0, 0.6), color(0x0E1436, 0, 0)]),
            center: at(boat.place.x, boat.place.y + 4 * size), startRadius: wide * 0.2 * size, endRadius: wide * 0.55 * size
        ))
    }

    /// Its colours in the water, in strips that the waves pull apart.
    private func drawMirror(_ context: GraphicsContext, _ boat: Harbour.Boat, wide: Double, _ hex: Int, _ lit: Double) {
        let size = map.depth(boat.place.y) * u
        for index in 0..<4 {
            let down = Double(index), drift = sin(harbour.time * 1.5 + down * 1.4 + boat.home.x) * (1.5 + down * 1.3)
            let give = 1 + 0.12 * sin(harbour.time * 1.9 + down * 2.3 + boat.home.y)
            context.fill(
                box(boat.place.x + drift * size, boat.place.y + (7.5 + down * 4.6) * size, wide * (0.80 - down * 0.14) * give * size, 3 * size, 1.7 * size),
                with: .color(color(index == 3 ? 0xFFF4E4 : hex, lit * 0.7, 0.27 - down * 0.055))
            )
        }
    }

    private func drawFoam(_ context: GraphicsContext, _ boat: Harbour.Boat, wide: Double) {
        let size = map.depth(boat.place.y) * u, stir = min(1, abs(boat.heave.speed) / 60 + hypot(boat.speed.dx, boat.speed.dy) / 60)
        context.stroke(Path { path in
            path.move(to: at(boat.place.x - wide * 0.43 * size, boat.place.y + 2.5 * size))
            path.addQuadCurve(
                to: at(boat.place.x + wide * 0.43 * size, boat.place.y + 2.5 * size), control: at(boat.place.x, boat.place.y + 7 * size)
            )
        }, with: .color(color(0xF6D5CB, boat.ember.level * 0.6, 0.18 + 0.4 * stir)), style: StrokeStyle(lineWidth: 1.4 * size, lineCap: .round))
    }

    private func drawLamp(_ c: inout GraphicsContext, _ x: Double, _ y: Double, _ level: Double, size: Double = 1) {
        let glass = box(x, y, 7.5 * size, 10 * size, 2.6 * size)
        c.fill(box(x, y - 6 * size, 5 * size, 2.4 * size, 1), with: .color(color(0x3F2818)))
        c.fill(glass, with: .color(color(0x6B739E)))
        c.fill(glass, with: .color(Color(red: 1, green: 0.96, blue: 0.80).opacity(level)))
        c.stroke(glass, with: .color(color(0x3F2818, level * 0.5)), lineWidth: 1.2 * size)
    }

    private func draw(_ boat: Harbour.Boat, in context: inout GraphicsContext) {
        let near = exp(-hypot(boat.place.x - harbour.light.x, boat.place.y - harbour.light.y) / (80 * u)) * harbour.power
        let level = boat.ember.level, lit = min(1, level * 0.9 + near * 0.5)
        let wide: Double = switch boat.kind { case .rowing, .skiff: 62; case .sail: 60; case .fishing: 72; case .awning: 64 }
        let stand = Stand(boat.facing.value)
        drawShade(context, boat, wide: wide * stand.part)
        let paint = switch boat.kind { case .rowing: 0xF2B84B; case .skiff: 0x5FB08A; case .sail: 0x35A0A8; case .fishing: 0x4D6FB5; case .awning: 0x8C5BA6 }
        drawMirror(context, boat, wide: wide * stand.part, paint, lit)
        var c = placed(context, boat)
        c.scaleBy(x: boat.facing.value < 0 ? -1 : 1, y: 1)
        // Where things along it are, and how wide, as it turns.
        let s = stand.side, w = stand.part
        let wood = color(0x6B4633, lit)
        switch boat.kind {
        case .rowing, .skiff:
            c.stroke(line(at(-25 * s, -10), at(-25 * s, -38)), with: .color(wood), lineWidth: 2)
            drawLamp(&c, -25 * s, -33, level)
            // An oar at rest.
            c.stroke(line(at(-6 * s, -17), at(27 * s, -24)), with: .color(color(0xD9A878, lit)), style: StrokeStyle(lineWidth: 2, lineCap: .round))
            c.fill(box(8 * s, -15, 15 * w, 8, 3), with: .color(color(0xF0D589, lit)))
            c.fill(box(8 * s, -17, 16 * w, 3, 1.5), with: .color(color(0xD9525A, lit)))
            drawHull(&c, hull(62, 13, bow: 5, stand), paint, boat.kind == .skiff ? 0x2F7266 : 0xB9772F, lit)
        case .sail:
            c.stroke(line(at(0, -8), at(0, -72)), with: .color(wood), lineWidth: 2.4)
            // The sail fills as it wakes. Edge on it is as thin as a sail is.
            let full = 3 + 8 * level, mast = c
            c.scaleBy(x: max(0.04, s), y: 1)
            let sail = Path { path in
                path.move(to: at(-2, -60))
                path.addQuadCurve(to: at(-27, -18), control: at(-12 - full * 1.2, -42))
                path.addQuadCurve(to: at(-2, -18), control: at(-14, -15))
                path.closeSubpath()
            }
            c.fill(sail, with: fall(color(0xFFF3DE, lit), color(0xE0BFB2, lit), -60, -16))
            c.stroke(line(at(-11 - full * 0.4, -41), at(-2, -40)), with: .color(color(0xC9A79E, lit, 0.7)), lineWidth: 1)
            c.fill(Path { path in
                path.move(to: at(2, -58))
                path.addQuadCurve(to: at(26, -17), control: at(10 + full, -38))
                path.addQuadCurve(to: at(2, -22), control: at(14, -17))
                path.closeSubpath()
            }, with: fall(color(0xE5686A, lit), color(0xB33F52, lit), -58, -16))
            c.fill(Path { path in
                let flap = sin(harbour.time * 3.2 + boat.home.x) * 2
                path.move(to: at(0, -80))
                path.addQuadCurve(to: at(-12, -77 + flap), control: at(-6, -81 - flap))
                path.addQuadCurve(to: at(0, -74), control: at(-6, -74 + flap))
            }, with: .color(color(0xF6C544, lit)))
            c = mast
            drawLamp(&c, 0, -66, level, size: 0.8)
            c.stroke(line(at(0, -72), at(0, -81)), with: .color(wood), lineWidth: 1.4)
            drawHull(&c, hull(60, 12, bow: 5, stand), 0x35A0A8, 0x1C5F70, lit)
        case .fishing:
            c.stroke(line(at(8 * s, -20), at(8 * s, -62)), with: .color(wood), lineWidth: 2.4)
            c.stroke(line(at(-34 * s, -15), at(8 * s, -60), at(38 * s, -20)), with: .color(color(0xE9D6C6, lit, 0.5)), lineWidth: 0.8)
            for (x, y, hex) in [(-23.5, -26.0, 0xFFD36B), (-13, -37.5, 0xFF9C6B), (-2.5, -49, 0xFFE9A6), (17.5, -47.5, 0xFF9C6B), (27.5, -34, 0xFFD36B)] {
                c.fill(oval(x * s, y + 1.6, 3.4, 3.4), with: .color(color(0x7A7398)))
                c.fill(oval(x * s, y + 1.6, 3.4, 3.4), with: .color(color(hex, 1, level)))
            }
            c.fill(box(-12 * s, -23, 25 * max(w, 0.7), 19, 3), with: fall(color(0xFFF4E4, lit), color(0xDDC7C2, lit), -33, -14))
            c.fill(box(-12 * s, -33, 30 * max(w, 0.7), 4, 2), with: .color(color(0xC64A55, lit)))
            for x in [-18.0, -6] {
                c.fill(box(-12 * s + (x + 12) * max(w, 0.7), -24.5, 7.5 * max(w, 0.7), 7.5, 1.6), with: .color(color(0x4C5480)))
                c.fill(box(-12 * s + (x + 12) * max(w, 0.7), -24.5, 7.5 * max(w, 0.7), 7.5, 1.6), with: .color(Color(red: 1, green: 0.86, blue: 0.55).opacity(level)))
            }
            drawLamp(&c, 8 * s, -54, level, size: 0.85)
            drawHull(&c, hull(72, 15, bow: 7, stand), 0x4D6FB5, 0x2C3F7C, lit)
        case .awning:
            for x in [-23.0, 23] { c.stroke(line(at(x * w, -10), at(x * w, -42)), with: .color(wood), lineWidth: 2) }
            c.stroke(line(at(0, -38), at(0, -32)), with: .color(wood), lineWidth: 1)
            for index in 0..<6 {
                let x = -27.5 + Double(index) * 11
                c.fill(
                    Path(roundedRect: CGRect(x: (x - 5.5) * w, y: -48, width: 11 * w, height: 13), cornerRadii: .init(bottomLeading: 5 * w, bottomTrailing: 5 * w)),
                    with: .color(color(index.isMultiple(of: 2) ? 0xD9525A : 0xFFF4E4, lit))
                )
            }
            drawLamp(&c, 0, -27, level)
            drawHull(&c, hull(64, 12, bow: 4, stand), 0x8C5BA6, 0x553672, lit)
        }
        drawFoam(context, boat, wide: wide * stand.part)
        shine(&context, map.lampPlace(boat), 17 * map.depth(boat.place.y) * u, level * 0.9)
    }

    // MARK: The pier

    private func drawPier(in context: inout GraphicsContext) {
        let far = map.pierFar.y, low = map.size.height + 4
        func edge(_ y: Double) -> Double { map.pierEdge(at: y) }
        func back(_ y: Double) -> Double { map.pierBack(at: y) }
        // Seen from above, so the rows get nearer to each other as they go away.
        func row(_ part: Double) -> Double { far + (low - far) * (part / (part + 2.1 * (1 - part))) }

        // Its posts and its shade in the water.
        context.fill(Path { path in
            path.addLines([at(edge(far), far), at(edge(low), low), at(edge(low) + 20 * u, low), at(edge(far) + 4 * u, far + 5 * u)])
            path.closeSubpath()
        }, with: .color(color(0x0C1233, 0, 0.5)))
        for part in [0.2, 0.42, 0.62, 0.78, 0.9] {
            let y = row(part), size = 0.3 + 0.7 * (y - far) / (low - far), x = edge(y) - 1 * size * u
            context.fill(
                Path(roundedRect: CGRect(x: x - 5 * size * u, y: y - 4 * size * u, width: 11 * size * u, height: 30 * size * u), cornerRadius: 3 * size * u),
                with: fall(color(0x6E4A40), color(0x2C2346, 0, 0), y, y + 26 * size * u)
            )
        }
        // Its side.
        context.fill(Path { path in
            path.addLines([at(edge(far), far), at(edge(low), low), at(edge(low) + 3 * u, low + 14 * u), at(edge(far) + 1, far + 4 * u)])
            path.closeSubpath()
        }, with: .color(color(0x57382F)))
        let deck = Path { path in
            path.addLines([at(back(far), far), at(edge(far), far), at(edge(low), low), at(back(low), low)])
            path.closeSubpath()
        }
        context.fill(deck, with: fall(color(0x8F6250), color(0xB27C58), far, low))
        var boards = context
        boards.clip(to: deck)
        let count = 25
        for index in 0..<count {
            let top = row(Double(index) / Double(count)), bottom = row(Double(index + 1) / Double(count))
            if index % 3 == 1 {
                boards.fill(Path(CGRect(x: -100 * u, y: top, width: map.size.width + 100 * u, height: bottom - top)), with: .color(color(0xD9A878, 0, 0.16)))
            } else if index % 5 == 2 {
                boards.fill(Path(CGRect(x: -100 * u, y: top, width: map.size.width + 100 * u, height: bottom - top)), with: .color(color(0x4A2E2C, 0, 0.16)))
            }
            let thick = 0.6 + 1.5 * (top - far) / (low - far)
            boards.fill(Path(CGRect(x: -100 * u, y: top, width: map.size.width + 100 * u, height: thick * u)), with: .color(color(0x3F2818, 0, 0.75)))
        }
        // The lanterns' light on the boards, and his.
        boards.blendMode = .plusLighter
        for lantern in harbour.lanterns where lantern.ember.level > 0.005 {
            let lamp = map.lampPlace(lantern), size = lantern.size * u
            var pool = boards
            pool.translateBy(x: lamp.x - 26 * size, y: lantern.foot.y)
            pool.scaleBy(x: 1, y: 0.42)
            shine(&pool, .zero, 118 * size, 0.42 * lantern.ember.level, 0xE8953F)
        }
        if harbour.power > 0.01 {
            var pool = boards
            pool.translateBy(x: harbour.light.x, y: harbour.light.y)
            pool.scaleBy(x: 1, y: 0.6)
            shine(&pool, .zero, 92 * u, 0.42 * harbour.power, 0xE8953F)
        }
        context.stroke(line(at(edge(far), far), at(edge(low), low)), with: .color(color(0xD9A878, 0.15)), lineWidth: 1.8 * u)
        context.stroke(line(at(back(far), far), at(back(low), low)), with: .color(color(0x57382F)), lineWidth: 1.8 * u)
        // He stands on it.
        context.fill(oval(map.dadFeet.x, map.dadFeet.y - 1 * u, 74 * u, 15 * u), with: .radialGradient(
            Gradient(colors: [color(0x120D22, 0, 0.75), color(0x120D22, 0, 0)]), center: at(map.dadFeet.x, map.dadFeet.y - 1 * u),
            startRadius: 8 * u, endRadius: 38 * u
        ))
    }

    private func draw(_ lantern: Harbour.Lantern, in context: inout GraphicsContext) {
        let size = lantern.size * u, level = lantern.ember.level, foot = lantern.foot, hook = map.hook(lantern), top = map.poleTop(lantern)
        let pole = Path { path in
            path.move(to: foot)
            path.addLine(to: at(top.x, top.y + 14 * size))
            path.addCurve(to: hook, control1: at(top.x, top.y - 4 * size), control2: at(hook.x, top.y - 4 * size))
        }
        context.stroke(pole, with: .color(color(0x2F2440, level * 0.35)), style: StrokeStyle(lineWidth: 4.6 * size, lineCap: .round))
        context.stroke(pole.offsetBy(dx: 0.9 * size, dy: 0), with: .color(color(0x8C6B78, level, 0.8)), style: StrokeStyle(lineWidth: 1.3 * size, lineCap: .round))
        context.fill(box(foot.x, foot.y - 2 * size, 11 * size, 8 * size, 2 * size), with: .color(color(0x2F2440, level * 0.3)))
        var c = context
        c.translateBy(x: hook.x, y: hook.y)
        c.rotate(by: .radians(lantern.swing))
        c.scaleBy(x: size, y: size)
        c.stroke(line(at(0, 0), at(0, 13)), with: .color(color(0x2F2440, level * 0.4)), lineWidth: 1.6)
        c.fill(Path { path in
            path.move(to: at(-9, 16))
            path.addQuadCurve(to: at(9, 16), control: at(0, 6))
            path.closeSubpath()
        }, with: .color(color(0x3A2C48, level * 0.5)))
        let glass = Path { path in
            path.move(to: at(-7, 16))
            path.addQuadCurve(to: at(-5, 35), control: at(-11, 26))
            path.addLine(to: at(5, 35))
            path.addQuadCurve(to: at(7, 16), control: at(11, 26))
            path.closeSubpath()
        }
        c.fill(glass, with: .color(color(0x7E86B4, 0, 0.9)))
        c.fill(glass, with: .radialGradient(
            Gradient(colors: [
                Color(red: 1, green: 0.99, blue: 0.9).opacity(level), Color(red: 1, green: 0.84, blue: 0.48).opacity(level)
            ]),
            center: at(0, 27), startRadius: 0, endRadius: 13
        ))
        c.stroke(line(at(-3.4, 17), at(-3.8, 34)), with: .color(color(0x3A2C48, level * 0.6, 0.8)), lineWidth: 1)
        c.stroke(line(at(3.4, 17), at(3.8, 34)), with: .color(color(0x3A2C48, level * 0.6, 0.8)), lineWidth: 1)
        c.fill(box(0, 36.5, 14, 4, 1.5), with: .color(color(0x3A2C48, level * 0.5)))
        shine(&context, map.lampPlace(lantern), 44 * size, level * 0.62)
    }

    // MARK: The teddy's boat

    private static let teddyWide = 104.0

    func drawTeddysBoat(in context: inout GraphicsContext, isFront: Bool) {
        guard harbour.teddy != .away else { return }
        let boat = harbour.teddyBoat, lit = 0.86, stand = Stand(boat.facing.value), s = stand.side, w = stand.part
        if !isFront {
            drawShade(context, boat, wide: Self.teddyWide * w)
            drawMirror(context, boat, wide: Self.teddyWide * w, 0xE8785E, lit)
        }
        var c = placed(context, boat)
        c.scaleBy(x: boat.facing.value < 0 ? -1 : 1, y: 1)
        let hull = Hull(wide: 100, high: 24, bow: 3, foot: 5, dip: 15, stand: stand)
        if !isFront {
            let inside = oval(s, -23, 100 * w, 15)
            c.fill(inside, with: .color(color(0x5A3A34, 0.5)))
            c.fill(box(0, -21, 50 * w, 9, 4), with: .color(color(0xF6C544, lit)))
            // Its lamp is at the stern, out of their way.
            c.stroke(Path { path in
                path.move(to: at(-44 * s, -22))
                path.addCurve(to: at(-39 * s, -62), control1: at(-56 * s, -46), control2: at(-50 * s, -66))
            }, with: .color(color(0x6B4633, lit)), style: StrokeStyle(lineWidth: 2.6, lineCap: .round))
            drawLamp(&c, -39 * s, -56, 1, size: 1.15)
            c.stroke(inside, with: .color(color(0xF7E7C8, lit)), lineWidth: 2.4)
            return
        }
        let path = hull.outline
        c.fill(path, with: fall(color(0xE8785E, lit), color(0xA63F50, lit), -26, 6))
        var side = c
        side.clip(to: path)
        side.stroke(hull.rim.offsetBy(dx: 0, dy: 11), with: .color(color(0xFFF1DC, lit)), lineWidth: 3)
        side.stroke(hull.stem, with: .color(color(0xA63F50, lit, stand.across)), lineWidth: 2.4)
        side.fill(box(0, 5, 120, 6), with: .color(color(0x141B42, 0, 0.45)))
        c.stroke(hull.rim, with: .color(color(0xF7E7C8, lit)), style: StrokeStyle(lineWidth: 4, lineCap: .round))
        drawFoam(context, boat, wide: Self.teddyWide * w)
        shine(&context, map.lampPlace(boat, isTeddys: true), 34 * map.depth(boat.place.y) * u, 0.7)
    }

    // MARK: In front of him

    func drawNear(in context: inout GraphicsContext) {
        drawTeddysBoat(in: &context, isFront: true)
        for lantern in harbour.lanterns.reversed() { draw(lantern, in: &context) }
        drawLeaps(in: &context)
        drawPost(in: &context)
        if !(harbour.gull.place.y < map.horizon + 0.3 * map.deep && harbour.gull.size < 0.7) { drawGull(in: &context) }
        for drop in harbour.drops {
            let fast = min(2.4, 1 + hypot(drop.speed.dx, drop.speed.dy) / 260)
            var c = context
            c.translateBy(x: drop.place.x, y: drop.place.y)
            c.rotate(by: .radians(atan2(drop.speed.dy, drop.speed.dx)))
            let near = exp(-hypot(drop.place.x - harbour.light.x, drop.place.y - harbour.light.y) / (90 * u)) * harbour.power
            c.fill(oval(0, 0, drop.size * fast, drop.size), with: .color(color(0xFFE6DC, 0.35 + near, min(0.9, drop.age * 16))))
        }
        // His light lies a little on whatever it passes over.
        if !map.isWater(harbour.light), harbour.light.y > map.horizon { shine(&context, harbour.light, 70 * u, 0.2 * harbour.power, 0xFFB765) }
    }

    private func drawPost(in context: inout GraphicsContext) {
        var c = context
        c.translateBy(x: map.post.x, y: map.post.y)
        c.scaleBy(x: u, y: u)
        let near = exp(-hypot(map.post.x - harbour.light.x, map.post.y + 20 - harbour.light.y) / (90 * u)) * harbour.power * 0.6
        c.fill(oval(0, 66, 62, 14), with: .radialGradient(
            Gradient(colors: [color(0x0C1233, 0, 0.6), color(0x0C1233, 0, 0)]), center: at(0, 66), startRadius: 8, endRadius: 31
        ))
        let body = Path { path in
            path.move(to: at(-12, 0))
            path.addLine(to: at(-13, 66))
            path.addQuadCurve(to: at(13, 66), control: at(0, 73))
            path.addLine(to: at(12, 0))
            path.closeSubpath()
        }
        c.fill(body, with: .linearGradient(
            Gradient(colors: [color(0x9A6B52, near), color(0x7A5040, near), color(0x472F3A, near)]), startPoint: at(-12, 0), endPoint: at(13, 0)
        ))
        c.fill(body, with: .linearGradient(
            Gradient(colors: [color(0x1A2450, 0, 0), color(0x1A2450, 0, 0.75)]), startPoint: at(0, 34), endPoint: at(0, 68)
        ))
        for y in [17.0, 22, 27] {
            c.stroke(Path { path in
                path.move(to: at(-13, y - 1))
                path.addQuadCurve(to: at(13, y - 1), control: at(0, y + 5))
            }, with: .color(color(y == 22 ? 0xF2C9A0 : 0xC99B72, near)), lineWidth: 4)
        }
        c.fill(oval(0, 0, 27, 9), with: .color(color(0xE3B98C, near)))
        c.stroke(oval(0, 0, 15, 4.6), with: .color(color(0x9A6B52, near)), lineWidth: 1)
        let lull = sin(harbour.time * 1.3)
        c.stroke(oval(0, 67, 36 + lull * 3, 8 + lull), with: .color(color(0xF6D5CB, near, 0.3)), lineWidth: 1.3)
    }

    // MARK: The gull

    private func drawGull(in context: inout GraphicsContext) {
        let gull = harbour.gull, open = min(1.05, max(0, gull.spread.value)), awake = min(1, max(0, gull.awake.value))
        let near = exp(-hypot(gull.place.x - harbour.light.x, gull.place.y - 20 * u - harbour.light.y) / (90 * u)) * harbour.power
        let lit = 0.18 + 0.75 * near + 0.1 * harbour.lamp
        let flying = gull.isFlying ? open : 0
        var c = context
        c.translateBy(x: gull.place.x, y: gull.place.y)
        c.scaleBy(x: u * gull.size, y: u * gull.size)
        // Drawn facing left.
        let way = -gull.facing.value
        c.scaleBy(x: way < 0 ? min(-0.2, way) : max(0.2, way), y: 1)
        c.translateBy(x: 0, y: -24)
        c.rotate(by: .radians(-gull.tilt.value))
        c.translateBy(x: 0, y: 24)
        let sunk = 8 * (1 - awake) + sin(harbour.time * 1.5) * 0.5 * (1 - awake)
        let feather = color(0xFBF8FC, lit), shade = color(0xCFC8E0, lit), grey = color(0x9AA2C4, lit), tip = color(0x45456A, lit)
        let orange = color(0xF7A83B, lit)

        // Far wing.
        if open > 0.04 { c.fill(wing(open, gull.beat - 0.04, isFar: true), with: .linearGradient(
            Gradient(colors: [color(0x7F87AE, lit), color(0x3B3C5C, lit)]), startPoint: at(0, -28), endPoint: wingTip(open, gull.beat - 0.04, isFar: true)
        )) }
        if flying < 0.9 {
            for x in [-3.0, 5] {
                c.stroke(line(at(x, -14 + sunk * 0.6), at(x, -1)), with: .color(orange), style: StrokeStyle(lineWidth: 2.3 * (1 - flying), lineCap: .round))
                c.stroke(line(at(x + 1, -0.6), at(x - 6, -0.6)), with: .color(orange), style: StrokeStyle(lineWidth: 2.6 * (1 - flying), lineCap: .round))
            }
        }
        c.translateBy(x: 0, y: sunk)
        // Tail and body.
        for (turn, hex) in [(4.0, tip), (-3, shade)] {
            c.fill(Path { path in
                path.move(to: at(15, -29))
                path.addQuadCurve(to: at(37, -27 + turn), control: at(26, -31 + turn * 0.5))
                path.addQuadCurve(to: at(14, -21), control: at(26, -22 + turn * 0.5))
            }, with: .color(hex))
        }
        let long = 2 * flying
        c.fill(Path { path in
            path.move(to: at(-22 - long, -27))
            path.addCurve(to: at(24, -27), control1: at(-19, -40 + 3 * flying), control2: at(6, -39 + 3 * flying))
            path.addCurve(to: at(-22 - long, -27), control1: at(15, -9 - 2 * flying), control2: at(-20, -8 - 2 * flying))
        }, with: fall(feather, shade, -38, -10))
        // Neck and head: in between its shoulders as it sleeps, up as it stretches, forward as it flies.
        let reach = gull.stretch.value * 9 * (1 - flying)
        let head = at(-14 - 9 * flying + 5 * (1 - awake), -45 - reach + 12 * flying + 8 * (1 - awake))
        c.stroke(line(at(-11 - 3 * flying, -29), at(head.x + 2, head.y + 2)), with: .color(feather), style: StrokeStyle(lineWidth: 16, lineCap: .round))
        var h = c
        h.translateBy(x: head.x, y: head.y)
        h.rotate(by: .degrees(-18 * (1 - awake)))
        h.fill(Path { path in
            path.move(to: at(-8, -3.5))
            path.addQuadCurve(to: at(-25, 4), control: at(-22, -4))
            path.addQuadCurve(to: at(-8, 4.5), control: at(-18, 4.5))
        }, with: .color(orange))
        h.fill(oval(-20, 2.4, 2.8, 2.8), with: .color(color(0xD9525A, lit)))
        h.fill(oval(0, 0, 23, 22), with: .color(feather))
        // The lid goes up over a round eye.
        let eye = max(0, (awake - 0.25) / 0.75)
        if eye > 0.08 {
            h.fill(oval(-4, -1.5, 8.6, 8.6 * eye), with: .color(.white))
            h.stroke(oval(-4, -1.5, 8.6, 8.6 * eye), with: .color(orange), lineWidth: 1.1)
            h.fill(oval(-5.2, -1.3, 4.4, min(4.4, 8 * eye)), with: .color(color(0x1D1B26)))
            h.fill(oval(-5.9, -2.3, 1.4 * eye, 1.4 * eye), with: .color(.white))
        } else {
            h.stroke(Path { path in
                path.move(to: at(-8, -2))
                path.addQuadCurve(to: at(-0.5, -2), control: at(-4, 2.4))
            }, with: .color(color(0x2B2740, lit * 0.4)), style: StrokeStyle(lineWidth: 1.7, lineCap: .round))
        }
        // Near wing.
        c.fill(wing(open, gull.beat, isFar: false), with: .linearGradient(
            Gradient(stops: [.init(color: grey, location: 0), .init(color: grey, location: 0.55), .init(color: tip, location: 0.86)]),
            startPoint: at(-2, -28), endPoint: wingTip(open, gull.beat, isFar: false)
        ))
    }

    private func wingTip(_ open: Double, _ beat: Double, isFar: Bool) -> CGPoint {
        let late = sin((beat - 0.1) * 2 * .pi), far = isFar ? -7.0 : 0
        return at(32 + (14 + far - 32) * open, -23 + (-34 - 34 * late + 23) * open)
    }

    /// One shape from folded along its back to wide open: each of its points goes from one place to the other.
    private func wing(_ open: Double, _ beat: Double, isFar: Bool) -> Path {
        let up = sin(beat * 2 * .pi), far = isFar ? -6.0 : 0, tip = wingTip(open, beat, isFar: isFar)
        func mix(_ a: CGPoint, _ b: CGPoint) -> CGPoint { at(a.x + (b.x - a.x) * open, a.y + (b.y - a.y) * open) }
        let front = mix(at(-9, -29), at(-10 + far, -30)), back = mix(at(6, -18), at(13 + far, -27))
        return Path { path in
            path.move(to: front)
            path.addCurve(to: tip, control1: mix(at(-3, -38), at(-13 + far, -36 - 24 * up)), control2: mix(at(17, -34), at(-5 + far, -40 - 32 * up)))
            path.addCurve(to: back, control1: mix(at(22, -20), at(15 + far, -32 - 24 * up)), control2: mix(at(14, -15), at(15 + far, -28 - 12 * up)))
            path.addQuadCurve(to: front, control: mix(at(-8, -17), at(0 + far, -22)))
        }
    }
}
