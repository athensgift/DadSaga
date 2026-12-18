import DesignSystem
import HeroArt
import SwiftUI

/// The toys on the floor with the light, and the dust in it.
struct TheatreFloor: View {
    let theatre: Theatre
    let room: Room

    var body: some View {
        let scene = theatre.scene, teddy = scene.pieces[Prop.teddy.rawValue].figure
        Canvas { context, _ in
            context.scaleBy(x: room.scale, y: room.scale)
            context.translateBy(x: 0, y: -room.top)
            let bear = context.resolveSymbol(id: "teddy")
            let pieces = scene.pieces.sorted { $0.place.y < $1.place.y }, lamp = 588.0
            for piece in pieces where piece.place.y < lamp { thing(piece, scene, bear, context) }
            context.lamp(room.owl, scene.eyes, scene.airTime)
            for piece in pieces where piece.place.y >= lamp { thing(piece, scene, bear, context) }
            motes(scene.airTime, context)
            if let hint = scene.hint, hint.place.y > Room.wall { context.ring(hint) }
        } symbols: {
            WhyToyTeddy(hang: teddy.hang, legs: teddy.legs, ears: teddy.legs * 0.3, size: 0.74).tag("teddy")
        }
    }

    private func thing(
        _ piece: Piece, _ scene: Theatre.Scene, _ bear: GraphicsContext.ResolvedSymbol?, _ context: GraphicsContext
    ) {
        // Its dark on the floor, away from the light.
        let high = min(1, piece.lift / 90), wide = Room.half(piece.prop) * 2 * (1 - 0.35 * high)
        let away = piece.light * 9
        var ground = context
        ground.addFilter(.blur(radius: (2.5 + 3 * high) * room.scale))
        let dark = CGRect(x: piece.place.x - wide / 2 - away, y: piece.place.y - 7, width: wide + away * 0.6, height: 13)
        ground.fill(
            Path(ellipseIn: dark), with: .color(Color(rgb: 0x1A1026).opacity(0.5 * (1 - 0.6 * high)))
        )
        var context = context
        let held = -64 * piece.figure.hang
        context.translateBy(x: piece.place.x, y: piece.place.y - piece.lift + held)
        context.rotate(by: .degrees(piece.turn))
        context.scaleBy(x: 1 - piece.give * 0.8, y: 1 + piece.give)
        context.translateBy(x: 0, y: -held)
        if piece.prop == .teddy {
            if let bear { context.draw(bear, at: .zero, anchor: .center) }
        } else {
            context.toy(piece.prop, turning: piece.figure.life * piece.light * scene.airTime * 2)
        }
    }

    /// Dust in the light, so slow that it is hardly there.
    private func motes(_ time: Double, _ context: GraphicsContext) {
        for index in 0..<14 {
            let part = (time * (0.018 + 0.014 * scatter(index)) + scatter(index, 1)).truncatingRemainder(dividingBy: 1)
            let x = mix(room.owl.x - 30, room.bed + 10, part)
            let y = 520 - 190 * part * scatter(index, 2) + 9 * sin(time * 0.5 + Double(index))
            let size = 1.4 + 1.6 * scatter(index, 3)
            context.fill(
                Path(ellipseIn: CGRect(x: x, y: y, width: size, height: size)),
                with: .color(Color(rgb: 0xFFE9B8).opacity(0.5 * sin(part * .pi)))
            )
        }
    }
}

extension GraphicsContext {
    /// It opens softly, and is gone.
    func ring(_ hint: TouchHint) {
        for late in [0.0, 0.28] {
            let part = hint.part - late
            guard part > 0, part < 0.72 else { continue }
            let reach = (26 + 34 * (hint.isStill ? 0.3 : part)) * hint.size
            let fade = ease(part, 0, 0.15) * (1 - ease(part, 0.2, 0.72))
            let circle = Path(ellipseIn: CGRect(
                x: hint.place.x - reach, y: hint.place.y - reach, width: 2 * reach, height: 2 * reach
            ))
            stroke(circle, with: .color(Color(rgb: 0xFFF3D0).opacity(0.75 * fade)), lineWidth: 3)
        }
    }
}
