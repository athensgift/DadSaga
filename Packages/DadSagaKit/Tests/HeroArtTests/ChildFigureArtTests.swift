import Foundation
@testable import HeroArt
import Testing

/// The children's description, as `ChildFigure` asks for it (ADR-0094).
struct ChildFigureArtTests {
    private func child(
        _ stage: ChildAvatar.Stage, _ gender: ChildAvatar.Gender = .boy, traits: ChildAvatar.Traits = [],
        pose: HeroPose = .rest, isCheering: Bool = false
    ) -> ArtNode {
        ChildFigureArt.figure(
            stage: stage, gender: gender, skin: .medium, traits: traits, pose: pose, isCheering: isCheering
        )
    }

    @Test("Given a baby who walks, when drawn mid-bob, then the baby stands and bobs on legs with shoes, as a toddler")
    func walkingBabyStands() {
        let walking = child(.baby, traits: .walks, pose: HeroArtCases.high)
        #expect(walking.node(at: ["child", "legs", "shoe.left"]) != nil)
        #expect(walking == child(.toddler, traits: .walks, pose: HeroArtCases.high))
        #expect(walking.child("child")?.offset != child(.baby, pose: HeroArtCases.high).child("child")?.offset)
        #expect(child(.baby).node(at: ["child", "legs", "shoe.left"]) == nil)
    }

    @Test("Given a baby, when drawn without a smile or a tooth, then only then the baby has a dummy")
    func dummyOnlyWithoutSmileOrTooth() {
        #expect(child(.baby).node(at: ["child", "face", "dummy"]) != nil)
        #expect(child(.baby).node(at: ["child", "face", "mouth"]) == nil)
        for traits: ChildAvatar.Traits in [.smile, .tooth] {
            #expect(child(.baby, traits: traits).node(at: ["child", "face", "dummy"]) == nil)
            #expect(child(.baby, traits: traits).node(at: ["child", "face", "mouth"]) != nil)
        }
        #expect(child(.toddler).node(at: ["child", "face", "dummy"]) == nil)
    }

    @Test("Given a first tooth, when drawn, then it is drawn after the mouth, over it")
    func toothOverTheMouth() throws {
        let face = try #require(child(.kid, traits: .tooth).node(at: ["child", "face"]))
        #expect(face.children.suffix(2).map(\.part) == ["mouth", "tooth"])
    }

    @Test("Given a cheering child, when drawn, then both hands are above their shoulders",
          arguments: ChildAvatar.Stage.allCases)
    func cheeringRaisesBothHands(_ stage: ChildAvatar.Stage) throws {
        let cheering = child(stage, isCheering: true)
        for arm in ["arm.left", "arm.right"] {
            let hand = try #require(cheering.point(at: ["child", arm, "hand"]))
            let shoulder = try #require(cheering.point(at: ["child", arm], pivotOf: \.rotation))
            #expect(hand.y < shoulder.y, "\(stage) \(arm): hand \(hand), shoulder \(shoulder)")
        }
    }

    @Test("Given the party hat trait, when drawn, then the hat is there, and not without it")
    func partyHatOnlyWithItsTrait() {
        #expect(child(.preschooler, traits: .partyHat).node(at: ["child", "partyHat"]) != nil)
        #expect(child(.preschooler).node(at: ["child", "partyHat"]) == nil)
    }

    @Test("Given a standing child at rest, when drawn, then the shoes' soles are on the ground line",
          arguments: [ChildAvatar.Stage.toddler, .preschooler, .kid])
    func standingChildrenShareTheGround(_ stage: ChildAvatar.Stage) throws {
        let figure = child(stage)
        let shoe = try #require(figure.node(at: ["child", "legs", "shoe.left"]))
        guard case let .shape(_, size, _) = shoe.content else { throw ChildArtTestError.notAShape }
        let sole = try #require(figure.point(at: ["child", "legs", "shoe.left"], local: ArtVector(x: 0, y: size.height / 2)))
        // The ground line, through the shadow's centre; the soles sit in the shadow, a scaled 1.5 below it.
        let ground = ChildFigureArt.canvas.height / 2 - ChildFigureArt.groundInset
        #expect(abs(sole.y - ground) <= 1.5, "\(stage): sole \(sole.y), ground \(ground)")
    }
}

private enum ChildArtTestError: Error { case notAShape }
