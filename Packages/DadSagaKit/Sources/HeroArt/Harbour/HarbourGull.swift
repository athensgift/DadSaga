import DesignSystem
import SwiftUI

/// The gull that watches the rehearsal and keeps whatever it likes. Its place is the middle of its feet. It faces left,
/// towards the dad.
struct HarbourGull: View {
    enum Activity: CaseIterable {
        case watching, singing, asleep
    }

    let activity: Activity
    /// It sits in the padded nest that came out of the cot.
    var hasNest = false
    /// -1 to 1: where it is in the song, or in a breath.
    var beat = 0.0

    private var isSinging: Bool { activity == .singing }
    private var isAsleep: Bool { activity == .asleep }
    /// How far it sinks into the nest, or onto its feet to sleep.
    private var sunk: CGFloat { hasNest ? 3 : isAsleep ? 8 : 0 }

    var body: some View {
        ZStack {
            if hasNest { HarbourNest(isBack: true).offset(y: -7) }
            if !hasNest { legs }
            ZStack {
                tail
                HarbourGullBody().fill(LinearGradient(
                    colors: [HarbourPalette.feather, HarbourPalette.featherShade], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 46, height: 29).offset(y: -25)
                wing
                head
            }
            .offset(y: sunk + (isAsleep ? beat * 0.6 : 0))
            if hasNest { HarbourNest(isBack: false).offset(y: -7) }
        }
    }

    private var legs: some View {
        ForEach([-3.0, 6], id: \.self) { place in
            Capsule().fill(HarbourPalette.leg).frame(width: 2.4, height: 14).offset(x: place, y: -7)
            Capsule().fill(HarbourPalette.leg).frame(width: 10, height: 3).offset(x: place - 2.5, y: -0.5)
        }
    }

    private var tail: some View {
        ForEach([-9.0, 4], id: \.self) { turn in
            Capsule().fill(HarbourPalette.wingTip).frame(width: 22, height: 6).rotationEffect(.degrees(turn), anchor: .leading)
                .offset(x: 26, y: -28)
        }
    }

    /// Folded; it keeps time with it.
    private var wing: some View {
        ZStack {
            Ellipse().fill(HarbourPalette.wingTip).frame(width: 24, height: 9).offset(x: 12, y: 2)
            Ellipse().fill(HarbourPalette.wing).frame(width: 32, height: 17)
            Capsule().fill(HarbourPalette.featherShade.opacity(0.6)).frame(width: 18, height: 1.6).offset(x: 3, y: 2.5)
        }
        .rotationEffect(.degrees(6 + (isSinging ? beat * 7 : 0)), anchor: .leading)
        .offset(x: 8, y: -26)
    }

    private var head: some View {
        ZStack {
            // The neck, longer as it sings.
            Capsule().fill(HarbourPalette.feather).frame(width: 17, height: isSinging ? 30 : 25).offset(x: 2, y: 10)
            bill
            Circle().fill(HarbourPalette.feather).frame(width: 23)
            eye
        }
        .rotationEffect(.degrees(isSinging ? 24 + beat * 5 : isAsleep ? -16 : 0), anchor: UnitPoint(x: 0.6, y: 0.9))
        .offset(x: -15, y: isSinging ? -48 : isAsleep ? -38 : -46)
    }

    private var bill: some View {
        let gape = isSinging ? 13 + beat * 6 : 0
        return ZStack {
            if isSinging {
                HarbourBill().fill(HarbourPalette.beakSpot).frame(width: 14, height: 8)
                    .scaleEffect(x: 1, y: -1)
                    .rotationEffect(.degrees(-gape), anchor: .trailing).offset(x: -15, y: 4)
            }
            HarbourBill().fill(HarbourPalette.beak).frame(width: 17, height: 8)
                .rotationEffect(.degrees(gape), anchor: .trailing).offset(x: -16, y: 0.5)
            if !isSinging {
                Circle().fill(HarbourPalette.beakSpot).frame(width: 2.8).offset(x: -19, y: 2.4)
            }
        }
    }

    /// One eyebrow always up: it has seen better rehearsals.
    @ViewBuilder private var eye: some View {
        if isAsleep || isSinging {
            Circle().trim(from: isAsleep ? 0 : 0.5, to: isAsleep ? 0.5 : 1)
                .stroke(HarbourPalette.ink, style: StrokeStyle(lineWidth: 1.8, lineCap: .round)).frame(width: 7)
                .offset(x: -4, y: isAsleep ? -3 : 0)
        } else {
            Circle().fill(.white).frame(width: 9.5).overlay { Circle().stroke(HarbourPalette.beak, lineWidth: 1.2) }
                .offset(x: -4, y: -1.5)
            Circle().fill(HarbourPalette.ink).frame(width: 4.6).offset(x: -5.6, y: -1.2)
            Capsule().fill(HarbourPalette.wingTip).frame(width: 9, height: 2).rotationEffect(.degrees(14))
                .offset(x: -4.5, y: -8)
        }
    }
}

/// The gull from behind, sitting in a car facing the way it goes.
struct HarbourGullFromBehind: View {
    /// -1 to 1: it looks over its shoulder a little.
    var look = 0.0

    var body: some View {
        ZStack {
            Ellipse().fill(LinearGradient(
                colors: [HarbourPalette.feather, HarbourPalette.featherShade], startPoint: .top, endPoint: .bottom
            ))
            .frame(width: 45, height: 49).offset(y: -27)
            ForEach([-1.0, 1], id: \.self) { side in
                Ellipse().fill(HarbourPalette.wing).frame(width: 28, height: 47)
                    .rotationEffect(.degrees(side * 13)).offset(x: side * 10, y: -25)
                Capsule().fill(HarbourPalette.wingTip).frame(width: 9, height: 24)
                    .rotationEffect(.degrees(side * 24)).offset(x: side * 3.5, y: -5)
            }
            Capsule().fill(HarbourPalette.feather).frame(width: 18, height: 26).offset(y: -50)
            HarbourBill().fill(HarbourPalette.beak).frame(width: 14, height: 7).offset(x: -14 - look, y: -60)
            Circle().fill(HarbourPalette.feather).frame(width: 25).offset(y: -62)
            Circle().fill(HarbourPalette.ink).frame(width: 3.6).offset(x: -9.5 - look, y: -63)
        }
    }
}

/// The padded nest: no bed for a baby, so the gull has it. Drawn in two parts, with whoever sits in it between them.
struct HarbourNest: View {
    let isBack: Bool

    var body: some View {
        if isBack {
            Ellipse().fill(HarbourPalette.nestShade).frame(width: 66, height: 24)
            Ellipse().fill(HarbourPalette.nestInside).frame(width: 48, height: 13).offset(y: -1)
        } else {
            ZStack {
                Capsule().fill(LinearGradient(
                    colors: [HarbourPalette.nest, HarbourPalette.nestShade], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 68, height: 15)
                ForEach([-22.0, -7, 8, 23], id: \.self) { place in
                    Sparkle().fill(.white.opacity(0.9)).frame(width: 7, height: 7).offset(x: place)
                }
            }
            .offset(y: 6)
        }
    }
}

// MARK: - Outlines

/// Full at the breast, on the left, and narrow at the tail.
private struct HarbourGullBody: Shape {
    func path(in rect: CGRect) -> Path {
        Path { path in
            path.move(to: CGPoint(x: rect.minX, y: rect.midY - rect.height * 0.1))
            path.addCurve(
                to: CGPoint(x: rect.maxX, y: rect.minY + rect.height * 0.22),
                control1: CGPoint(x: rect.minX + rect.width * 0.1, y: rect.minY - rect.height * 0.22),
                control2: CGPoint(x: rect.midX + rect.width * 0.1, y: rect.minY)
            )
            path.addCurve(
                to: CGPoint(x: rect.minX, y: rect.midY - rect.height * 0.1),
                control1: CGPoint(x: rect.maxX - rect.width * 0.14, y: rect.maxY + rect.height * 0.22),
                control2: CGPoint(x: rect.minX, y: rect.maxY + rect.height * 0.18)
            )
        }
    }
}

/// Pointing left, hooked at the tip.
private struct HarbourBill: Shape {
    func path(in rect: CGRect) -> Path {
        Path { path in
            path.move(to: CGPoint(x: rect.maxX, y: rect.minY))
            path.addQuadCurve(
                to: CGPoint(x: rect.minX, y: rect.maxY - rect.height * 0.15),
                control: CGPoint(x: rect.minX + rect.width * 0.12, y: rect.minY + rect.height * 0.1)
            )
            path.addLine(to: CGPoint(x: rect.minX + rect.width * 0.2, y: rect.maxY - rect.height * 0.25))
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY))
            path.closeSubpath()
        }
    }
}
