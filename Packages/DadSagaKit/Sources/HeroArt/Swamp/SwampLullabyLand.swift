import SwiftUI

/// The sky, the shore and the raft, in the canvas's units and past its edges to the screen's.
struct SwampLullabyLand {
    let visible: CGRect
    private var shore: CGFloat { SwampLullaby.shore }

    func drawSky(in context: inout GraphicsContext) {
        let sky = CGRect(x: visible.minX, y: visible.minY, width: visible.width, height: shore + 4 - visible.minY)
        context.fill(Path(sky), with: .linearGradient(
            Gradient(colors: [SwampPalette.skyTopClear, Color(rgb: 0x223F72), Color(rgb: 0x397079)]),
            startPoint: CGPoint(x: 0, y: visible.minY), endPoint: CGPoint(x: 0, y: shore)
        ))
    }

    func drawLand(in context: inout GraphicsContext) {
        for (height, turns, shift, color) in [(58.0, 1.1, 0.1, Color(rgb: 0x2A5763)), (30, 1.9, 0.55, Color(rgb: 0x1F4650))] {
            let path = Path { path in
                path.move(to: CGPoint(x: visible.minX, y: shore + 2))
                for x in stride(from: visible.minX, through: visible.maxX + 6, by: 6) {
                    let across = x / 390 + shift
                    let rise = height + GameMotion.wave(across * turns) * 13 + GameMotion.wave(across * turns * 2.7 + 0.2) * 6
                    path.addLine(to: CGPoint(x: x, y: shore - rise))
                }
                path.addLine(to: CGPoint(x: visible.maxX + 6, y: shore + 2))
            }
            context.fill(path, with: .color(color))
        }
        trees(in: &context)
        let water = CGRect(x: visible.minX, y: shore, width: visible.width, height: visible.maxY - shore)
        context.fill(Path(water), with: .linearGradient(
            Gradient(colors: [Color(rgb: 0x35797A), SwampPalette.waterTop, Color(rgb: 0x143A44)]),
            startPoint: CGPoint(x: 0, y: shore), endPoint: CGPoint(x: 0, y: visible.maxY)
        ))
        // The far shore's own edge of light.
        let edge = CGRect(x: visible.minX, y: shore, width: visible.width, height: 1.5)
        context.fill(Path(edge), with: .color(.white.opacity(0.14)))
        willow(in: &context)
        reeds(at: visible.minX + 12, ground: 400, in: &context)
        reeds(at: visible.maxX - 44, ground: 352, in: &context)
    }

    private func trees(in context: inout GraphicsContext) {
        for (index, x) in stride(from: visible.minX - 10, through: visible.maxX + 30, by: 47).enumerated() {
            let high = CGFloat((index * 37) % 26), wide = CGFloat(34 + (index * 23) % 22)
            let crown = CGRect(x: x, y: shore - 34 - high, width: wide, height: 38 + high)
            context.fill(Path(ellipseIn: crown), with: .color(Color(rgb: 0x183A42)))
        }
    }

    private func reeds(at x: CGFloat, ground: CGFloat, in context: inout GraphicsContext) {
        for (index, (height, lean)) in [(120.0, -9.0), (168, 3), (96, -4), (142, 8), (112, 13)].enumerated() {
            let foot = CGPoint(x: x + CGFloat(index) * 9 - 10, y: ground), top = CGPoint(x: foot.x + lean, y: ground - height)
            let stem = Path { $0.move(to: foot); $0.addQuadCurve(to: top, control: CGPoint(x: foot.x, y: ground - height * 0.5)) }
            context.stroke(stem, with: .color(SwampPalette.reed), style: StrokeStyle(lineWidth: 3, lineCap: .round))
            let cattail = CGRect(x: top.x - 4, y: top.y - 14, width: 8, height: 28)
            context.fill(Capsule().path(in: cattail), with: .color(SwampPalette.cattail))
        }
    }

    /// Over the top left corner, its strands hanging behind the dad.
    private func willow(in context: inout GraphicsContext) {
        let lengths: [CGFloat] = [120, 178, 104, 150, 196, 132, 164]
        var context = context
        context.translateBy(x: visible.minX, y: min(0, visible.minY) + max(0, visible.minY) * 0.6)
        for (layer, color) in SwampPalette.willow.enumerated() {
            let row = CGFloat(layer)
            for index in 0..<(8 - layer) {
                let place = CGFloat(index)
                let strand = CGRect(x: place * 17 + row * 7 - 12, y: 46 - place * place * 0.8 - row * 6, width: 7,
                                    height: lengths[(index * 3 + layer * 2) % 7] * (1 - row * 0.12))
                context.fill(Capsule().path(in: strand), with: .linearGradient(
                    Gradient(colors: [color, color.opacity(0.3)]), startPoint: CGPoint(x: 0, y: strand.minY),
                    endPoint: CGPoint(x: 0, y: strand.maxY)
                ))
            }
            for index in 0..<7 {
                let place = CGFloat(index), radius = 36 - place * 2.5
                let centre = CGPoint(x: place * 23 - 14, y: 26 - row * 12 - place * 2)
                let crown = CGRect(x: centre.x - radius, y: centre.y - radius, width: radius * 2, height: radius * 2)
                context.fill(Path(ellipseIn: crown), with: .color(color))
            }
        }
    }

    func drawRaft(in context: inout GraphicsContext) {
        let near = SwampLullaby.deckEnd
        context.fill(Path(ellipseIn: CGRect(x: -6, y: near - 20, width: 402, height: 40)), with: .color(.black.opacity(0.26)))
        // The logs under it.
        for x in stride(from: 24.0, through: 366, by: 57) {
            let log = CGRect(x: x - 13, y: near - 9, width: 26, height: 19)
            let ring = CGRect(x: x - 7, y: near - 4, width: 14, height: 10)
            context.fill(Path(ellipseIn: log), with: .color(SwampPalette.woodDeep))
            context.stroke(Path(ellipseIn: ring), with: .color(GamePalette.wood.opacity(0.5)), lineWidth: 1.5)
        }
        let top = Path { path in
            path.move(to: CGPoint(x: 26, y: 408))
            path.addLine(to: CGPoint(x: 364, y: 408))
            path.addLine(to: CGPoint(x: 384, y: near - 8))
            path.addLine(to: CGPoint(x: 6, y: near - 8))
            path.closeSubpath()
        }
        context.stroke(top, with: .color(GamePalette.wood), style: StrokeStyle(lineWidth: 8, lineJoin: .round))
        context.fill(top, with: .linearGradient(
            Gradient(colors: [Color(rgb: 0x7C5334), Color(rgb: 0xA06F48)]), startPoint: CGPoint(x: 0, y: 408),
            endPoint: CGPoint(x: 0, y: near - 8)
        ))
        for (index, y) in [418.0, 430, 444].enumerated() {
            let out = 20 * (y - 408) / 58
            let line = CGRect(x: 26 - out, y: y, width: 338 + out * 2, height: 1.2 + Double(index) * 0.3)
            context.fill(Path(line), with: .color(GamePalette.plankLine.opacity(0.5)))
        }
        let edge = CGRect(x: 2, y: near - 13, width: 386, height: 12)
        context.fill(RoundedRectangle(cornerRadius: 5).path(in: edge), with: .linearGradient(
            Gradient(colors: [GamePalette.woodLight, GamePalette.wood]), startPoint: CGPoint(x: 0, y: near - 13),
            endPoint: CGPoint(x: 0, y: near - 1)
        ))
        // His rug.
        context.fill(Path(ellipseIn: CGRect(x: 34, y: 422, width: 168, height: 30)), with: .color(SwampPalette.rug.opacity(0.55)))
        let border = CGRect(x: 44, y: 425.5, width: 148, height: 23)
        context.stroke(Path(ellipseIn: border), with: .color(SwampPalette.rugLine.opacity(0.7)), lineWidth: 1.6)
    }
}
