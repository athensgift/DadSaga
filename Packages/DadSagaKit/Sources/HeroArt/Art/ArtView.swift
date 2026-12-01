import DesignSystem
import SwiftUI

/// Draws an `ArtNode` with the modifiers the dad's views used before it was a description (ADR-0093 §1). Every node
/// goes through one fixed chain, with identity values where the node has none, so the view's structure stays the same
/// from frame to frame and SwiftUI animates between poses:
/// content and frame → clip → opacity → effects → scale → rotation → offset.
struct ArtView: View {
    /// The effects one node may carry: the chain has that many slots.
    static let maximumEffects = 2

    let node: ArtNode

    init(node: ArtNode) {
        assert(node.effects.count <= Self.maximumEffects, "\(node.part) has more effects than ArtView draws")
        self.node = node
    }

    var body: some View {
        let scale = node.scale ?? ArtScale(x: 1, y: 1)
        let rotation = node.rotation ?? ArtRotation(degrees: 0)
        content
            .modifier(ArtClipModifier(clip: node.clip))
            .opacity(node.opacity)
            .modifier(ArtEffectModifier(effect: node.effects.first))
            .modifier(ArtEffectModifier(effect: node.effects.dropFirst().first))
            // About the pivot: the content moved so the pivot is at the centre, transformed, and moved back. Offsets
            // don't change a view's frame, so a group needs no frame of its own.
            .offset(x: -scale.pivot.x, y: -scale.pivot.y)
            .scaleEffect(x: scale.x, y: scale.y)
            .offset(x: scale.pivot.x, y: scale.pivot.y)
            .offset(x: -rotation.pivot.x, y: -rotation.pivot.y)
            .rotationEffect(.degrees(rotation.degrees))
            .offset(x: rotation.pivot.x, y: rotation.pivot.y)
            .offset(x: node.offset.x, y: node.offset.y)
    }

    @ViewBuilder private var content: some View {
        switch node.content {
        case let .shape(shape, size, paint):
            ArtShapeView(shape: shape, paint: paint)
                .frame(width: size.width, height: size.height)
        case let .symbol(name, pointSize, color):
            Image(systemName: name)
                .font(.system(size: pointSize))
                .foregroundStyle(color.color)
        case let .text(text, pointSize, color):
            Text(verbatim: text)
                .font(.system(size: pointSize, weight: .black, design: .rounded))
                .foregroundStyle(color.color)
        case .group(let children):
            ZStack {
                ForEach(children, id: \.part) { ArtView(node: $0) }
            }
        }
    }
}

/// One shape with its paint, filling the frame it is given.
private struct ArtShapeView: View {
    let shape: ArtShape
    let paint: ArtPaint

    var body: some View {
        switch shape {
        case .rectangle: insettable(Rectangle())
        case .roundedRectangle(let radius): insettable(RoundedRectangle(cornerRadius: radius))
        case let .unevenRoundedRectangle(topLeading, bottomLeading, bottomTrailing, topTrailing):
            insettable(UnevenRoundedRectangle(
                topLeadingRadius: topLeading, bottomLeadingRadius: bottomLeading,
                bottomTrailingRadius: bottomTrailing, topTrailingRadius: topTrailing
            ))
        case .capsule: insettable(Capsule())
        case .ellipse: insettable(Ellipse())
        case .circle: insettable(Circle())
        // The shapes that can't be inset. A strokeBorder is never asked of them; it would draw as a stroke.
        case .topHalfEllipse: painted(Ellipse().trim(from: 0.5, to: 1))
        case .bottomHalfEllipse: painted(Ellipse().trim(from: 0, to: 0.5))
        case .trapezoid(let topRatio): painted(HeroTrapezoid(topRatio: topRatio))
        case .shield: painted(HeroShieldShape())
        case .crestLetter: painted(HeroCrestLetter())
        // Its own case, not erased, so SwiftUI morphs the mouth between two openings.
        case .mouth(let openness): painted(HeroMouth(openness: openness))
        case .sparkle: painted(Sparkle())
        }
    }

    @ViewBuilder
    private func insettable(_ shape: some InsettableShape) -> some View {
        if case let .strokeBorder(color, stroke) = paint {
            shape.strokeBorder(color.color, style: stroke.style)
        } else {
            painted(shape)
        }
    }

    @ViewBuilder
    private func painted(_ shape: some Shape) -> some View {
        switch paint {
        case .fill(.color(let color)): shape.fill(color.color)
        case let .fill(.gradient(top, bottom)):
            shape.fill(LinearGradient(colors: [top.color, bottom.color], startPoint: .top, endPoint: .bottom))
        case let .stroke(color, stroke), let .strokeBorder(color, stroke): shape.stroke(color.color, style: stroke.style)
        }
    }
}

private struct ArtClipModifier: ViewModifier {
    let clip: ArtClip?

    func body(content: Content) -> some View {
        switch clip {
        case .none: content
        case let .rect(x, y, width, height):
            content.mask(alignment: .topLeading) {
                Rectangle().frame(width: width, height: height).offset(x: x, y: y)
            }
        case .shape(let shape): content.clipShape(clipShape(shape))
        }
    }
}

/// A clip shape, filling the leaf's frame. The drawing clips only to rectangles; the rest are here for completeness.
private func clipShape(_ shape: ArtShape) -> AnyShape { // swiftlint:disable:this cyclomatic_complexity
    switch shape {
    case .rectangle: AnyShape(Rectangle())
    case .roundedRectangle(let radius): AnyShape(RoundedRectangle(cornerRadius: radius))
    case let .unevenRoundedRectangle(topLeading, bottomLeading, bottomTrailing, topTrailing):
        AnyShape(UnevenRoundedRectangle(
            topLeadingRadius: topLeading, bottomLeadingRadius: bottomLeading,
            bottomTrailingRadius: bottomTrailing, topTrailingRadius: topTrailing
        ))
    case .capsule: AnyShape(Capsule())
    case .ellipse: AnyShape(Ellipse())
    case .circle: AnyShape(Circle())
    case .topHalfEllipse: AnyShape(Ellipse().trim(from: 0.5, to: 1))
    case .bottomHalfEllipse: AnyShape(Ellipse().trim(from: 0, to: 0.5))
    case .trapezoid(let topRatio): AnyShape(HeroTrapezoid(topRatio: topRatio))
    case .shield: AnyShape(HeroShieldShape())
    case .crestLetter: AnyShape(HeroCrestLetter())
    case .mouth(let openness): AnyShape(HeroMouth(openness: openness))
    case .sparkle: AnyShape(Sparkle())
    }
}

private struct ArtEffectModifier: ViewModifier {
    let effect: ArtEffect?

    func body(content: Content) -> some View {
        switch effect {
        case .none: content
        case let .outline(width, color):
            let ink = color.color
            content
                .compositingGroup()
                .shadow(color: ink, radius: 0, x: width, y: 0)
                .shadow(color: ink, radius: 0, x: -width, y: 0)
                .shadow(color: ink, radius: 0, x: 0, y: width)
                .shadow(color: ink, radius: 0, x: 0, y: -width)
        case let .glow(color, radius): content.shadow(color: color.color, radius: radius)
        }
    }
}

private extension ArtStroke {
    var style: StrokeStyle {
        StrokeStyle(lineWidth: width, lineCap: cap.lineCap, lineJoin: join.lineJoin, dash: dash.map { CGFloat($0) })
    }
}

private extension ArtStroke.Cap {
    var lineCap: CGLineCap {
        switch self {
        case .butt: .butt
        case .round: .round
        case .square: .square
        }
    }
}

private extension ArtStroke.Join {
    var lineJoin: CGLineJoin {
        switch self {
        case .miter: .miter
        case .round: .round
        case .bevel: .bevel
        }
    }
}

// MARK: - Colours

extension ArtColor {
    /// The colour in the current appearance. The resolved colours are made once, so a frame compares equal to the last.
    var color: Color {
        let base = switch ref {
        case .ink(let ink): ink.color
        case let .skin(skin, part): skin.color(part)
        case .hair(let hair): hair.color
        case .textSecondary: DSColor.textSecondary
        }
        return opacity == 1 ? base : base.opacity(opacity)
    }
}

extension HeroInk {
    private static let colors = Dictionary(uniqueKeysWithValues: allCases.map { ($0, Color($0.pair)) })

    var color: Color { Self.colors[self] ?? Color(pair) }
}
