import CoreGraphics
import Foundation

/// The water: a real surface of small columns that push each other, seen a little from above, so what runs out to the
/// horizon gets smaller, flatter and slower. Light stays a while where the finger was.
final class Sea {
    private(set) var columns = 0, rows = 0
    private(set) var cell = 5.0
    /// The top left of the water, and how far down it goes.
    private(set) var top = 0.0
    private(set) var size = CGSize.zero

    private var h: [Float] = [], v: [Float] = [], push: [Float] = [], glow: [Float] = []
    /// 0 where the pier stands: the waves come back from it.
    private var open: [Float] = []
    private var calm: [Float] = []
    private var speedX: [Float] = [], speedY: [Float] = []

    /// Points a second, close by.
    private static let speed = 250.0
    /// How much flatter a ring is than it is wide.
    static let flat = 0.56

    func fill(_ size: CGSize, from top: Double, isPier: (CGPoint) -> Bool) {
        self.size = size
        self.top = top
        let high = max(1, size.height - top)
        cell = max(4.5, (size.width * high / 9500).squareRoot())
        columns = Int(size.width / cell) + 2
        rows = Int(high / cell) + 2
        let count = columns * rows
        h = .init(repeating: 0, count: count)
        v = h
        push = h
        glow = h
        open = h
        calm = h
        speedX = .init(repeating: 0, count: rows)
        speedY = speedX
        for row in 0..<rows {
            let near = nearness(at: top + Double(row) * cell)
            speedX[row] = Float(pow(Self.speed * near / cell, 2))
            speedY[row] = Float(pow(Self.speed * near * (0.3 + 0.3 * near) / cell, 2))
            for column in 0..<columns {
                let index = row * columns + column
                open[index] = isPier(CGPoint(x: Double(column) * cell, y: top + Double(row) * cell)) ? 0 : 1
                // Over the edge of the picture the sea goes on: nothing comes back from there.
                let edge = min(column, columns - 1 - column, rows - 1 - row, row + 4)
                calm[index] = Float(0.8 + 9 * pow(max(0, 1 - Double(edge) / 7), 2))
            }
        }
    }

    /// 1 at the foot of the screen, less towards the horizon.
    func nearness(at y: Double) -> Double {
        0.4 + 0.6 * min(1, max(0, (y - top) / max(1, size.height - top)))
    }

    // MARK: What touches it

    /// Pushes the water up (or down) round a point, at once (`lift`, points) or as a speed (`kick`).
    func press(at point: CGPoint, radius: Double, lift: Double = 0, kick: Double = 0) {
        each(round: point, radius: radius) { index, far in
            // Up in the middle and down round it: no water is made.
            let part = Float(exp(-far * 2) * (1 - far))
            h[index] += Float(lift) * part
            v[index] += Float(kick) * part
        }
    }

    func shine(at point: CGPoint, radius: Double, _ much: Double) {
        each(round: point, radius: radius) { index, far in
            glow[index] = min(1.15, glow[index] + Float(much * exp(-far * 2.4)))
        }
    }

    /// A wave that runs one way, as long as `length` across it.
    func roll(from point: CGPoint, along way: CGVector, length: Double, height: Double) {
        let wide = 17.0
        let near = nearness(at: point.y)
        for row in 1..<max(2, rows - 1) {
            for column in 1..<max(2, columns - 1) {
                let dx = Double(column) * cell - point.x, dy = (top + Double(row) * cell - point.y) / Self.flat
                let on = dx * way.dx + dy * way.dy, across = dy * way.dx - dx * way.dy
                guard abs(on) < wide * 3, abs(across) < length * 2 else { continue }
                let rise = height * exp(-on * on / (wide * wide) - across * across / (length * length))
                let index = row * columns + column
                h[index] += Float(rise)
                v[index] += Float(2 * on / (wide * wide) * rise * Self.speed * near)
            }
        }
    }

    private func each(round point: CGPoint, radius: Double, _ act: (Int, Double) -> Void) {
        guard rows > 2, point.y > top - 8 else { return }
        let wide = max(cell * 1.5, radius * nearness(at: point.y)), high = max(cell * 1.2, wide * Self.flat)
        let x = point.x / cell, y = (point.y - top) / cell
        let spanX = wide / cell, spanY = high / cell
        let left = max(1, Int(x - spanX * 1.9)), right = min(columns - 2, Int(x + spanX * 1.9) + 1)
        let up = max(1, Int(y - spanY * 1.9)), down = min(rows - 2, Int(y + spanY * 1.9) + 1)
        guard left <= right, up <= down else { return }
        for row in up...down {
            for column in left...right {
                let dx = (Double(column) - x) / spanX, dy = (Double(row) - y) / spanY
                act(row * columns + column, dx * dx + dy * dy)
            }
        }
    }

    // MARK: Time

    func tick(_ seconds: Double) {
        guard rows > 2 else { return }
        let steps = max(1, Int((seconds * 120).rounded(.up)))
        for _ in 0..<steps { step(Float(seconds) / Float(steps)) }
        let fade = Float(exp(-seconds / 1.5)), spread = Float(min(0.2, seconds * 3.5)), columns = columns, rows = rows
        glow.withUnsafeMutableBufferPointer { glow in
            for row in 1..<rows - 1 {
                for index in row * columns + 1..<(row + 1) * columns - 1 {
                    let round = glow[index - 1] + glow[index + 1] + glow[index - columns] + glow[index + columns]
                    glow[index] = (glow[index] + (round * 0.25 - glow[index]) * spread) * fade
                }
            }
        }
    }

    private func step(_ dt: Float) {
        let columns = columns, rows = rows
        // What is as small as the columns themselves dies out first, so it stays smooth.
        let smooth: Float = 0.0014
        h.withUnsafeMutableBufferPointer { h in
            v.withUnsafeMutableBufferPointer { v in
                push.withUnsafeMutableBufferPointer { push in
                    open.withUnsafeBufferPointer { open in
                        calm.withUnsafeBufferPointer { calm in
                            for row in 1..<rows - 1 {
                                let x = speedX[row], y = speedY[row]
                                for i in row * columns + 1..<(row + 1) * columns - 1 {
                                    let here = h[i]
                                    let side = (h[i - 1] - here) * open[i - 1] + (h[i + 1] - here) * open[i + 1]
                                    let deep = (h[i - columns] - here) * open[i - columns] + (h[i + columns] - here) * open[i + columns]
                                    push[i] = (x * side + y * deep) * open[i]
                                }
                            }
                            for row in 1..<rows - 1 {
                                for i in row * columns + 1..<(row + 1) * columns - 1 {
                                    let next = (v[i] + push[i] * dt) * (1 - calm[i] * dt)
                                    v[i] = next
                                    let high = h[i] + next * dt + push[i] * smooth * dt
                                    h[i] = max(-16, min(16, high * (1 - 0.35 * dt)))
                                }
                            }
                        }
                    }
                }
                // The edges go with what is beside them.
                for row in 0..<rows {
                    h[row * columns] = h[row * columns + 1]
                    h[(row + 1) * columns - 1] = h[(row + 1) * columns - 2]
                }
                for column in 0..<columns {
                    h[column] = h[column + columns]
                    h[(rows - 1) * columns + column] = h[(rows - 2) * columns + column]
                }
            }
        }
    }

    // MARK: What floats on it

    /// How high the water is there, and how it slopes.
    func surface(at point: CGPoint) -> (height: Double, across: Double, down: Double) {
        guard rows > 3 else { return (0, 0, 0) }
        let x = min(Double(columns) - 3, max(1, point.x / cell)), y = min(Double(rows) - 3, max(1, (point.y - top) / cell))
        let i = Int(y) * columns + Int(x)
        let partX = Float(x - x.rounded(.down)), partY = Float(y - y.rounded(.down))
        let one = h[i] + (h[i + 1] - h[i]) * partX
        let two = h[i + columns] + (h[i + columns + 1] - h[i + columns]) * partX
        let across = (h[i + 2] - h[i - 1]) / Float(3 * cell), down = (h[i + 2 * columns] - h[i - columns]) / Float(3 * cell)
        return (Double(one + (two - one) * partY), Double(across), Double(down))
    }

    /// Height, light and the two slopes, for the picture.
    func write(to texels: UnsafeMutablePointer<SIMD4<Float16>>) {
        let columns = columns, rows = rows, half = Float(0.5 / cell)
        h.withUnsafeBufferPointer { h in
            glow.withUnsafeBufferPointer { glow in
                for row in 0..<rows {
                    let up = row > 0 ? columns : 0, down = row < rows - 1 ? columns : 0
                    for column in 0..<columns {
                        let i = row * columns + column
                        let left = column > 0 ? 1 : 0, right = column < columns - 1 ? 1 : 0
                        texels[i] = SIMD4(
                            Float16(h[i]), Float16(glow[i]), Float16((h[i + right] - h[i - left]) * half),
                            Float16((h[i + down] - h[i - up]) * half)
                        )
                    }
                }
            }
        }
    }
}
