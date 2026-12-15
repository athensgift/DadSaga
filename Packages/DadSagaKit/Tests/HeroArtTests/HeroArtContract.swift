import ContractTestSupport
@testable import DesignSystem
@testable import HeroArt
import SwiftUI

// The hero art's goldens as `contract/README.md`'s "Hero art" section writes them (ADR-0093 §4): a node is one object
// of short text fields, numbers as Swift's shortest decimal text, colours by reference.

/// One node. A missing field is the identity, or nothing.
struct NodeRecord: Encodable, Equatable {
    var part: String
    var size: String?
    var offset: String?
    var rotation: String?
    var scale: String?
    var shape: String?
    var fill: String?
    var stroke: String?
    var strokeBorder: String?
    var clip: String?
    var opacity: String?
    var effects: [String]?
    var symbol: String?
    var text: String?
    var children: [NodeRecord]?

    init(_ node: ArtNode) throws {
        part = node.part
        if node.offset.x != 0 || node.offset.y != 0 { offset = try HeroArtText.numbers(node.offset.x, node.offset.y) }
        if let rotation = node.rotation, rotation.degrees != 0 {
            self.rotation = try HeroArtText.numbers(rotation.degrees, rotation.pivot.x, rotation.pivot.y)
        }
        if let scale = node.scale, scale.x != 1 || scale.y != 1 {
            self.scale = try HeroArtText.numbers(scale.x, scale.y, scale.pivot.x, scale.pivot.y)
        }
        if node.opacity != 1 { opacity = try ContractValues.decimalText(node.opacity) }
        if let clip = node.clip { self.clip = try HeroArtText.clip(clip) }
        if !node.effects.isEmpty { effects = try node.effects.map(HeroArtText.effect) }
        try record(node.content)
    }

    private mutating func record(_ content: ArtNode.Content) throws {
        switch content {
        case let .shape(shape, size, paint):
            self.size = try HeroArtText.numbers(size.width, size.height)
            self.shape = try HeroArtText.shape(shape)
            switch paint {
            case .fill(let fill): self.fill = try HeroArtText.fill(fill)
            case let .stroke(color, stroke): self.stroke = try HeroArtText.stroke(color, stroke)
            case let .strokeBorder(color, stroke): strokeBorder = try HeroArtText.stroke(color, stroke)
            }
        case let .symbol(name, pointSize, color):
            symbol = try "\(name) \(ContractValues.decimalText(pointSize)) \(HeroArtText.color(color))"
        case let .text(text, pointSize, color):
            self.text = try "\(text) \(ContractValues.decimalText(pointSize)) \(HeroArtText.color(color))"
        case .group(let nodes):
            children = try nodes.map(NodeRecord.init)
        }
    }
}

/// The small grammars of a node's fields.
enum HeroArtText {
    static func numbers(_ values: Double...) throws -> String {
        try values.map(ContractValues.decimalText).joined(separator: " ")
    }

    /// `ink.<token>`, `skin.<tone>.base|shade`, `hair.<colour>`, `clothes.<stage>.base|shade` or `text.secondary`,
    /// with `@<opacity>` unless 1.
    static func color(_ color: ArtColor) throws -> String {
        let name = switch color.ref {
        case .ink(let ink): "ink.\(ink.rawValue)"
        case let .skin(skin, part): "skin.\(skin).\(part.rawValue)"
        case .hair(let hair): "hair.\(hair)"
        case let .clothes(stage, part): "clothes.\(stage).\(part.rawValue)"
        case .textSecondary: "text.secondary"
        }
        return color.opacity == 1 ? name : try "\(name)@\(ContractValues.decimalText(color.opacity))"
    }

    // One case per shape.
    // swiftlint:disable:next cyclomatic_complexity
    static func shape(_ shape: ArtShape) throws -> String {
        switch shape {
        case .rectangle: "rectangle"
        case .roundedRectangle(let radius): try "roundedRectangle \(numbers(radius))"
        case let .unevenRoundedRectangle(topLeading, bottomLeading, bottomTrailing, topTrailing):
            try "unevenRoundedRectangle \(numbers(topLeading, bottomLeading, bottomTrailing, topTrailing))"
        case .capsule: "capsule"
        case .ellipse: "ellipse"
        case .circle: "circle"
        case let .ellipseArc(start, end): try "ellipseArc \(numbers(start, end))"
        case .trapezoid(let topRatio): try "trapezoid \(numbers(topRatio))"
        case .shield: "shield"
        case .crestLetter: "crestLetter"
        case .mouth(let openness): try "mouth \(numbers(openness))"
        case .sparkle: "sparkle"
        }
    }

    /// One colour, or a gradient's top and bottom colours.
    static func fill(_ fill: ArtFill) throws -> String {
        switch fill {
        case .color(let color): try self.color(color)
        case let .gradient(top, bottom): try "\(color(top)) \(color(bottom))"
        }
    }

    /// `<colour> <width>`, then the cap and the join unless both are the defaults (butt, miter), then `dash` and its
    /// lengths if any.
    static func stroke(_ color: ArtColor, _ stroke: ArtStroke) throws -> String {
        var text = try "\(self.color(color)) \(numbers(stroke.width))"
        if stroke.cap != .butt || stroke.join != .miter { text += " \(stroke.cap.rawValue) \(stroke.join.rawValue)" }
        if !stroke.dash.isEmpty { text += try " dash " + stroke.dash.map(ContractValues.decimalText).joined(separator: " ") }
        return text
    }

    static func clip(_ clip: ArtClip) throws -> String {
        switch clip {
        case let .rect(x, y, width, height): try "rect \(numbers(x, y, width, height))"
        case .shape(let shape): try self.shape(shape)
        }
    }

    static func effect(_ effect: ArtEffect) throws -> String {
        switch effect {
        case let .outline(width, color): try "outline \(numbers(width)) \(self.color(color))"
        case let .glow(color, radius): try "glow \(self.color(color)) \(numbers(radius))"
        }
    }
}

// MARK: - dad.json

struct DadContract: Encodable {
    struct Metrics: Encodable {
        let canvas: String
        let groundInset: String
    }

    struct Features: Encodable {
        let hair: String
        let hairColor: String
        let beard: String
        let glasses: String
    }

    struct Pose: Encodable {
        let bob, breath, eyeScale, look, sway, glow, pump: String

        init(_ pose: HeroPose) throws {
            bob = try ContractValues.decimalText(pose.bob)
            breath = try ContractValues.decimalText(pose.breath)
            eyeScale = try ContractValues.decimalText(pose.eyeScale)
            look = try ContractValues.decimalText(pose.look)
            sway = try ContractValues.decimalText(pose.sway)
            glow = try ContractValues.decimalText(pose.glow)
            pump = try ContractValues.decimalText(pose.pump)
        }
    }

    struct Inputs: Encodable {
        let style: String
        let skin: String
        let features: Features
        let items: [String]
        let medals: Int
        let pose: Pose
        let isCheering: Bool
    }

    struct Figure: Encodable {
        let name: String
        let inputs: Inputs
        let figure: NodeRecord
    }

    let metrics: Metrics
    let figures: [Figure]

    init(_ cases: [HeroArtCases.Figure]) throws {
        let canvas = HeroFigureArt.canvas
        metrics = try Metrics(
            canvas: HeroArtText.numbers(canvas.width, canvas.height),
            groundInset: HeroArtText.numbers(HeroFigureArt.groundInset)
        )
        figures = try cases.map { figure in
            let features = figure.features
            return try Figure(
                name: figure.name,
                inputs: Inputs(
                    style: "\(figure.style)", skin: "\(figure.skin)",
                    features: Features(hair: "\(features.hair)", hairColor: "\(features.hairColor)",
                                       beard: "\(features.beard)", glasses: "\(features.glasses)"),
                    items: figure.items.map { "\($0)" }, medals: figure.medals, pose: Pose(figure.pose),
                    isCheering: figure.isCheering
                ),
                figure: NodeRecord(figure.node)
            )
        }
    }
}

// MARK: - children.json

struct ChildrenContract: Encodable {
    struct Inputs: Encodable {
        let stage: String
        let gender: String
        let skin: String
        let traits: [String]
        /// Only when something is chosen, and in it only what is.
        let features: Features?
        let pose: DadContract.Pose
        let isCheering: Bool
    }

    struct Features: Encodable {
        let hair: String?
        let hairColor: String?
        let accessory: String?
        let glasses: String?

        init?(_ features: ChildFeatures) {
            guard features != .standard else { return nil }
            hair = features.hair.map { "\($0)" }
            hairColor = features.hairColor.map { "\($0)" }
            accessory = features.accessory.map { "\($0)" }
            glasses = features.glasses.map { "\($0)" }
        }
    }

    struct Figure: Encodable {
        let name: String
        let inputs: Inputs
        let figure: NodeRecord
    }

    let metrics: DadContract.Metrics
    let figures: [Figure]

    init(_ cases: [HeroArtCases.Child]) throws {
        let canvas = ChildFigureArt.canvas
        metrics = try DadContract.Metrics(
            canvas: HeroArtText.numbers(canvas.width, canvas.height),
            groundInset: HeroArtText.numbers(ChildFigureArt.groundInset)
        )
        figures = try cases.map { child in
            try Figure(
                name: child.name,
                inputs: Inputs(
                    stage: "\(child.stage)", gender: "\(child.gender)", skin: "\(child.skin)", traits: child.traits,
                    features: Features(child.features), pose: DadContract.Pose(child.pose), isCheering: child.isCheering
                ),
                figure: NodeRecord(child.node)
            )
        }
    }
}

// MARK: - items.json

/// The wardrobe's icons (`HeroItemArt.icon`), each item on the 24 x 24 canvas (ADR-0108 §6).
struct ItemsContract: Encodable {
    struct Metrics: Encodable {
        let canvas: String
    }

    struct Item: Encodable {
        let name: String
        let icon: NodeRecord
    }

    let metrics: Metrics
    let items: [Item]

    init(_ items: [HeroItem]) throws {
        let canvas = HeroItemArt.canvas
        metrics = try Metrics(canvas: HeroArtText.numbers(canvas.width, canvas.height))
        self.items = try items.map { try Item(name: "\($0)", icon: NodeRecord(HeroItemArt.icon($0))) }
    }
}

// MARK: - shapes.json

struct ShapesContract: Encodable {
    struct Shape: Encodable {
        let shape: String
        let rect: String
        let path: [String]
    }

    let shapes: [Shape]

    init(_ cases: [(shape: ArtShape, rect: ShapeRect)]) throws {
        shapes = try cases.map { shape, rect in
            guard let elements = HeroShapePaths.elements(of: shape, in: rect) else {
                throw ContractValueError(text: try HeroArtText.shape(shape))
            }
            return try Shape(
                shape: HeroArtText.shape(shape),
                rect: HeroArtText.numbers(rect.x, rect.y, rect.width, rect.height),
                path: elements.map(Self.text)
            )
        }
    }

    /// `move x y`, `line x y`, `quad <to> <control>`, `cubic <to> <control 1> <control 2>`, `close`: the `Double`
    /// elements, before `Path` rounds them to `Float`.
    static func text(_ element: ShapePathElement) throws -> String {
        switch element {
        case .move(let point): try "move \(HeroArtText.numbers(point.x, point.y))"
        case .line(let point): try "line \(HeroArtText.numbers(point.x, point.y))"
        case let .quad(end, control): try "quad \(HeroArtText.numbers(end.x, end.y, control.x, control.y))"
        case let .cubic(end, control1, control2):
            try "cubic \(HeroArtText.numbers(end.x, end.y, control1.x, control1.y, control2.x, control2.y))"
        case .close: "close"
        }
    }
}

// MARK: - palette.json

struct PaletteContract: Encodable {
    struct Pair: Encodable {
        let light: String
        let dark: String

        init(_ pair: ColorPair) throws {
            light = try ContractValues.colorText(pair.light)
            dark = try ContractValues.colorText(pair.dark)
        }
    }

    struct Skin: Encodable {
        let base: Pair
        let shade: Pair
    }

    let skin: [String: Skin]
    let hair: [String: Pair]
    let naturalHair: [String: String]
    let styleTint: [String: String]
    /// The children's clothes by age stage.
    let clothes: [String: Skin]

    init() throws {
        skin = try Dictionary(uniqueKeysWithValues: AvatarSkin.allCases.map { tone in
            try ("\(tone)", Skin(base: Pair(tone.basePair), shade: Pair(tone.shadePair)))
        })
        hair = try Dictionary(uniqueKeysWithValues: HairTone.allCases.map { try ("\($0)", Pair($0.pair)) })
        naturalHair = Dictionary(uniqueKeysWithValues: AvatarSkin.allCases.map { ("\($0)", "\($0.naturalHair)") })
        styleTint = Dictionary(uniqueKeysWithValues: HeroAvatar.Style.allCases.map { ("\($0)", $0.tintInk.rawValue) })
        clothes = try Dictionary(uniqueKeysWithValues: ChildAvatar.Stage.allCases.map { stage in
            try ("\(stage)", Skin(base: Pair(stage.clothesPair(.base)), shade: Pair(stage.clothesPair(.shade))))
        })
    }
}
