import Testing
@testable import HeroArt

@Suite("The Swamp's night, drawn")
struct SwampArtTests {
    /// Every hero with every hair, beard and pair of glasses, every gear, and every look a child can have.
    private static let casts: [SwampCast] = {
        let children: [ChildFeatures] = [.standard]
            + ChildFeatures.Hair.allCases.map { ChildFeatures(hair: $0) }
            + ChildFeatures.Accessory.allCases.map { ChildFeatures(accessory: $0) }
            + ChildFeatures.Glasses.allCases.map { ChildFeatures(glasses: $0) }
        return GameArtTests.dads.enumerated().map { index, dad in
            SwampCast(
                dad: dad, childGender: index.isMultiple(of: 2) ? .girl : .boy,
                childSkin: AvatarSkin.allCases[(index + 2) % AvatarSkin.allCases.count],
                childFeatures: children[index % children.count]
            )
        }
    }()

    private func parts(of node: ArtNode) -> [String] { [node.part] + node.children.flatMap(parts) }

    @Test("Given every hero and look, when the Swamp reworks the standing dad, then each part it relies on is there")
    func dadsParts() {
        for cast in Self.casts {
            let figure = HeroFigureArt.figure(
                style: cast.dad.style, skin: cast.dad.skin, features: cast.dad.features, equipment: cast.dad.equipment,
                pose: .rest,
                isCheering: false
            )
            for path in SwampDadArt.reliedOn {
                #expect(figure.node(at: path) != nil, "\(cast.dad.style), \(cast.dad.features): \(path)")
            }
        }
    }

    @Test("Given every child's look, when the Swamp reworks the sitting baby, then each part it relies on is there")
    func babysParts() {
        for cast in Self.casts {
            let figure = ChildFigureArt.figure(
                stage: .baby, gender: cast.childGender, skin: cast.childSkin, traits: .smile,
                features: cast.childFeatures, pose: .rest, isCheering: false
            )
            for part in SwampBabyArt.reliedOnHead { #expect(figure.node(at: ["child", part]) != nil, "\(part)") }
            for part in SwampBabyArt.reliedOnFace { #expect(figure.node(at: ["child", "face", part]) != nil, "\(part)") }
        }
    }

    @Test("Given any dad, whatever he carries, when he holds the baby, then there is one baby and his hands are free for it")
    func holdsOneBaby() {
        for cast in Self.casts {
            let held = parts(of: SwampDadArt.dad(cast, baby: .crying))
            #expect(held.count { $0 == "baby" } == 1)
            #expect(held.count { $0 == "palm.left" } == 1)
            #expect(!held.contains("arm.left"))
            #expect(!held.contains("arm.right"))
            #expect(!held.contains("held"), "nothing else in his hands")
        }
    }

    @Test("Given any dad beside the cot, when he is drawn, then no baby is in his arms")
    func besideTheCot() {
        for cast in Self.casts {
            let dad = SwampDadArt.dad(cast, baby: nil)
            #expect(!parts(of: dad).contains("baby"))
            checkNodeRules(dad, "\(cast.dad.style) beside the cot")
        }
    }

    @Test("Given any child, when the baby lies in the cot, then it is level on its back, its face up, with nothing on its head")
    func safeInTheCot() throws {
        let notInTheCot = ["dummy", "partyHat", "teddy", "bow", "clip", "headband", "glasses"]
        for cast in Self.casts {
            let baby = SwampSleeperArt.baby(cast)
            #expect(baby.rotation == nil, "no slope")
            let drawn = parts(of: baby)
            for part in notInTheCot { #expect(!drawn.contains(part), "\(part)") }
            #expect(drawn.contains("hair"), "its own")
            // Drawn looking to the left, then a quarter turn clockwise: what was left is up.
            let head = try #require(baby.node(at: ["head"])), nose = try #require(head.node(at: ["nose"]))
            #expect(head.rotation == .degrees(90) && nose.offset.x < -20)
            checkNodeRules(baby, "asleep in the cot")
        }
    }

    @Test("Given the baby in the cot, when it lies there, then its head, its back and its feet are on one level")
    func level() throws {
        let baby = SwampSleeperArt.baby(try #require(Self.casts.first))
        for (part, half) in [("head", ChildFigureArt.Proportions(.baby).headRadius), ("body", 15.5), ("foot", 7)] {
            let bottom = try #require(baby.node(at: [part])).offset.y + half
            #expect(abs(bottom - SwampSleeperArt.ground) <= 1, "\(part): \(bottom)")
        }
    }

    @Test("Given every mood, when the baby is drawn, then each has a face of its own")
    func faces() throws {
        let cast = try #require(Self.casts.first)
        let faces = try SwampBabyMood.allCases.map { mood in
            try #require(SwampBabyArt.baby(cast, mood: mood, body: .inArms).node(at: ["face"]))
        }
        for (index, face) in faces.enumerated() {
            #expect(!faces.dropFirst(index + 1).contains(face), "\(SwampBabyMood.allCases[index])")
        }
    }

    @Test("Given any picture and mood, when described, then the nodes follow ArtView's rules")
    func everyNodeFollowsTheRules() {
        for cast in Self.casts {
            for mood in SwampBabyMood.allCases {
                checkNodeRules(SwampDadArt.dad(cast, baby: mood, isHugging: mood == .sobbing), "\(cast.dad.style) \(mood)")
                checkNodeRules(SwampDadArt.dad(cast, baby: mood, bottle: 0.5), "\(cast.dad.style) bottle")
                for body in SwampBabyArt.Body.allCases {
                    checkNodeRules(SwampBabyArt.baby(cast, mood: mood, body: body), "\(body) \(mood)")
                }
            }
        }
    }
}
