import DesignSystem
import SwiftUI

/// Paints an `ArtNode` into a canvas, as `ArtView` draws it: many figures in one drawing, between the grass's rows.
extension GraphicsContext {
    func paint(_ node: ArtNode, opacity: Double = 1) {
        let context = placed(node, opacity)
        switch node.content {
        case .group(let children):
            if node.effects.isEmpty {
                for child in children { context.paint(child) }
            } else {
                context.drawLayer { layer in for child in children { layer.paint(child) } }
            }
        case let .shape(shape, size, paint):
            let frame = CGRect(x: -size.width / 2, y: -size.height / 2, width: size.width, height: size.height)
            context.clipped(node.clip, in: frame).paint(shape, in: frame, paint)
        case let .symbol(name, pointSize, color):
            context.draw(Text(Image(systemName: name)).font(.system(size: pointSize)).foregroundStyle(color.color), at: .zero)
        case let .text(text, pointSize, color):
            context.draw(Text(verbatim: text).font(.system(size: pointSize, weight: .black, design: .rounded))
                .foregroundStyle(color.color), at: .zero)
        }
    }

    /// Where the node is, turned and scaled as it is, with its effects.
    private func placed(_ node: ArtNode, _ opacity: Double) -> GraphicsContext {
        var context = self
        context.opacity *= node.opacity * opacity
        context.translateBy(x: node.offset.x, y: node.offset.y)
        if let turn = node.rotation {
            context.translateBy(x: turn.pivot.x, y: turn.pivot.y)
            context.rotate(by: .degrees(turn.degrees))
            context.translateBy(x: -turn.pivot.x, y: -turn.pivot.y)
        }
        if let scale = node.scale {
            context.translateBy(x: scale.pivot.x, y: scale.pivot.y)
            context.scaleBy(x: scale.x, y: scale.y)
            context.translateBy(x: -scale.pivot.x, y: -scale.pivot.y)
        }
        for case let .outline(width, color) in node.effects {
            context.addFilter(.shadow(color: color.color, radius: 0.4, x: 0, y: width * 0.5))
        }
        return context
    }

    private func clipped(_ clip: ArtClip?, in frame: CGRect) -> GraphicsContext {
        var context = self
        switch clip {
        case .none: break
        case let .rect(x, y, width, height):
            context.clip(to: Path(CGRect(x: frame.minX + x, y: frame.minY + y, width: width, height: height)))
        case .shape(let shape): context.clip(to: shape.path(in: frame))
        }
        return context
    }

    private func paint(_ shape: ArtShape, in frame: CGRect, _ paint: ArtPaint) {
        switch paint {
        case .fill(.color(let color)): fill(shape.path(in: frame), with: .color(color.color))
        case let .fill(.gradient(top, bottom)):
            fill(shape.path(in: frame), with: .linearGradient(
                Gradient(colors: [top.color, bottom.color]), startPoint: CGPoint(x: 0, y: frame.minY),
                endPoint: CGPoint(x: 0, y: frame.maxY)
            ))
        case let .stroke(color, stroke): self.stroke(shape.path(in: frame), with: .color(color.color), style: stroke.canvasStyle)
        case let .strokeBorder(color, stroke):
            let inner = shape.path(in: frame.insetBy(dx: stroke.width / 2, dy: stroke.width / 2))
            self.stroke(inner, with: .color(color.color), style: stroke.canvasStyle)
        }
    }

    // MARK: The little pieces the meadow is made of

    func oval(_ x: Double, _ y: Double, _ width: Double, _ height: Double, _ color: Color, turn: Double = 0) {
        let rect = CGRect(x: -width / 2, y: -height / 2, width: width, height: height)
        let place = CGAffineTransform(translationX: x, y: y).rotated(by: turn)
        fill(Path(ellipseIn: rect).applying(place), with: .color(color))
    }

    /// A round line through `points`; three are a curve, the middle one its bend.
    func line(_ points: [CGPoint], _ width: Double, _ color: Color) {
        guard let first = points.first, let last = points.last else { return }
        var path = Path()
        path.move(to: first)
        if points.count == 3 { path.addQuadCurve(to: last, control: points[1]) } else { path.addLine(to: last) }
        stroke(path, with: .color(color), style: StrokeStyle(lineWidth: width, lineCap: .round, lineJoin: .round))
    }
}

private extension ArtStroke {
    var canvasStyle: StrokeStyle {
        StrokeStyle(
            lineWidth: width, lineCap: cap == .round ? .round : cap == .square ? .square : .butt,
            lineJoin: join == .round ? .round : join == .bevel ? .bevel : .miter, dash: dash.map { CGFloat($0) }
        )
    }
}

private extension ArtShape {
    func path(in frame: CGRect) -> Path { // swiftlint:disable:this cyclomatic_complexity
        switch self {
        case .rectangle: Path(frame)
        case .roundedRectangle(let radius): RoundedRectangle(cornerRadius: radius).path(in: frame)
        case let .unevenRoundedRectangle(topLeading, bottomLeading, bottomTrailing, topTrailing):
            UnevenRoundedRectangle(
                topLeadingRadius: topLeading, bottomLeadingRadius: bottomLeading, bottomTrailingRadius: bottomTrailing,
                topTrailingRadius: topTrailing
            ).path(in: frame)
        case .capsule: Capsule().path(in: frame)
        case .ellipse: Path(ellipseIn: frame)
        case .circle: Circle().path(in: frame)
        case let .ellipseArc(start, end): Ellipse().trim(from: start, to: end).path(in: frame)
        case .trapezoid(let topRatio): HeroTrapezoid(topRatio: topRatio).path(in: frame)
        case .shield: HeroShieldShape().path(in: frame)
        case .crestLetter: HeroCrestLetter().path(in: frame)
        case .mouth(let openness): HeroMouth(openness: openness).path(in: frame)
        case .sparkle: Sparkle().path(in: frame)
        }
    }
}
