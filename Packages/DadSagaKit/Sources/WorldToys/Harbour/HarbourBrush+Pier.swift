import SwiftUI

extension HarbourBrush {
    func drawPier(in context: inout GraphicsContext) {
        let far = map.pierFar.y, low = map.size.height + 4
        drawPosts(context, far, low)
        let deck = Path { path in
            path.addLines([at(back(far), far), at(edge(far), far), at(edge(low), low), at(back(low), low)])
            path.closeSubpath()
        }
        context.fill(deck, with: fall(color(0x8F6250), color(0xB27C58), far, low))
        var boards = context
        boards.clip(to: deck)
        drawBoards(boards, far, low)
        context.stroke(line(at(edge(far), far), at(edge(low), low)), with: .color(color(0xD9A878, 0.15)), lineWidth: 1.8 * unit)
        context.stroke(line(at(back(far), far), at(back(low), low)), with: .color(color(0x57382F)), lineWidth: 1.8 * unit)
        // He stands on it.
        context.fill(oval(map.dadFeet.x, map.dadFeet.y - 1 * unit, 74 * unit, 15 * unit), with: .radialGradient(
            Gradient(colors: [color(0x120D22, 0, 0.75), color(0x120D22, 0, 0)]),
            center: at(map.dadFeet.x, map.dadFeet.y - 1 * unit), startRadius: 8 * unit, endRadius: 38 * unit
        ))
    }

    private func edge(_ y: Double) -> Double { map.pierEdge(at: y) }
    private func back(_ y: Double) -> Double { map.pierBack(at: y) }

    /// Seen from above, so the rows get nearer to each other as they go away.
    private func row(_ part: Double, _ far: Double, _ low: Double) -> Double {
        far + (low - far) * (part / (part + 2.1 * (1 - part)))
    }

    private func drawPosts(_ context: GraphicsContext, _ far: Double, _ low: Double) {
        // Its posts and its shade in the water.
        context.fill(Path { path in
            path.addLines([
                at(edge(far), far), at(edge(low), low), at(edge(low) + 20 * unit, low),
                at(edge(far) + 4 * unit, far + 5 * unit)
            ])
            path.closeSubpath()
        }, with: .color(color(0x0C1233, 0, 0.5)))
        for part in [0.2, 0.42, 0.62, 0.78, 0.9] {
            let y = row(part, far, low), size = (0.3 + 0.7 * (y - far) / (low - far)) * unit, x = edge(y) - 1 * size
            context.fill(
                Path(
                    roundedRect: CGRect(x: x - 5 * size, y: y - 4 * size, width: 11 * size, height: 30 * size),
                    cornerRadius: 3 * size
                ),
                with: fall(color(0x6E4A40), color(0x2C2346, 0, 0), y, y + 26 * size)
            )
        }
        // Its side.
        context.fill(Path { path in
            path.addLines([
                at(edge(far), far), at(edge(low), low), at(edge(low) + 3 * unit, low + 14 * unit),
                at(edge(far) + 1, far + 4 * unit)
            ])
            path.closeSubpath()
        }, with: .color(color(0x57382F)))
    }

    private func drawBoards(_ context: GraphicsContext, _ far: Double, _ low: Double) {
        var boards = context
        let count = 25
        for index in 0..<count {
            let top = row(Double(index) / Double(count), far, low), bottom = row(Double(index + 1) / Double(count), far, low)
            func fill(_ high: Double, _ color: Color) {
                boards.fill(
                    Path(CGRect(x: -100 * unit, y: top, width: map.size.width + 100 * unit, height: high)), with: .color(color)
                )
            }
            if index % 3 == 1 {
                fill(bottom - top, color(0xD9A878, 0, 0.16))
            } else if index % 5 == 2 {
                fill(bottom - top, color(0x4A2E2C, 0, 0.16))
            }
            fill((0.6 + 1.5 * (top - far) / (low - far)) * unit, color(0x3F2818, 0, 0.75))
        }
        // The lanterns' light on the boards, and his.
        boards.blendMode = .plusLighter
        for lantern in harbour.lanterns where lantern.ember.level > 0.005 {
            let lamp = map.lampPlace(lantern), size = lantern.size * unit
            var pool = boards
            pool.translateBy(x: lamp.x - 26 * size, y: lantern.foot.y)
            pool.scaleBy(x: 1, y: 0.42)
            shine(&pool, .zero, 118 * size, 0.42 * lantern.ember.level, 0xE8953F)
        }
        if harbour.finger.power > 0.01 {
            var pool = boards
            pool.translateBy(x: harbour.finger.light.x, y: harbour.finger.light.y)
            pool.scaleBy(x: 1, y: 0.6)
            shine(&pool, .zero, 92 * unit, 0.42 * harbour.finger.power, 0xE8953F)
        }
    }

    // MARK: The lanterns

    func draw(_ lantern: HarbourLantern, in context: inout GraphicsContext) {
        let size = lantern.size * unit, level = lantern.ember.level
        let foot = lantern.foot, hook = map.hook(lantern), top = map.poleTop(lantern)
        let pole = Path { path in
            path.move(to: foot)
            path.addLine(to: at(top.x, top.y + 14 * size))
            path.addCurve(to: hook, control1: at(top.x, top.y - 4 * size), control2: at(hook.x, top.y - 4 * size))
        }
        context.stroke(
            pole, with: .color(color(0x2F2440, level * 0.35)), style: StrokeStyle(lineWidth: 4.6 * size, lineCap: .round)
        )
        context.stroke(
            pole.offsetBy(dx: 0.9 * size, dy: 0), with: .color(color(0x8C6B78, level, 0.8)),
            style: StrokeStyle(lineWidth: 1.3 * size, lineCap: .round)
        )
        context.fill(
            box(foot.x, foot.y - 2 * size, 11 * size, 8 * size, 2 * size), with: .color(color(0x2F2440, level * 0.3))
        )
        var pen = context
        pen.translateBy(x: hook.x, y: hook.y)
        pen.rotate(by: .radians(lantern.swing))
        pen.scaleBy(x: size, y: size)
        pen.stroke(line(at(0, 0), at(0, 13)), with: .color(color(0x2F2440, level * 0.4)), lineWidth: 1.6)
        pen.fill(Path { path in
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
        pen.fill(glass, with: .color(color(0x7E86B4, 0, 0.9)))
        pen.fill(glass, with: .radialGradient(
            Gradient(colors: [
                Color(red: 1, green: 0.99, blue: 0.9).opacity(level), Color(red: 1, green: 0.84, blue: 0.48).opacity(level)
            ]),
            center: at(0, 27), startRadius: 0, endRadius: 13
        ))
        pen.stroke(line(at(-3.4, 17), at(-3.8, 34)), with: .color(color(0x3A2C48, level * 0.6, 0.8)), lineWidth: 1)
        pen.stroke(line(at(3.4, 17), at(3.8, 34)), with: .color(color(0x3A2C48, level * 0.6, 0.8)), lineWidth: 1)
        pen.fill(box(0, 36.5, 14, 4, 1.5), with: .color(color(0x3A2C48, level * 0.5)))
        shine(&context, map.lampPlace(lantern), 44 * size, level * 0.62)
    }

    // MARK: The post in the water

    func drawPost(in context: inout GraphicsContext) {
        var pen = context
        pen.translateBy(x: map.post.x, y: map.post.y)
        pen.scaleBy(x: unit, y: unit)
        let near = near(CGPoint(x: map.post.x, y: map.post.y + 20), 90) * 0.6
        pen.fill(oval(0, 66, 62, 14), with: .radialGradient(
            Gradient(colors: [color(0x0C1233, 0, 0.6), color(0x0C1233, 0, 0)]), center: at(0, 66), startRadius: 8, endRadius: 31
        ))
        let body = Path { path in
            path.move(to: at(-12, 0))
            path.addLine(to: at(-13, 66))
            path.addQuadCurve(to: at(13, 66), control: at(0, 73))
            path.addLine(to: at(12, 0))
            path.closeSubpath()
        }
        pen.fill(body, with: .linearGradient(
            Gradient(colors: [color(0x9A6B52, near), color(0x7A5040, near), color(0x472F3A, near)]),
            startPoint: at(-12, 0), endPoint: at(13, 0)
        ))
        pen.fill(body, with: .linearGradient(
            Gradient(colors: [color(0x1A2450, 0, 0), color(0x1A2450, 0, 0.75)]), startPoint: at(0, 34), endPoint: at(0, 68)
        ))
        for y in [17.0, 22, 27] {
            pen.stroke(Path { path in
                path.move(to: at(-13, y - 1))
                path.addQuadCurve(to: at(13, y - 1), control: at(0, y + 5))
            }, with: .color(color(y == 22 ? 0xF2C9A0 : 0xC99B72, near)), lineWidth: 4)
        }
        pen.fill(oval(0, 0, 27, 9), with: .color(color(0xE3B98C, near)))
        pen.stroke(oval(0, 0, 15, 4.6), with: .color(color(0x9A6B52, near)), lineWidth: 1)
        let lull = sin(harbour.breeze * 1.3)
        pen.stroke(oval(0, 67, 36 + lull * 3, 8 + lull), with: .color(color(0xF6D5CB, near, 0.3)), lineWidth: 1.3)
    }
}
