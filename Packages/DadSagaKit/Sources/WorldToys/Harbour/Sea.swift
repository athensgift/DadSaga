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

    /// How a point of the water stands, and how it slopes there.
    struct Surface { var height = 0.0, across = 0.0, down = 0.0 }

    private var high: [Float] = [], speed: [Float] = [], push: [Float] = [], glow: [Float] = []
    /// 0 where the pier stands: the waves come back from it.
    private var open: [Float] = []
    private var calm: [Float] = []
    private var speedX: [Float] = [], speedY: [Float] = []

    /// Points a second, close by.
    private static let pace = 250.0
    /// No wave is higher, or deeper.
    static let most: Float = 16
    /// How much flatter a ring is than it is wide.
    static let flat = 0.56

    func fill(_ size: CGSize, from top: Double, isPier: (CGPoint) -> Bool) {
        self.size = size
        self.top = top
        let deep = max(1, size.height - top)
        cell = max(4.5, (size.width * deep / 9500).squareRoot())
        columns = Int(size.width / cell) + 2
        rows = Int(deep / cell) + 2
        let count = columns * rows
        high = .init(repeating: 0, count: count)
        speed = high
        push = high
        glow = high
        open = high
        calm = high
        speedX = .init(repeating: 0, count: rows)
        speedY = speedX
        for row in 0..<rows {
            let near = nearness(at: top + Double(row) * cell)
            speedX[row] = Float(pow(Self.pace * near / cell, 2))
            speedY[row] = Float(pow(Self.pace * near * (0.3 + 0.3 * near) / cell, 2))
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
            high[index] += Float(lift) * part
            speed[index] += Float(kick) * part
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
                let farX = Double(column) * cell - point.x, farY = (top + Double(row) * cell - point.y) / Self.flat
                let along = farX * way.dx + farY * way.dy, across = farY * way.dx - farX * way.dy
                guard abs(along) < wide * 3, abs(across) < length * 2 else { continue }
                let rise = height * exp(-along * along / (wide * wide) - across * across / (length * length))
                let index = row * columns + column
                high[index] += Float(rise)
                speed[index] += Float(2 * along / (wide * wide) * rise * Self.pace * near)
            }
        }
    }

    private func each(round point: CGPoint, radius: Double, _ act: (Int, Double) -> Void) {
        guard rows > 2, point.y > top - 8 else { return }
        let wide = max(cell * 1.5, radius * nearness(at: point.y)), high = max(cell * 1.2, wide * Self.flat)
        let x = point.x / cell, y = (point.y - top) / cell
        let spanX = wide / cell, spanY = high / cell
        let left = max(1, Int(x - spanX * 1.9)), right = min(columns - 2, Int(x + spanX * 1.9) + 1)
        let first = max(1, Int(y - spanY * 1.9)), last = min(rows - 2, Int(y + spanY * 1.9) + 1)
        guard left <= right, first <= last else { return }
        for row in first...last {
            for column in left...right {
                let farX = (Double(column) - x) / spanX, farY = (Double(row) - y) / spanY
                act(row * columns + column, farX * farX + farY * farY)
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

    private func step(_ seconds: Float) {
        pushEachOther()
        // What is as small as the columns themselves dies out first, so it stays smooth.
        let smooth: Float = 0.0014, columns = columns, rows = rows
        high.withUnsafeMutableBufferPointer { high in
            speed.withUnsafeMutableBufferPointer { speed in
                push.withUnsafeBufferPointer { push in
                    calm.withUnsafeBufferPointer { calm in
                        for row in 1..<rows - 1 {
                            for index in row * columns + 1..<(row + 1) * columns - 1 {
                                let next = (speed[index] + push[index] * seconds) * (1 - calm[index] * seconds)
                                speed[index] = next
                                let rise = high[index] + next * seconds + push[index] * smooth * seconds
                                high[index] = max(-Self.most, min(Self.most, rise * (1 - 0.35 * seconds)))
                            }
                        }
                    }
                }
            }
            // The edges go with what is beside them.
            for row in 0..<rows {
                high[row * columns] = high[row * columns + 1]
                high[(row + 1) * columns - 1] = high[(row + 1) * columns - 2]
            }
            for column in 0..<columns {
                high[column] = high[column + columns]
                high[(rows - 1) * columns + column] = high[(rows - 2) * columns + column]
            }
        }
    }

    /// How hard the four beside it push each column, but for those under the pier.
    private func pushEachOther() {
        let columns = columns, rows = rows
        high.withUnsafeBufferPointer { high in
            push.withUnsafeMutableBufferPointer { push in
                open.withUnsafeBufferPointer { open in
                    for row in 1..<rows - 1 {
                        let x = speedX[row], y = speedY[row]
                        for index in row * columns + 1..<(row + 1) * columns - 1 {
                            let here = high[index], above = index - columns, below = index + columns
                            let side = (high[index - 1] - here) * open[index - 1] + (high[index + 1] - here) * open[index + 1]
                            let deep = (high[above] - here) * open[above] + (high[below] - here) * open[below]
                            push[index] = (x * side + y * deep) * open[index]
                        }
                    }
                }
            }
        }
    }

    // MARK: What floats on it

    func surface(at point: CGPoint) -> Surface {
        guard rows > 3 else { return Surface() }
        let x = min(Double(columns) - 3, max(1, point.x / cell)), y = min(Double(rows) - 3, max(1, (point.y - top) / cell))
        let index = Int(y) * columns + Int(x), below = index + columns
        let partX = Float(x - x.rounded(.down)), partY = Float(y - y.rounded(.down))
        let one = high[index] + (high[index + 1] - high[index]) * partX
        let two = high[below] + (high[below + 1] - high[below]) * partX
        let across = (high[index + 2] - high[index - 1]) / Float(3 * cell)
        let down = (high[index + 2 * columns] - high[index - columns]) / Float(3 * cell)
        return Surface(height: Double(one + (two - one) * partY), across: Double(across), down: Double(down))
    }

    /// Height, light and the two slopes, for the picture.
    func write(to texels: UnsafeMutablePointer<SIMD4<Float16>>) {
        let columns = columns, rows = rows, half = Float(0.5 / cell)
        high.withUnsafeBufferPointer { high in
            glow.withUnsafeBufferPointer { glow in
                for row in 0..<rows {
                    let above = row > 0 ? columns : 0, below = row < rows - 1 ? columns : 0
                    for column in 0..<columns {
                        let index = row * columns + column
                        let left = column > 0 ? 1 : 0, right = column < columns - 1 ? 1 : 0
                        texels[index] = SIMD4(
                            Float16(high[index]), Float16(glow[index]),
                            Float16((high[index + right] - high[index - left]) * half),
                            Float16((high[index + below] - high[index - above]) * half)
                        )
                    }
                }
            }
        }
    }
}
