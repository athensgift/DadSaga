import Foundation
@testable import HeroArt
import Testing

/// The dad's looks of ADR-0131 §1 and §7, as rules over every combination; the goldens pin some of them to the shape.
struct DadLookDrawingTests {
    private typealias Features = HeroFeatures
    private typealias Style = HeroAvatar.Style

    private func body(_ style: HeroAvatar.Style, _ features: HeroFeatures, isCheering: Bool = false) throws -> ArtNode {
        try #require(HeroFigureArt.figure(
            style: style, skin: .medium, features: features, equipment: HeroEquipment(items: [], medals: 0),
            pose: .rest, isCheering: isCheering
        ).child("body"))
    }

    // MARK: Glasses

    @Test("Given each hero and choice of glasses, when worn, then the choice wins, and 1.0's two values draw as in 1.0")
    func wornGlasses() {
        for style in Style.allCases {
            #expect(style.wornGlasses(.off) == .none)
            #expect(style.wornGlasses(.round) == .round)
            #expect(style.wornGlasses(.square) == .square)
            #expect(style.wornGlasses(.roundUnderHeros) == (style == .cool ? .shades : .round))
            let own: WornGlasses = switch style {
            case .cool: .shades
            case .smart: .round
            case .hero, .strong, .chef, .fixer: .none
            }
            #expect(style.wornGlasses(.heros) == own)
        }
    }

    @Test("Given Cool Dad without his shades, when drawn, then he keeps his cap", arguments: [
        HeroFeatures.Glasses.off, .round, .square
    ])
    func coolDadKeepsHisCap(_ glasses: HeroFeatures.Glasses) throws {
        let body = try body(.cool, Features(glasses: glasses))
        #expect(body.child("cap")?.children.map(\.part) == ["dome", "brim", "button"])
        #expect((body.child("head")?.child("glasses") != nil) == (glasses != .off))
    }

    // MARK: Hair and hats

    @Test("Given a hat and a new hair style, when drawn, then no hair rises above the hat's lower edge")
    func hairStaysUnderTheHat() throws {
        for style in Style.allCases {
            guard let edge = style.hatEdge else { continue }
            for hair in [Features.Hair.thinning, .afro, .braids, .bun] {
                for color in Features.HairColor.allCases {
                    let features = Features(hair: hair, hairColor: color, beard: .none)
                    let nodes = HeroFigureArt.hairBehind(features, hatEdge: edge)
                        + [HeroFigureArt.hairOnTop(features, skin: .medium, hatEdge: edge)].compactMap { $0 }
                    #expect(!nodes.isEmpty, "\(style) \(hair)")
                    for leaf in nodes.flatMap(\.all) {
                        // A white edge may meet the hat's: it is drawn over it.
                        guard let top = leaf.top, !leaf.part.hasSuffix(".edge") else { continue }
                        #expect(top >= edge - 0.001, "\(style) \(hair) \(color) › \(leaf.part): \(top)")
                    }
                }
            }
        }
    }

    @Test("Given a side parting under a hat, when drawn, then it is short hair")
    func sidePartUnderAHat() {
        let side = HeroFigureArt.hairOnTop(Features(hair: .sidePart), skin: .medium, hatEdge: -38)
        #expect(side == HeroFigureArt.hairOnTop(Features(hair: .short), skin: .medium, hatEdge: -38))
    }

    @Test("Given a turban, when drawn, then it takes the hat's or the band's place and leaves the shades and the bulb")
    func turbanReplacesTheHat() throws {
        for style in Style.allCases {
            let body = try body(style, Features(hair: .turban))
            #expect(body.child("turban") != nil)
            for part in ["toque", "hardHat", "headband", "quiff"] { #expect(body.child(part) == nil, "\(style) \(part)") }
            #expect(body.child("cap")?.child("dome") == nil)
            #expect(body.child("head")?.child("hair") == nil)
        }
        #expect(try body(.cool, Features(hair: .turban)).child("cap")?.child("lens.left") != nil)
        #expect(try body(.cool, Features(hair: .turban, glasses: .off)).child("cap") == nil)
        #expect(try body(.smart, Features(hair: .turban)).child("bulb") != nil)
    }

    @Test("Given free hair or a turban, when drawn, then it stays clear of Smart Dad's bulb and of his eyes")
    func tallHairClearsTheBulb() throws {
        for hair in Features.Hair.allCases {
            let body = try body(.smart, Features(hair: hair))
            let tops = [body.child("turban"), body.child("head")].compactMap { $0 }.flatMap(\.all).compactMap(\.top)
            #expect(try #require(tops.min()) >= -59, "\(hair)")
        }
    }

    @Test("Given each hair, when Super Dad is drawn, then short, curly and long alone have his quiff")
    func quiff() throws {
        for hair in Features.Hair.allCases {
            let hasQuiff = try body(.hero, Features(hair: hair)).child("quiff") != nil
            #expect(hasQuiff == [.short, .curly, .long].contains(hair), "\(hair)")
        }
    }

    // MARK: Beard and tones

    @Test("Given each beard, when drawn, then the smile is outlined where the lip is bare, and in a white beard")
    func smileOutline() throws {
        for beard in Features.Beard.allCases {
            for color in Features.HairColor.allCases {
                let node = HeroFigureArt.beard(Features(hairColor: color, beard: beard), isCheering: false)
                let mouth = try #require(node.child("mouth"))
                let onBeard = [.short, .full, .long].contains(beard)
                #expect((mouth.child("outline") != nil) == (!onBeard || color == .white), "\(beard) \(color)")
            }
        }
    }

    @Test("Given a long beard, when drawn, then it ends above the crest's letter")
    func longBeardEndsAboveTheCrest() throws {
        let beard = HeroFigureArt.beard(Features(beard: .long), isCheering: false)
        let bottom = try #require(beard.children.compactMap(\.bottom).max())
        // The letter is 8 high, with a stroke 2.2 wide around it.
        let letter = try #require(try body(.hero, Features()).point(at: ["torso", "outfit", "crest", "letter"]))
        #expect(bottom <= letter.y - 5.1, "beard \(bottom), letter \(letter.y - 5.1)")
    }

    @Test("Given each hair colour but the two mixed ones, when painted, then hair, brows and beard are one tone")
    func oneToneThroughout() {
        for color in Features.HairColor.allCases where ![.saltAndPepper, .white].contains(color) {
            #expect(color.tones == HairTones(color.tones.hair), "\(color)")
        }
    }

    @Test("Given the two mixed colours, when painted, then brows, shaved head and stubble are read on every skin")
    func mixedTones() {
        let salt = Features.HairColor.saltAndPepper.tones
        #expect([salt.hair, salt.temple, salt.brow, salt.beard, salt.shadow] == [.black, .grey, .black, .grey, .grey])
        #expect(salt.hairStrand == .grey && salt.beardStrand == .black && salt.edge == nil)
        let white = Features.HairColor.white.tones
        #expect([white.hair, white.temple, white.brow, white.beard, white.shadow] == [.white, .white, .grey, .white, .grey])
        #expect(white.hairStrand == nil && white.beardStrand == nil && white.edge == .grey)
    }

    @Test("Given every hair, colour, beard and pair of glasses, when described, then sibling parts are unique")
    func partsAreUnique() throws {
        for style in Style.allCases {
            for hair in Features.Hair.allCases {
                for beard in Features.Beard.allCases {
                    for color in [Features.HairColor.brown, .saltAndPepper, .white] {
                        let tree = try body(style, Features(hair: hair, hairColor: color, beard: beard, glasses: .square))
                        for node in tree.all {
                            let parts = node.children.map(\.part)
                            #expect(Set(parts).count == parts.count, "\(style) \(hair) \(color) \(beard): \(parts)")
                        }
                    }
                }
            }
        }
    }
}

private extension ArtNode {
    /// Half the height a leaf covers once turned; an upper bound for round shapes.
    private var halfHeight: Double? {
        guard case let .shape(shape, size, _) = content else { return nil }
        let radians = (rotation?.degrees ?? 0) * .pi / 180
        switch shape {
        case .ellipse, .circle, .ellipseArc:
            return hypot(size.width * sin(radians), size.height * cos(radians)) / 2
        default:
            return (abs(size.width * sin(radians)) + abs(size.height * cos(radians))) / 2
        }
    }

    /// The highest point a leaf draws, from its parent's centre.
    var top: Double? { halfHeight.map { offset.y - $0 } }
    /// The lowest.
    var bottom: Double? { halfHeight.map { offset.y + $0 } }
}
