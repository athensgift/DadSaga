import Foundation
@testable import HeroArt
import Testing

/// The dad's description, as `HeroFigure` asks for it (ADR-0093 §7).
struct HeroFigureArtTests {
    private func figure(
        _ style: HeroAvatar.Style, features: HeroFeatures = .standard, items: [HeroItem] = [], medals: Int = 0,
        isCheering: Bool = false
    ) -> ArtNode {
        HeroFigureArt.figure(
            style: style, skin: .mediumLight, features: features,
            equipment: HeroEquipment(items: items, medals: medals), pose: .rest, isCheering: isCheering
        )
    }

    @Test("Given Cool Dad who chose round glasses, when drawn, then his shades cover them and no frames are drawn")
    func coolDadWearsNoFrames() throws {
        let head = try #require(figure(.cool, features: HeroFeatures(glasses: .roundUnderHeros)).node(at: ["body", "head"]))
        #expect(head.child("glasses") == nil)
    }

    @Test("Given Smart Dad who chose no glasses, when drawn, then he wears his round frames")
    func smartDadWearsFrames() throws {
        let head = try #require(figure(.smart, features: HeroFeatures(glasses: .heros)).node(at: ["body", "head"]))
        #expect(head.child("glasses") != nil)
    }

    @Test("Given a shaved Super Dad, when drawn, then he has no quiff, and one with hair has")
    func shavedSuperDadHasNoQuiff() {
        #expect(figure(.hero, features: HeroFeatures(hair: .shaved)).node(at: ["body", "quiff"]) == nil)
        #expect(figure(.hero, features: HeroFeatures(hair: .short)).node(at: ["body", "quiff"]) != nil)
    }

    @Test("Given two items for the shoulder, when drawn, then the last one is worn")
    func lastItemOfASlotIsWorn() throws {
        let worn = try #require(figure(.smart, items: [.burpCloth, .burpClothGold]).node(at: ["body", "shoulderItem"]))
        #expect(worn.child("art")?.children.contains { $0.part.hasPrefix("fringe") } == true)
    }

    @Test("Given six medals, when drawn, then four are on the chest")
    func sixMedalsDrawFour() throws {
        let medals = try #require(figure(.fixer, medals: 6).node(at: ["body", "medals"]))
        #expect(medals.children.map(\.part) == ["medal.0", "medal.1", "medal.2", "medal.3"])
    }

    @Test("Given every recorded figure, child and wardrobe icon, when described, then the nodes follow ArtView's rules")
    func everyNodeFollowsTheRules() {
        let trees = HeroArtCases.figures.map { ($0.name, $0.node) } + HeroArtCases.children.map { ($0.name, $0.node) }
            + HeroItem.allCases.map { ("icon \($0)", HeroItemArt.icon($0)) }
        for (name, tree) in trees {
            checkNodeRules(tree, name)
        }
    }

    @Test("Given a cheering Super Dad, when drawn, then his right hand is raised above his shoulder, beside his head")
    func cheeringSuperDadRaisesHisRightHand() throws {
        let cheering = figure(.hero, isCheering: true)
        let hand = try #require(cheering.point(at: ["body", "arm.right", "hand"]))
        let shoulder = try #require(cheering.point(at: ["body", "arm.right"], pivotOf: \.rotation))
        let face = try #require(cheering.point(at: ["body", "head", "face"]))
        #expect(hand.y < shoulder.y - 20, "hand \(hand), shoulder \(shoulder)")
        #expect(hand.x > face.x + 20, "hand \(hand), face \(face)")
    }

    @Test("Given a dad at rest, when drawn, then the inner mouth is there, transparent, so the cheer can fade it in")
    func innerMouthIsTransparentAtRest() throws {
        let atRest = try #require(figure(.chef).node(at: ["body", "head", "beard", "mouth", "inner"]))
        let cheering = try #require(figure(.chef, isCheering: true).node(at: ["body", "head", "beard", "mouth", "inner"]))
        #expect(atRest.opacity == 0)
        #expect(cheering.opacity == 1)
    }
}

// MARK: - ArtView's rules

/// What `ArtView` needs of a tree, checked at every node below it.
func checkNodeRules(_ tree: ArtNode, _ name: String) {
    for node in tree.all {
        // Sibling parts unique, since ArtView keys children by them.
        let parts = node.children.map(\.part)
        #expect(Set(parts).count == parts.count, "\(name) › \(node.part): \(parts)")
        // Opacity and clip on leaves only.
        if case .group = node.content {
            #expect(node.opacity == 1 && node.clip == nil, "\(name) › \(node.part)")
        }
        // ArtView applies two effects at most.
        #expect(node.effects.count <= ArtView.maximumEffects, "\(name) › \(node.part)")
        // An arc within one turn, start before end: SwiftUI's trim clamps, Compose's addArc doesn't.
        if case let .shape(.ellipseArc(start, end), _, _) = node.content {
            #expect(0 <= start && start < end && end <= 1, "\(name) › \(node.part)")
        }
        // An arc other than quarter turns only on a square frame, where trimming and an arc by angle agree.
        if case let .shape(.ellipseArc(start, end), size, _) = node.content,
           [start, end].contains(where: { ($0 * 4).rounded() != $0 * 4 }) {
            #expect(size.width == size.height, "\(name) › \(node.part)")
        }
    }
}

// MARK: - Reading a description

extension ArtNode {
    func child(_ part: String) -> ArtNode? { children.first { $0.part == part } }

    /// The node at a path of parts below this one.
    func node(at path: [String]) -> ArtNode? {
        path.reduce(Optional(self)) { node, part in node?.child(part) }
    }

    /// This node and every node below it.
    var all: [ArtNode] { [self] + children.flatMap(\.all) }

    /// Where a node's centre is drawn, or a point given from its centre, in the coordinates of this node's centre:
    /// scaled, then rotated (clockwise for positive degrees, y down), then offset, up through each parent.
    func point(at path: [String], local: ArtVector = .zero) -> ArtVector? {
        var chain: [ArtNode] = []
        var node = self
        for part in path {
            guard let next = node.child(part) else { return nil }
            chain.append(next)
            node = next
        }
        return chain.reversed().reduce(local) { point, node in node.placing(point) }
    }

    /// Where the pivot of a node's transform is drawn.
    func point(at path: [String], pivotOf transform: KeyPath<ArtNode, ArtRotation?>) -> ArtVector? {
        guard let pivot = node(at: path)?[keyPath: transform]?.pivot else { return nil }
        return point(at: path, local: pivot)
    }

    func placing(_ point: ArtVector) -> ArtVector {
        var point = point
        if let scale {
            point = ArtVector(
                x: scale.pivot.x + (point.x - scale.pivot.x) * scale.x,
                y: scale.pivot.y + (point.y - scale.pivot.y) * scale.y
            )
        }
        if let rotation {
            let radians = rotation.degrees * .pi / 180
            let x = point.x - rotation.pivot.x, y = point.y - rotation.pivot.y
            point = ArtVector(
                x: rotation.pivot.x + x * cos(radians) - y * sin(radians),
                y: rotation.pivot.y + x * sin(radians) + y * cos(radians)
            )
        }
        return ArtVector(x: point.x + offset.x, y: point.y + offset.y)
    }
}
