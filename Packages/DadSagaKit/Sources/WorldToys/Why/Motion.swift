import CoreGraphics

/// A value that gets to its target as a thing with weight does.
struct Spring: Equatable {
    var value: Double
    var speed = 0.0

    init(_ value: Double) { self.value = value }

    /// `pace` in turns a second; a `damping` under 1 swings about its target.
    mutating func step(to target: Double, _ pace: Double, _ damping: Double, _ dt: Double) {
        let turn = 2 * Double.pi * pace, parts = max(2, (dt * 240).rounded(.up)), part = dt / parts
        for _ in 0..<Int(parts) {
            speed += ((target - value) * turn * turn - 2 * damping * turn * speed) * part
            value += speed * part
        }
    }
}

struct PointSpring: Equatable {
    var x: Spring, y: Spring

    init(_ point: CGPoint) {
        x = Spring(point.x)
        y = Spring(point.y)
    }

    var point: CGPoint { CGPoint(x: x.value, y: y.value) }

    mutating func step(to target: CGPoint, _ pace: Double, _ damping: Double, _ dt: Double) {
        x.step(to: target.x, pace, damping, dt)
        y.step(to: target.y, pace, damping, dt)
    }
}

func mix(_ from: Double, _ to: Double, _ part: Double) -> Double { from + (to - from) * part }

func mix(_ from: CGPoint, _ to: CGPoint, _ part: Double) -> CGPoint {
    CGPoint(x: mix(from.x, to.x, part), y: mix(from.y, to.y, part))
}

func far(_ one: CGPoint, _ other: CGPoint) -> Double { hypot(one.x - other.x, one.y - other.y) }

/// 0 before `start`, 1 after `end`, slow at both.
func ease(_ value: Double, _ start: Double, _ end: Double) -> Double {
    let part = min(1, max(0, (value - start) / (end - start)))
    return part * part * (3 - 2 * part)
}

/// The same, going a little past 1 before it rests there.
func pop(_ value: Double, _ start: Double, _ end: Double) -> Double {
    let part = min(1, max(0, (value - start) / (end - start))) - 1
    return 1 + 2.4 * part * part * part + 1.4 * part * part
}

/// How much of the way to a goal is covered in `dt`, whatever the frame rate.
func share(_ rate: Double, _ dt: Double) -> Double { 1 - exp(-rate * dt) }

extension BinaryFloatingPoint {
    func held(_ low: Self, _ high: Self) -> Self { min(max(self, low), high) }
}

/// A picture that comes out the same every time.
func scatter(_ index: Int, _ seed: Double = 0) -> Double {
    let value = sin(Double(index) * 127.1 + seed * 311.7) * 43758.5453
    return value - value.rounded(.down)
}
