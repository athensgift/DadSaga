import DesignSystem
import SwiftUI

extension GraphicsContext {
    func box(_ frame: CGRect, _ radius: Double, _ color: Color) {
        fill(Path(roundedRect: frame, cornerRadius: radius), with: .color(color))
    }

    func oval(_ x: Double, _ y: Double, _ width: Double, _ height: Double, _ color: Color) {
        fill(Path(ellipseIn: CGRect(x: x - width / 2, y: y - height / 2, width: width, height: height)), with: .color(color))
    }

    func line(_ points: [CGPoint], _ width: Double, _ color: Color) {
        let style = StrokeStyle(lineWidth: width, lineCap: .round, lineJoin: .round)
        stroke(Path { $0.addLines(points) }, with: .color(color), style: style)
    }

    func polygon(_ points: [CGPoint], _ color: Color) {
        let path = Path {
            $0.addLines(points)
            $0.closeSubpath()
        }
        fill(path, with: .color(color))
        stroke(path, with: .color(color), style: StrokeStyle(lineWidth: 3, lineJoin: .round))
    }

    // MARK: The toys, each with its light side to the right

    func toy(_ prop: Prop, turning: Double) {
        switch prop {
        case .bucket: bucket()
        case .stick: stick()
        case .box: musicBox(turning)
        case .ball: ball()
        case .teddy: break
        }
    }

    private func bucket() {
        // The handle, higher than it is wide.
        let arch = Path {
            $0.addArc(center: .zero, radius: 24, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
        }
        let place = CGAffineTransform(scaleX: 1, y: 1.28).concatenating(CGAffineTransform(translationX: 0, y: -42))
        stroke(arch.applying(place), with: .color(Color(rgb: 0xF2EEE4)), style: StrokeStyle(lineWidth: 3.6, lineCap: .round))
        let right = CGPoint(x: 25, y: -40), foot = CGPoint(x: 17, y: -1.5)
        polygon([CGPoint(x: -25, y: -40), right, foot, CGPoint(x: -17, y: -1.5)], Color(rgb: 0xE9A92C))
        polygon([CGPoint(x: -8, y: -40), right, foot, CGPoint(x: -5, y: -1.5)], Color(rgb: 0xFAC742))
        line([CGPoint(x: 18, y: -33), CGPoint(x: 13, y: -8)], 3, Color(rgb: 0xFFE69A))
        box(CGRect(x: -29, y: -46, width: 58, height: 8), 4, Color(rgb: 0xFFDB70))
    }

    private func stick() {
        box(CGRect(x: -29, y: -12, width: 58, height: 13), 6.5, Color(rgb: 0x74482C))
        box(CGRect(x: -28, y: -12, width: 56, height: 10), 5, Color(rgb: 0xB27B4B))
        line([CGPoint(x: -15, y: -8), CGPoint(x: -4, y: -7.5)], 1.5, Color(rgb: 0x74482C))
        line([CGPoint(x: 5, y: -5.5), CGPoint(x: 16, y: -6)], 1.5, Color(rgb: 0x74482C))
        oval(25, -7, 5, 8, Color(rgb: 0xE3B27C))
    }

    private func musicBox(_ turning: Double) {
        let axle = CGPoint(x: -33, y: -19), knob = CGPoint(x: axle.x - 12 * cos(turning), y: axle.y - 12 * sin(turning))
        line([CGPoint(x: -23, y: axle.y), axle, knob], 4, Color(rgb: 0xC9C3BC))
        box(CGRect(x: -25, y: -35, width: 51, height: 35), 6, Color(rgb: 0x9E4650))
        box(CGRect(x: -6, y: -35, width: 32, height: 35), 6, Color(rgb: 0xBD5859))
        box(CGRect(x: -27, y: -39, width: 55, height: 9), 4.5, Color(rgb: 0xDB7C6E))
        oval(1, -15, 20, 20, Color(rgb: 0xF2CC8C))
        // A note, drawn and not written.
        oval(-1.5, -11, 6, 4.5, Color(rgb: 0x3A2536))
        line([CGPoint(x: 1, y: -11.5), CGPoint(x: 1, y: -21), CGPoint(x: 5, y: -18)], 1.6, Color(rgb: 0x3A2536))
        oval(knob.x, knob.y, 13, 13, Color(rgb: 0xE0A633))
        oval(knob.x + 1.5, knob.y - 1.5, 8, 8, Color(rgb: 0xFFDB70))
    }

    private func ball() {
        let whole = Path(ellipseIn: CGRect(x: -22, y: -44, width: 44, height: 44))
        fill(whole, with: .color(Color(rgb: 0xD9574F)))
        var inside = self
        inside.clip(to: whole)
        inside.fill(Path(ellipseIn: CGRect(x: -12, y: -50, width: 24, height: 56)), with: .color(Color(rgb: 0xF6E7CE)))
        inside.fill(Path(ellipseIn: CGRect(x: 14, y: -50, width: 30, height: 56)), with: .color(Color(rgb: 0x4D90A8)))
        inside.fill(Path(ellipseIn: CGRect(x: -44, y: -50, width: 30, height: 56)), with: .color(Color(rgb: 0x3E7690)))
        oval(0, -42, 9, 5, Color(rgb: 0xFFDB70))
        oval(10, -33, 8, 6, .white.opacity(0.5))
    }
}
