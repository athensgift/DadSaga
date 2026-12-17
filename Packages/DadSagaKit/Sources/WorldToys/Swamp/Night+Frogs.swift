import CoreGraphics
import Foundation
import HeroArt

extension Night {
    /// One by one they go quiet with the baby, the smallest last. A touch wakes one for a while.
    func isFrogAwake(_ index: Int) -> Bool { frogs[index].awake > 0 || scene.sleep < [0.42, 0.62, 0.84][index] }

    func nearestFrog(to point: CGPoint, within reach: Double) -> Int? {
        nearest(scene.frogs.map { hypot($0.x - point.x, $0.y - $0.height - 15 - point.y) }, within: reach)
    }

    /// Asleep, it opens one eye to see who it was, and shuts it again; touched once more, it is up.
    func poke(_ index: Int, from point: CGPoint) {
        guard !isFrogAwake(index), frogs[index].hop == nil, frogs[index].peeks <= 0 else { return jump(index, from: point) }
        frogs[index].peeks = 1.7
        frogs[index].squashSpeed -= 3.5
        padSpeeds[frogs[index].pad] += 25
        tap(.soft(0.6))
    }

    private func jump(_ index: Int, from point: CGPoint) {
        frogs[index].awake = 7
        frogs[index].peeks = 0
        // In the air already: it goes on from where it lands.
        guard frogs[index].hop == nil else {
            frogs[index].next = point
            tap(.light(0.5))
            return
        }
        let taken = Set(frogs.map(\.place)), here = scene.pads[frogs[index].pad]
        let free = scene.pads.indices.filter { scene.pads[$0].y + 14 < visible.maxY && !taken.contains($0) }
        // Near ones more often, and not always the same.
        let cost = free.map { hypot(scene.pads[$0].x - here.x, (scene.pads[$0].y - here.y) * 2) + chance(0...90) }
        let pad = cost.min().flatMap { cost.firstIndex(of: $0) }.map { free[$0] }
        leap(index, to: pad ?? frogs[index].pad)
    }

    /// The nearest frog that sits comes to `pad`.
    func callFrog(to pad: Int) {
        guard !frogs.contains(where: { $0.place == pad }) else { return }
        let sitting = frogs.indices.filter { frogs[$0].hop == nil }
        let far = sitting.map { abs(scene.pads[frogs[$0].pad].x - scene.pads[pad].x) }
        guard let near = far.min().flatMap({ far.firstIndex(of: $0) }).map({ sitting[$0] }) else { return }
        frogs[near].awake = 7
        leap(near, to: pad)
    }

    private func leap(_ index: Int, to pad: Int) {
        // Without the hop it bobs on its own leaf, and sings.
        guard !isCalm else {
            frogs[index].squashSpeed -= 5
            frogs[index].sings = 0
            tap(.medium(0.55))
            return
        }
        let from = scene.pads[frogs[index].pad], far = hypot(scene.pads[pad].x - from.x, scene.pads[pad].y - from.y)
        frogs[index].hop = .init(from: frogs[index].pad, pad: pad, seconds: 0.5 + far / 700)
        frogs[index].squashSpeed -= 5
        tap(.medium(0.55))
    }

    func moveFrogs(_ step: Double) {
        for index in frogs.indices {
            let isAwake = isFrogAwake(index)
            frogs[index].awake = max(0, frogs[index].awake - step)
            frogs[index].sings += step
            frogs[index].peeks = max(0, frogs[index].peeks - step)
            if let hop = frogs[index].hop { fly(index, hop, step) } else { sit(index, step) }
            frogs[index].squashSpeed += (-frogs[index].squash * 260 - frogs[index].squashSpeed * 15) * step
            frogs[index].squash = SwampEase.within(0.6, frogs[index].squash + frogs[index].squashSpeed * step)
            scene.frogs[index].stretch = frogs[index].squash
            moveFace(of: index, isAwake: isAwake, step)
            if frogs[index].hop == nil, let next = frogs[index].next {
                frogs[index].next = nil
                jump(index, from: next)
            }
        }
    }

    private func fly(_ index: Int, _ now: Hop, _ step: Double) {
        var hop = now
        hop.time += step
        // A crouch first, short enough to be one with the touch.
        let part = min(1, max(0, (hop.time - 0.07) / hop.seconds))
        let from = scene.pads[hop.from], goal = scene.pads[hop.pad]
        scene.frogs[index].x = from.x + (goal.x - from.x) * part
        scene.frogs[index].y = from.y + (goal.y - from.y) * part
        scene.frogs[index].height = 4 * part * (1 - part) * (44 + abs(goal.x - from.x) * 0.16)
        let lean = (goal.x - from.x) / 9 * (1 - 2 * part)
        scene.frogs[index].lean = SwampEase.toward(scene.frogs[index].lean, lean, 14, step)
        if hop.time - step < 0.07, hop.time >= 0.07 {
            padSpeeds[hop.from] += 70
            ring(CGPoint(x: from.x, y: from.y + 3), 0.8)
            frogs[index].squashSpeed += 9
        }
        frogs[index].hop = hop
        guard part >= 1 else { return }
        frogs[index].hop = nil
        frogs[index].pad = hop.pad
        frogs[index].squashSpeed = -8
        padSpeeds[hop.pad] += 110
        ring(CGPoint(x: goal.x, y: goal.y + 3), 1.25)
        tap(.light(0.8))
        faces.sight = .init(point: CGPoint(x: goal.x, y: goal.y), left: 1)
    }

    private func sit(_ index: Int, _ step: Double) {
        let pad = scene.pads[frogs[index].pad]
        scene.frogs[index].x = pad.x
        scene.frogs[index].y = pad.y + pad.dip
        scene.frogs[index].height = 0
        scene.frogs[index].lean = SwampEase.toward(scene.frogs[index].lean, pad.tilt * 0.6, 10, step)
    }

    private func moveFace(of index: Int, isAwake: Bool, _ step: Double) {
        let frog = frogs[index]
        var drawn = scene.frogs[index]
        drawn.peek = SwampEase.toward(drawn.peek, frog.peeks > 0 ? 0.9 : 0, frog.peeks > 0 ? 14 : 5, step)
        // Its throat swells and sinks, once for every sway.
        let song = frog.sings < 0.85 ? sin(.pi * frog.sings / 0.85) : 0
        drawn.throat = SwampEase.toward(drawn.throat, song * song, 18, step)
        let blinks = (scene.time + Double(index) * 1.7).truncatingRemainder(dividingBy: 4.3) < 0.13
        let open = frog.hop != nil ? 1.0 : blinks ? 0 : isAwake ? 1 : 0
        drawn.eyes = SwampEase.toward(drawn.eyes, open, blinks ? 30 : isAwake ? 12 : 4, step)
        let seen = faces.sight?.point ?? (scene.isInCot ? SwampLullaby.pillowless : CGPoint(x: dadX, y: 320))
        let far = max(60, hypot(seen.x - drawn.x, seen.y - drawn.y))
        drawn.look.dx = SwampEase.toward(drawn.look.dx, (seen.x - drawn.x) / far, 7, step)
        drawn.look.dy = SwampEase.toward(drawn.look.dy, (seen.y - drawn.y) / far, 7, step)
        scene.frogs[index] = drawn
    }

    func movePads(_ step: Double) {
        for index in scene.pads.indices {
            padSpeeds[index] += (-scene.pads[index].dip * 130 - padSpeeds[index] * 7) * step
            let dip = max(-5, min(9, scene.pads[index].dip + padSpeeds[index] * step))
            scene.pads[index].dip = dip
            scene.pads[index].tilt = sin(scene.drift * 0.9 + Double(index) * 1.3) * 1.6
                + dip * (index.isMultiple(of: 2) ? 0.5 : -0.5)
        }
    }
}
