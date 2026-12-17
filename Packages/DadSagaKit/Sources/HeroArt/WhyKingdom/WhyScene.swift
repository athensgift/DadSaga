import SwiftUI

/// What the night's canvases draw, from back to front. The teddy is the games' own drawing, which a canvas takes as a
/// symbol.
struct WhyScene {
    let picture: WhyPicture
    /// How large one of the room's units is on the screen.
    let scale: Double
    let teddy: GraphicsContext.ResolvedSymbol?

    // MARK: Behind the child

    func back(_ context: GraphicsContext) {
        context.halo(WhyRoom.owl, radius: 330, WhyPalette.lamplight, 0.55)
        window(context)
        context.box(CGRect(x: 8, y: 168, width: 206, height: 130), radius: 22, WhyPalette.headboard)
        context.box(CGRect(x: 38, y: 188, width: 150, height: 86), radius: 32, WhyPalette.pillow)
        for item in picture.items where item.light > 0.01 { shadow(item, context) }
    }

    /// One fixed pane in the sloping roof: no blind, no cord, and nobody reaches it from the bed.
    private func window(_ context: GraphicsContext) {
        func pane(_ half: Double, _ height: Double) -> [CGPoint] {
            let middle = WhyRoom.window
            return [
                CGPoint(x: middle.x - half + 9, y: middle.y - height), CGPoint(x: middle.x + half - 1, y: middle.y - height),
                CGPoint(x: middle.x + half, y: middle.y + height), CGPoint(x: middle.x - half, y: middle.y + height)
            ]
        }
        context.polygon(pane(49, 35), WhyPalette.frame)
        context.polygon(pane(42, 28), WhyPalette.pane)
    }

    /// The thing itself again, dark, on the wall: on the line from the owl through it, and bigger the nearer it is to the owl.
    private func shadow(_ item: WhyPicture.Item, _ context: GraphicsContext) {
        let near = min(1, max(0, (item.root.x - 232) / (WhyRoom.nearest - 232)))
        let size = 1.15 + 1.55 * near
        var layer = context
        layer.opacity = 0.5 * item.light * item.opacity
        layer.addFilter(.blur(radius: (2 + 2.5 * near) * scale))
        layer.addFilter(.colorMultiply(.black))
        // It stands behind the bed, and slides away from the light as it grows.
        layer.translateBy(x: item.root.x - 66 - near * 74, y: 248 + (item.root.y - WhyRoom.back) * 1.25)
        layer.scaleBy(x: size, y: size)
        layer.translateBy(x: -item.root.x, y: -item.root.y)
        var item = item
        item.opacity = 1
        layer.drawLayer { draw(item, $0) }
    }

    // MARK: In front of the child

    func front(_ context: GraphicsContext) {
        bed(context)
        context.oval(226, 372, 470, 88, WhyPalette.rugEdge)
        context.oval(226, 372, 436, 74, WhyPalette.rug)
        dark(context)
        stars(context)
        // Low and wide, with nothing on it but the owl and what he puts there.
        for leg in [222.0, 428] { context.box(CGRect(x: leg, y: 262, width: 12, height: 62), radius: 3, WhyPalette.tableLeg) }
        context.box(CGRect(x: 206, y: 230, width: 250, height: 32), radius: 8, WhyPalette.table)
        context.box(CGRect(x: 206, y: 256, width: 250, height: 12), radius: 5, WhyPalette.tableEdge)
        WhyThings.owl(context, eyes: picture.eyes)
        for item in picture.items where item.place == .table { draw(item, context) }
    }

    /// On the rug: they are nearer than the table, and than the arm that reaches it.
    func rug(_ context: GraphicsContext) {
        WhyThings.basket(context, tip: picture.basketTip)
        for item in picture.items where item.place == .rug { draw(item, context) }
    }

    /// What is in his hand, the look and the music: over everything.
    func over(_ context: GraphicsContext) {
        for item in picture.items where item.place == .hand { draw(item, context) }
        for mark in picture.marks { draw(mark, context) }
        if let ring = picture.ring, picture.ringOpacity > 0.01 {
            let size = ring == WhyRoom.window ? 104.0 : 52
            let circle = Path(ellipseIn: CGRect(x: ring.x - size / 2, y: ring.y - size / 2, width: size, height: size))
            context.stroke(circle, with: .color(.white.opacity(0.7 * picture.ringOpacity)), lineWidth: 2.5)
        }
    }

    private func bed(_ context: GraphicsContext) {
        let blanket = Path { path in
            path.move(to: CGPoint(x: 12, y: 316))
            path.addLine(to: CGPoint(x: 12, y: 262))
            path.addQuadCurve(to: CGPoint(x: 210, y: 262), control: CGPoint(x: 111, y: 244))
            path.addLine(to: CGPoint(x: 210, y: 316))
            path.closeSubpath()
        }
        context.fill(blanket, with: .linearGradient(
            Gradient(colors: [WhyPalette.blanket, WhyPalette.blanketShade]),
            startPoint: CGPoint(x: 0, y: 250), endPoint: CGPoint(x: 0, y: 312)
        ))
        let fold = Path { path in
            path.move(to: CGPoint(x: 14, y: 266))
            path.addQuadCurve(to: CGPoint(x: 208, y: 266), control: CGPoint(x: 111, y: 248))
        }
        context.stroke(fold, with: .color(WhyPalette.sheet), style: StrokeStyle(lineWidth: 13, lineCap: .round))
        for leg in [16.0, 192] { context.box(CGRect(x: leg, y: 316, width: 12, height: 14), radius: 3, WhyPalette.tableEdge) }
        context.box(CGRect(x: 4, y: 300, width: 214, height: 22), radius: 8, WhyPalette.bedFoot)
    }

    /// Everything on the bucket's far side from the light, and the floor a little. It fades out towards the
    /// light, and goes on past the picture's left edge.
    private func dark(_ context: GraphicsContext) {
        let dark = picture.dark, edge = picture.darkEdge
        guard dark > 0.005 else { return }
        let night = WhyPalette.night
        let wall = Gradient(stops: [
            .init(color: night.opacity(dark), location: 0), .init(color: night.opacity(dark * 0.5), location: 0.55),
            .init(color: night.opacity(0), location: 1)
        ])
        context.fill(
            Path(CGRect(x: -600, y: -900, width: edge + 750, height: 900 + WhyRoom.floor)),
            with: .linearGradient(wall, startPoint: CGPoint(x: edge - 120, y: 0), endPoint: CGPoint(x: edge + 130, y: 0))
        )
        // Gone before the canvas ends, which beside the words is in plain sight.
        let floor = Gradient(colors: [night.opacity(dark * 0.4), night.opacity(0)])
        context.fill(
            Path(CGRect(x: -600, y: WhyRoom.floor, width: 1300, height: 90)),
            with: .linearGradient(floor, startPoint: CGPoint(x: edge - 120, y: 0), endPoint: CGPoint(x: 690, y: 0))
        )
    }

    private static let starPlaces = [(-26.0, -20.0), (4, -24), (25, -12), (-9, -3), (-29, 14), (12, 10), (28, 22)]

    private func stars(_ context: GraphicsContext) {
        for (place, light) in zip(Self.starPlaces, picture.stars) {
            let spot = CGPoint(x: WhyRoom.window.x + place.0, y: WhyRoom.window.y + place.1)
            context.halo(spot, radius: 12, WhyPalette.starGlow, 0.6 * light)
            let size = 3 + 2.8 * light
            context.oval(spot.x, spot.y, size, size, WhyPalette.star.opacity(0.22 + 0.78 * light))
        }
    }

    // MARK: One thing

    /// Where a hanging teddy is held, over its foot.
    static let held = -60.0
    /// How large the games' teddy is in this room.
    static let teddySize = 0.62

    private func draw(_ item: WhyPicture.Item, _ context: GraphicsContext) {
        var context = context
        context.opacity *= item.opacity
        let pivot = switch item.thing {
        case .teddy: Self.held * picture.teddy.hang
        case .stick: -5.0
        case .bucket, .musicBox: 0.0
        }
        context.placed(at: item.foot, turn: item.turn, pivot: pivot) { context in
            switch item.thing {
            case .bucket: WhyThings.bucket(context, flip: item.flip, isWide: picture.isBoxCovered)
            case .musicBox: WhyThings.musicBox(context, knob: picture.knob)
            case .stick: WhyThings.stick(context)
            case .teddy: if let teddy { context.draw(teddy, at: .zero, anchor: .center) }
            }
        }
    }

    private func draw(_ mark: WhyPicture.Mark, _ context: GraphicsContext) {
        let fade = min(1, mark.age * 12) * min(1, (1 - mark.age) * 2.2)
        guard mark.kind != .knock else {
            let size = 14 + 44 * mark.age
            let ring = CGRect(x: mark.place.x - size / 2, y: mark.place.y - size * 0.2, width: size, height: size * 0.4)
            return context.stroke(Path(ellipseIn: ring), with: .color(.white.opacity(0.6 * (1 - mark.age))), lineWidth: 2)
        }
        let size = mark.kind == .note ? 22.0 : 12
        context.draw(
            Text(Image(systemName: "music.note")).font(.system(size: size, weight: .bold))
                .foregroundStyle(WhyPalette.note.opacity(fade)),
            at: mark.place
        )
    }
}
