import CoreGraphics

enum Prop: Int, CaseIterable {
    case bucket, teddy, stick, box, ball

    /// Who can carry another comes before whom it carries.
    static let carriersFirst: [Self] = [.ball, .stick, .bucket, .box, .teddy]
}

/// The measures of the child's room: 678 high from the foot of the picture, as wide as the screen is for that height. A
/// taller screen has more wall above 0.
struct Room: Equatable {
    static let height = 678.0, narrowest = 466.0
    /// Where the wall ends, and how far back and to the front the light's part of the floor goes.
    static let wall = 400.0, back = 440.0, front = 574.0
    /// The two rows' border: nearer to us than this is the rug, where no light falls.
    static let rug = 612.0, home = 656.0

    let width: Double, scale: Double, top: Double

    init(_ size: CGSize) {
        scale = max(0.01, min(size.width / Self.narrowest, size.height / Self.height))
        width = size.width / scale
        top = Self.height - size.height / scale
    }

    func place(_ point: CGPoint) -> CGPoint { CGPoint(x: point.x / scale, y: top + point.y / scale) }

    private var more: Double { max(0, width - Self.narrowest) }
    /// Where the bed ends, and the child's seat in it.
    var bed: Double { 150 + more * 0.16 }
    var seat: CGPoint { CGPoint(x: bed - 88 - more * 0.04, y: 502) }
    /// The middle of the owl.
    var owl: CGPoint { CGPoint(x: width - 44 - more * 0.12, y: 508) }
    /// The middle of the light on the wall.
    var pool: CGPoint { CGPoint(x: width * 0.5, y: 205 + top * 0.3) }

    func homes(_ prop: Prop) -> CGPoint {
        let half = Self.narrowest / 2 + more * 0.22 - 50
        return CGPoint(x: width / 2 + half * (Double(prop.rawValue) - 2) / 2, y: Self.home)
    }

    static func half(_ prop: Prop) -> Double {
        switch prop {
        case .bucket: 28
        case .teddy: 27
        case .stick: 30
        case .box: 33
        case .ball: 23
        }
    }

    /// How high it stands, to hide what is behind it.
    static func tall(_ prop: Prop) -> Double {
        switch prop {
        case .bucket: 56
        case .teddy: 66
        case .stick: 22
        case .box: 42
        case .ball: 46
        }
    }

    func clamped(_ prop: Prop, _ place: CGPoint) -> CGPoint {
        CGPoint(x: place.x.held(farthest(prop), nearest(prop)), y: place.y.held(Self.back, Self.front))
    }

    /// Nothing is ever on the light, over it or against it, at any height, and cloth stays farther off.
    func nearest(_ prop: Prop) -> Double { owl.x - 30 - Self.half(prop) - (prop == .teddy ? 30 : 10) }

    func farthest(_ prop: Prop) -> Double { bed + Self.half(prop) + 2 }

    /// Where a thing can be with its foot this high on the picture.
    func reach(_ prop: Prop, _ y: Double) -> ClosedRange<Double> {
        let half = Self.half(prop)
        // Round the bed and the light on the rug's side; over the child's head in front of the wall.
        let free = max(ease(y, Self.front + 24, Self.rug + 12), 1 - ease(y, 300, 390))
        let low = mix(farthest(prop), half + 4, free)
        let high = mix(nearest(prop), width - half - 4, ease(y, Self.rug + 4, Self.rug + 32))
        return low...max(low, high)
    }

    /// How far to the light's side a thing can be with its foot drawn this high, so that it never passes in front of it.
    func under(_ prop: Prop, _ foot: Double) -> Double {
        let clear = foot - Self.tall(prop) - (owl.y + 33)
        return mix(nearest(prop), width, ease(clear, 0, 10))
    }

    /// How near to the light something stands, 0 to 1.
    func nearness(_ prop: Prop, _ place: CGPoint) -> Double {
        let across = ((nearest(prop) - place.x) / (nearest(prop) - farthest(prop))).held(0, 1.2)
        let down = ((Self.front - place.y) / (Self.front - Self.back)).held(0, 1)
        return (1 - (0.5 * across * across + 0.5 * down * down).squareRoot()).held(0, 1)
    }

    /// The foot of its shadow on the wall, and how large that is.
    func shadow(_ prop: Prop, _ place: CGPoint, lift: Double) -> (foot: CGPoint, size: Double) {
        let near = nearness(prop, place)
        let part = (place.x - farthest(prop)) / (nearest(prop) - farthest(prop))
        // Away from the light as it grows.
        return (CGPoint(x: mix(92, width - 86, part) - 46 * near, y: Self.wall + 3 - lift * 0.85), 1.2 + 1.55 * near)
    }
}
