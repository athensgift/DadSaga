@testable import HeroArt
import Testing

/// The look chosen for a child, as drawn (ADR-0131 §2, §7). What nothing chosen draws is in the golden: the first ten
/// children of `children.json`.
struct ChildLookDrawingTests {
    typealias Stage = ChildAvatar.Stage
    typealias Gender = ChildAvatar.Gender
    typealias Features = ChildFeatures

    private func child(
        _ stage: Stage, _ gender: Gender, _ features: Features, traits: ChildAvatar.Traits = []
    ) throws -> ArtNode {
        try #require(ChildFigureArt.figure(
            stage: stage, gender: gender, skin: .medium, traits: traits, features: features, pose: HeroArtCases.high,
            isCheering: false
        ).child("child"))
    }

    private static let accessoryParts: Set<String> = ["bow", "clip", "clipEdge", "clip.left", "clip.right", "band", "headband"]

    /// What is worn in the hair, and the hair without it.
    private func split(_ child: ArtNode) throws -> (worn: [ArtNode], hair: [ArtNode]) {
        let onTop = try #require(child.child("hair")).children
        let behind = child.child("hairBehind")?.children ?? []
        return (onTop.filter { Self.accessoryParts.contains($0.part) },
                behind + onTop.filter { !Self.accessoryParts.contains($0.part) })
    }

    @Test("Given a chosen hair, when drawn, then it is the same for both genders and keeps what each wears in it")
    func hairIsTheSameForEveryGender() throws {
        for stage in Stage.allCases {
            for hair in Features.Hair.allCases {
                let drawn = try Gender.allCases.map { try split(child(stage, $0, Features(hair: hair))) }
                #expect(drawn[0].hair == drawn[1].hair, "\(stage) \(hair)")
                for (gender, look) in zip(Gender.allCases, drawn) {
                    let today = try split(child(stage, gender, .standard))
                    #expect(look.worn == today.worn, "\(stage) \(gender) \(hair)")
                }
            }
        }
    }

    @Test("Given hair and accessory both chosen, when drawn, then the whole child is the same for both genders")
    func wholeFigureIsTheSameForEveryGender() throws {
        for stage in Stage.allCases {
            for hair in Features.Hair.allCases {
                for accessory in Features.Accessory.allCases {
                    let look = Features(hair: hair, accessory: accessory)
                    #expect(try child(stage, .boy, look) == child(stage, .girl, look), "\(stage) \(hair) \(accessory)")
                }
            }
        }
    }

    @Test("Given an accessory, when drawn on any hair, then it alone changes, and none takes it away")
    func accessoryStandsAlone() throws {
        let parts: [(Features.Accessory, [String])] = [
            (.off, []), (.bow, ["bow"]), (.clip, ["clip", "clipEdge"]), (.headband, ["headband"])
        ]
        #expect(parts.map(\.0) == Features.Accessory.allCases)
        for stage in Stage.allCases {
            for gender in Gender.allCases {
                for hair in [nil] + Features.Hair.allCases.map(Optional.some) {
                    let plain = try split(child(stage, gender, Features(hair: hair)))
                    for (accessory, expected) in parts {
                        let look = try split(child(stage, gender, Features(hair: hair, accessory: accessory)))
                        #expect(look.hair == plain.hair, "\(stage) \(gender) \(String(describing: hair)) \(accessory)")
                        #expect(look.worn.map(\.part) == expected, "\(stage) \(gender) \(accessory)")
                    }
                }
            }
        }
    }

    @Test("Given nothing chosen, when drawn, then a girl's pigtails and ponytail show beside her head at every sway",
          arguments: [HeroArtCases.rest, HeroArtCases.high, HeroArtCases.low])
    func tiedHairShowsBesideTheHead(_ pose: HeroPose) throws {
        let tails: [(stage: Stage, parts: [String])] = [(.preschooler, ["pigtail.left", "pigtail.right"]), (.kid, ["tail"])]
        for (stage, parts) in tails {
            let figure = ChildFigureArt.figure(
                stage: stage, gender: .girl, skin: .medium, traits: [], features: .standard, pose: pose, isCheering: false
            )
            let proportions = ChildFigureArt.Proportions(stage)
            for part in parts {
                let node = try #require(figure.node(at: ["child", "hairBehind", part]))
                guard case let .shape(_, size, _) = node.content else { Issue.record("\(part) isn't a shape"); continue }
                let end = ArtVector(x: 0, y: size.height / 2)
                let tip = try #require(figure.point(at: ["child", "hairBehind", part], local: end))
                #expect(abs(tip.x) > proportions.headRadius * proportions.scale, "\(stage) \(part): \(tip.x)")
            }
        }
    }

    @Test("Given a hair colour, when drawn, then only the hair's paint changes")
    func colourChangesOnlyThePaint() throws {
        let tones: [(Features.HairColor, HairTone)] = [
            (.black, .black), (.brown, .brown), (.darkBlond, .darkBlond), (.blond, .blond), (.red, .red)
        ]
        #expect(tones.map(\.0) == Features.HairColor.allCases)
        for stage in Stage.allCases {
            for hair in [nil] + Features.Hair.allCases.map(Optional.some) {
                let natural = try child(stage, .girl, Features(hair: hair)).all
                for (color, tone) in tones {
                    let dyed = try child(stage, .girl, Features(hair: hair, hairColor: color)).all
                    #expect(natural.map(\.part) == dyed.map(\.part))
                    let drawn = Set(dyed.compactMap(\.hairTone))
                    #expect(drawn == [tone], "\(stage) \(String(describing: hair)) \(color)")
                    for (before, after) in zip(natural, dyed) {
                        #expect(before.withoutHairTone == after.withoutHairTone, "\(stage) \(color) › \(before.part)")
                    }
                }
            }
        }
    }

    @Test("Given a style a baby can't wear, when drawn, then it is short, also once he walks")
    func babyFallsBackToShort() throws {
        for traits in [ChildAvatar.Traits(), .walks] {
            let short = try child(.baby, .boy, Features(hair: .short), traits: traits)
            for hair in Features.Hair.allCases {
                let drawn = try child(.baby, .boy, Features(hair: hair), traits: traits)
                let wears = [.little, .short, .curly].contains(hair)
                #expect((drawn == short) == (!wears || hair == .short), "\(hair)")
            }
        }
    }

    @Test("Given glasses, when drawn at each age, then a rim is centred on each eye, over it, and nothing else changes")
    func glassesSitOnTheEyes() throws {
        for stage in Stage.allCases {
            let bare = try #require(child(stage, .boy, .standard).child("face"))
            #expect(bare.child("glasses") == nil)
            for glasses in Features.Glasses.allCases {
                let face = try #require(child(stage, .boy, Features(glasses: glasses)).child("face"))
                #expect(Array(face.children.dropLast()) == bare.children, "\(stage) \(glasses)")
                let worn = try #require(face.children.last)
                #expect(worn.part == "glasses")
                for side in ["left", "right"] {
                    let rim = try #require(worn.child("rim.\(side)"))
                    let eye = try #require(face.child("eye.\(side)"))
                    #expect(rim.offset == eye.offset, "\(stage) \(glasses)")
                }
            }
        }
    }

    @Test("Given a party hat, when drawn, then it sits in its place over every hair and accessory")
    func partyHatIsOnTop() throws {
        for stage in Stage.allCases {
            let today = try child(stage, .boy, .standard, traits: .partyHat).child("partyHat")
            for hair in Features.Hair.allCases {
                for accessory in Features.Accessory.allCases {
                    let look = Features(hair: hair, accessory: accessory)
                    let drawn = try child(stage, .boy, look, traits: .partyHat)
                    #expect(drawn.child("partyHat") == today)
                    let parts = drawn.children.map(\.part)
                    let hat = try #require(parts.firstIndex(of: "partyHat"))
                    #expect(hat > (try #require(parts.firstIndex(of: "hair"))), "\(stage) \(hair) \(accessory)")
                }
            }
        }
    }

    @Test("Given every look, when described, then sibling parts are unique")
    func partsAreUnique() throws {
        for stage in Stage.allCases {
            for hair in Features.Hair.allCases {
                for accessory in [nil] + Features.Accessory.allCases.map(Optional.some) {
                    let look = Features(hair: hair, accessory: accessory, glasses: .round)
                    for node in try child(stage, .girl, look).all {
                        let parts = node.children.map(\.part)
                        #expect(Set(parts).count == parts.count, "\(stage) \(hair): \(parts)")
                    }
                }
            }
        }
    }
}

private extension ArtNode {
    /// The node alone, without its children, its hair in one fixed tone: what a hair colour must leave as it is.
    var withoutHairTone: ArtNode {
        var node = self
        switch content {
        case .group: node.content = .group([])
        case let .shape(shape, size, paint) where hairTone != nil:
            let plain: ArtPaint = switch paint {
            case .stroke(_, let stroke): .stroke(.ink(.ink), stroke)
            case .strokeBorder(_, let stroke): .strokeBorder(.ink(.ink), stroke)
            default: .solid(.ink(.ink))
            }
            node.content = .shape(shape, size: size, paint: plain)
        default: break
        }
        return node
    }

    /// The hair tone a leaf is painted with, filled or stroked.
    var hairTone: HairTone? {
        guard case let .shape(_, _, paint) = content else { return nil }
        let color: ArtColor? = switch paint {
        case .fill(.color(let color)): color
        case .stroke(let color, _), .strokeBorder(let color, _): color
        default: nil
        }
        if case .hair(let tone)? = color?.ref { return tone }
        return nil
    }
}
