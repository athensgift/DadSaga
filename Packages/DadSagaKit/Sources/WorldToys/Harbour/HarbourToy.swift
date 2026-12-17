#if os(iOS)
import HeroArt
import SwiftUI

struct HarbourToy: View {
    let dad: GameDad
    @State private var harbour = Harbour()

    var body: some View {
        ToyScreen(toy: harbour, height: 1, place: { point, _ in point }) { _ in
            HarbourPicture(harbour: harbour, dad: dad)
        } picture: { _ in
            Color.clear
        } front: {
            EmptyView()
        }
    }
}

/// From the sky to the pier's nearest lantern. Each layer reads `frame`, so it is drawn once for every one.
private struct HarbourPicture: View {
    let harbour: Harbour
    let dad: GameDad

    var body: some View {
        ZStack {
            SeaView(painter: harbour.painter)
            Layer(harbour: harbour) { $0.drawFar(in: &$1) }
            Dad(harbour: harbour, dad: dad)
            Layer(harbour: harbour) { $0.drawTeddysBoat(in: &$1, isFront: false) }
            Teddy(harbour: harbour)
            Layer(harbour: harbour) { $0.drawNear(in: &$1) }
        }
        .onGeometryChange(for: CGSize.self) { $0.size } action: { harbour.fit($0) }
        .environment(\.colorScheme, .light)
    }
}

private struct Layer: View {
    let harbour: Harbour
    let draw: (HarbourBrush, inout GraphicsContext) -> Void

    var body: some View {
        let frame = harbour.frame
        // The canvas has to hold the frame's number: with the same things in its hands it would not draw again.
        Canvas { context, _ in
            guard frame > 0, harbour.map.size.width > 10 else { return }
            draw(HarbourBrush(harbour), &context)
        }
    }
}

private struct Dad: View {
    let harbour: Harbour
    let dad: GameDad

    var body: some View {
        let map = harbour.map, scale = map.dadScale, lit = harbour.dadLight
        HarbourWaitingDad(dad: dad, pose: harbour.dad)
            .scaleEffect(scale)
            .colorMultiply(Color(red: 0.66 + 0.34 * lit, green: 0.60 + 0.36 * lit, blue: 0.84 + 0.04 * lit))
            .position(
                x: map.dadFeet.x, y: map.dadFeet.y - (HarbourWaitingDad.ground - HarbourWaitingDad.size.height / 2) * scale
            )
    }
}

/// The teddy in its boat, and on its way to him or back. In his arms it is part of his drawing, in the same place.
private struct Teddy: View {
    let harbour: Harbour

    var body: some View {
        let _ = harbour.frame
        let map = harbour.map, scale = map.dadScale * HarbourWaitingDad.teddyScale, boat = harbour.teddyBoat, dad = harbour.dad
        // 0 in its seat, 1 in his arms.
        let part: Double? = switch harbour.teddy {
        case .away, .held: nil
        case .sailing, .moored: 0
        case .leaping(let time): min(1, time / Harbour.leapSeconds)
        case .hopping(let time): time < Harbour.openSeconds ? nil : max(0, 1 - (time - Harbour.openSeconds) / Harbour.leapSeconds)
        }
        ZStack {
            if let part {
                let high = 4 * part * (1 - part), size = map.depth(boat.place.y) / map.depth(map.mooring.y)
                let seated = max(0, 1 - part * 3), sat = seated * seated * (3 - 2 * seated)
                let seat = map.point(on: boat, CGPoint(x: -4, y: -62))
                let middle = map.dadFeet.y - (HarbourWaitingDad.ground - HarbourWaitingDad.size.height / 2) * map.dadScale
                // Where it hangs in his drawing, as he leans and holds it.
                let x = HarbourWaitingDad.teddy.x + 3 * dad.hug + dad.look * 1.27, y = HarbourWaitingDad.teddy.y - 4 * dad.hug
                let arms = CGPoint(x: map.dadFeet.x + x * map.dadScale, y: middle + y * map.dadScale)
                let turn = (4 + 9 * dad.hug + dad.look * 1.3) * part + boat.roll.value * 40 * (1 - part) - 26 * high
                HarbourTeddy(
                    sit: sat, lift: min(1, high * 1.2), hello: dad.wave * (112 + 22 * dad.swing) * sat,
                    lean: boat.roll.value * 24 * (1 - part), dangle: dad.dangle * part * part
                )
                .scaleEffect(scale * (size + (1 - size) * part))
                .rotationEffect(.degrees(turn))
                .position(
                    x: seat.x + (arms.x - seat.x) * part,
                    y: (seat.y - harbour.teddyHop.value) * (1 - part) + arms.y * part - 74 * map.unit * high
                )
            }
        }
        .colorMultiply(Color(red: 1, green: 0.94, blue: 0.86))
        .opacity(min(1, max(0, (map.size.width + 40 * map.unit - boat.place.x) / 20)))
    }
}
#endif
