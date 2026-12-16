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

    /// The leaves of the hair in front of the head and behind it, placed from the head's centre.
    private func hairLeaves(_ body: ArtNode) -> [ArtNode] {
        (body.child("head")?.children ?? []).flatMap { part -> [ArtNode] in
            if ["hair", "hair.edge"].contains(part.part) { return part.children }
            let behind = ["hair.back", "hair.under", "afro", "braid", "crossing", "bun", "tail", "swept"]
            return behind.contains { part.part.hasPrefix($0) } ? [part] : []
        }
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

    @Test("Given each hat, when drawn, then the edge the hair reads is the one drawn")
    func hatEdgeIsTheDrawnOne() throws {
        let edges: [(style: HeroAvatar.Style, path: [String])] = [
            (.cool, ["cap", "brim"]), (.chef, ["toque", "band"]), (.fixer, ["hardHat", "brim"])
        ]
        for (style, path) in edges {
            let drawn = try #require(try body(style, Features()).node(at: path)?.bottom)
            #expect(abs(drawn - (style.hatEdge ?? 0)) < 0.001, "\(style): \(drawn)")
        }
        for style in [Style.hero, .strong, .smart] { #expect(style.hatEdge == nil) }
    }

    @Test("Given a hat and a new hair style, when drawn, then no hair rises above the hat's lower edge")
    func hairStaysUnderTheHat() throws {
        for style in Style.allCases {
            guard let edge = style.hatEdge else { continue }
            for hair in [Features.Hair.thinning, .afro, .braids, .bun, .ponytail] {
                for color in Features.HairColor.allCases {
                    let leaves = try hairLeaves(body(style, Features(hair: hair, hairColor: color)))
                    #expect(!leaves.isEmpty, "\(style) \(hair)")
                    for leaf in leaves {
                        let top = try #require(leaf.top)
                        #expect(top >= edge - 0.001, "\(style) \(hair) \(color) › \(leaf.part): \(top)")
                    }
                }
            }
        }
    }

    @Test("Given a hat over a bun or a ponytail, when drawn, then hair joins it to the head, from the hat and past the ear",
          arguments: [(hair: HeroFeatures.Hair.bun, tied: "bun"), (hair: .ponytail, tied: "tail")])
    func tiedHairIsJoinedToTheHead(hair: HeroFeatures.Hair, tied: String) throws {
        for style in Style.allCases {
            guard let edge = style.hatEdge else { continue }
            for color in Features.HairColor.allCases {
                let leaves = try hairLeaves(body(style, Features(hair: hair, hairColor: color)))
                let swept = try #require(leaves.first { $0.part == "swept" }, "\(style) \(hair) \(color)")
                let tail = try #require(leaves.first { $0.part == tied })
                // No more than the width of white hair's line below the hat.
                #expect(try #require(swept.top) <= edge + 0.801, "\(style) \(hair) \(color)")
                // An ear ends 24 from the middle.
                #expect(swept.outline.contains { $0.x > 24 }, "\(style) \(hair) \(color)")
                #expect(swept.outline.contains { hypot($0.x, $0.y + 24) < 20 }, "\(style) \(hair) \(color)")
                #expect(tail.outline.contains { point in
                    guard case let .shape(_, size, _) = swept.content else { return false }
                    return hypot((point.x - swept.offset.x) / (size.width / 2),
                                 (point.y - swept.offset.y) / (size.height / 2)) < 1
                }, "\(style) \(hair) \(color)")
            }
        }
    }

    /// Curly hair is left out: its drawing is 1.0's, frozen, and the eyes are drawn over its lowest curls.
    @Test("Given each hair but curly, when drawn on each hero, then none of it lies over the eyes")
    func hairClearsTheEyes() throws {
        for style in Style.allCases {
            for hair in Features.Hair.allCases where hair != .curly {
                for color in [Features.HairColor.brown, .saltAndPepper, .white] {
                    let body = try body(style, Features(hair: hair, hairColor: color))
                    // Behind the head the face covers it.
                    let leaves = [body.child("head")?.child("hair"), body.child("turban")].compactMap { $0 }
                        .flatMap(\.children)
                    for leaf in leaves {
                        // The white of an eye is 9 × 10, centred at (±8, -28).
                        let over = leaf.outline.filter { hypot((abs($0.x) - 8) / 4.5, ($0.y + 28) / 5) < 1 }
                        #expect(over.isEmpty, "\(style) \(hair) \(color) › \(leaf.part)")
                    }
                }
            }
        }
    }

    @Test("Given braids, when drawn, then each crossing lies on its braid")
    func crossingsLieOnTheBraids() throws {
        for style in Style.allCases {
            let leaves = try hairLeaves(body(style, Features(hair: .braids)))
            for side in ["left.back", "left.front", "right.back", "right.front"] {
                let braid = try #require(leaves.first { $0.part == "braid.\(side)" })
                let bottom = try #require(braid.bottom)
                let crossings = leaves.filter { $0.part.hasPrefix("crossing.\(side).") }
                #expect(crossings.count >= 4)
                for crossing in crossings {
                    // Clear of the rounded tip, 2.9 high.
                    #expect(try #require(crossing.bottom) <= bottom - 1.5, "\(style) \(crossing.part)")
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

    @Test("Given free hair or a turban, when drawn, then it stays clear of Smart Dad's bulb")
    func tallHairClearsTheBulb() throws {
        for hair in Features.Hair.allCases {
            // White's edge reaches a little higher.
            for color in [Features.HairColor.brown, .white] {
                let body = try body(.smart, Features(hair: hair, hairColor: color))
                let tops = (hairLeaves(body) + (body.child("turban")?.children ?? [])).compactMap(\.top)
                let bulb = try #require(body.child("bulb"))
                // The bulb is drawn 8 down from its centre.
                #expect(try #require(tops.min()) >= bulb.offset.y + 8, "\(hair) \(color)")
            }
        }
    }

    @Test("Given each hair, when Super Dad is drawn, then short, curly and long alone have his quiff")
    func quiff() throws {
        for hair in Features.Hair.allCases {
            let hasQuiff = try body(.hero, Features(hair: hair)).child("quiff") != nil
            #expect(hasQuiff == [.short, .curly, .long].contains(hair), "\(hair)")
        }
    }
}

// MARK: Beard and tones

extension DadLookDrawingTests {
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

    @Test("Given a long beard of each colour, when drawn, then it ends above the crest's letter")
    func longBeardEndsAboveTheCrest() throws {
        // The letter is 8 high, with a stroke 2.2 wide around it.
        let letter = try #require(try body(.hero, Features()).point(at: ["torso", "outfit", "crest", "letter"]))
        for color in Features.HairColor.allCases {
            let beard = HeroFigureArt.beard(Features(hairColor: color, beard: .long), isCheering: false)
            let bottom = try #require(beard.children.compactMap(\.bottom).max())
            #expect(bottom <= letter.y - 5.1, "\(color): beard \(bottom), letter \(letter.y - 5.1)")
        }
    }

    @Test("Given a goatee of each colour, when drawn, then it stays on the chin")
    func goateeStaysOnTheChin() {
        for color in Features.HairColor.allCases {
            let beard = HeroFigureArt.beard(Features(hairColor: color, beard: .goatee), isCheering: false)
            let chin = beard.children.filter { $0.part.hasPrefix("chin") }.flatMap(\.outline)
            #expect(!chin.isEmpty)
            // The face is 40 wide, centred at y -24.
            #expect(chin.allSatisfy { hypot($0.x, $0.y + 24) <= 20.001 }, "\(color)")
        }
    }

    @Test("Given stubble, when drawn, then its dots are on the face and clear of the mouth", arguments: [false, true])
    func stubbleDotsStayOnTheFace(isCheering: Bool) throws {
        let beard = HeroFigureArt.beard(Features(beard: .stubble), isCheering: isCheering)
        let dots = beard.children.filter { $0.part.hasPrefix("stubble.dot") }.flatMap(\.outline)
        #expect(!dots.isEmpty)
        // The face is 40 wide, centred at y -24.
        #expect(dots.allSatisfy { hypot($0.x, $0.y + 24) <= 20 })
        let mouth = try #require(beard.child("mouth"))
        let width = try #require(mouth.all.flatMap(\.outline).map(\.x).max())
        let bottom = mouth.offset.y + (try #require(mouth.all.flatMap(\.outline).map(\.y).max()))
        #expect(dots.allSatisfy { abs($0.x) >= width || $0.y >= bottom })
    }

    /// The tones of hair, brows and beard as §7 gives them: the hair on top, the temples, the brows, the beard, and the
    /// shadow of a shaved head or of stubble.
    private static let painted: [(color: HeroFeatures.HairColor, tones: [HairTone])] = [
        (.black, [.black, .black, .black, .black, .black]),
        (.brown, [.brown, .brown, .brown, .brown, .brown]),
        (.darkBlond, [.darkBlond, .darkBlond, .darkBlond, .darkBlond, .darkBlond]),
        (.blond, [.blond, .blond, .blond, .blond, .blond]),
        (.red, [.red, .red, .red, .red, .red]),
        (.grey, [.grey, .grey, .grey, .grey, .grey]),
        (.saltAndPepper, [.black, .grey, .black, .grey, .grey]),
        (.white, [.white, .white, .grey, .white, .grey])
    ]

    @Test("Given each hair colour, when the dad is drawn, then each part has the tone §7 gives it")
    func drawnTones() throws {
        #expect(Self.painted.map(\.color) == Features.HairColor.allCases)
        for (color, tones) in Self.painted {
            let head = try #require(try body(.hero, Features(hairColor: color, beard: .full)).child("head"))
            #expect(head.node(at: ["hair", "dome"])?.tone == tones[0], "\(color)")
            #expect(head.node(at: ["hair", "sideburn.left"])?.tone == tones[1], "\(color)")
            #expect(head.child("brow.left")?.tone == tones[2], "\(color)")
            for beard in [Features.Beard.short, .full, .moustache, .goatee, .long] {
                let node = HeroFigureArt.beard(Features(hairColor: color, beard: beard), isCheering: false)
                let hairs = node.children.filter {
                    ["jaw", "moustache", "moustache.left", "chin", "length", "tip"].contains($0.part)
                }
                #expect(!hairs.isEmpty && hairs.allSatisfy { $0.tone == tones[3] }, "\(color) \(beard)")
            }
            let shaved = HeroFigureArt.hairOnTop(Features(hair: .shaved, hairColor: color), skin: .medium, hatEdge: nil)
            #expect(shaved?.child("shadow")?.tone == tones[4], "\(color)")
            let stubble = HeroFigureArt.beard(Features(hairColor: color, beard: .stubble), isCheering: false)
            #expect(stubble.child("stubble")?.tone == tones[4], "\(color)")
        }
    }

    @Test("Given each hair colour, when drawn, then only salt and pepper has strands and only white has an edge")
    func strandsAndEdges() throws {
        for hair in Features.Hair.allCases where ![.shaved, .turban].contains(hair) {
            for color in Features.HairColor.allCases {
                let body = try body(.hero, Features(hair: hair, hairColor: color, beard: .full))
                let leaves = hairLeaves(body) + (body.child("head")?.child("beard")?.children ?? [])
                let edges = leaves.filter { $0.part.hasSuffix(".edge") }
                #expect(edges.isEmpty == (color != .white), "\(hair) \(color)")
                #expect(edges.allSatisfy { $0.tone == .grey }, "\(hair) \(color)")
                let strands = leaves.filter { $0.part.hasPrefix("beard.strand") }
                #expect(strands.isEmpty == (color != .saltAndPepper), "\(hair) \(color)")
            }
        }
    }

    @Test("Given white hair, when drawn, then its edge is behind the face and no line of it crosses the face or the hair")
    func whiteEdgeStaysBehindTheHead() throws {
        for style in Style.allCases {
            for hair in Features.Hair.allCases where ![.shaved, .turban].contains(hair) {
                let body = try body(style, Features(hair: hair, hairColor: .white))
                let head = try #require(body.child("head")).children
                let face = try #require(head.firstIndex { $0.part == "face" })
                let inFront = head[face...].filter { $0.part == "hair" }.flatMap(\.children)
                #expect(!inFront.contains { $0.part.hasSuffix(".edge") }, "\(style) \(hair)")
                #expect(head[..<face].contains { $0.part.hasSuffix(".edge") }, "\(style) \(hair)")
                // The patch at the temples covers every line behind it.
                if let patch = head.firstIndex(where: { $0.part == "hair.under" }) {
                    #expect(!head[patch..<face].contains { $0.part.hasSuffix(".edge") }, "\(style) \(hair)")
                }
                let parts = body.children.map(\.part)
                let quiffEdge = parts.firstIndex(of: "quiff.edge")
                #expect((quiffEdge != nil) == parts.contains("quiff"), "\(style) \(hair)")
                if let quiffEdge { #expect(quiffEdge < (try #require(parts.firstIndex(of: "head"))), "\(style) \(hair)") }
            }
        }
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
    /// The hair tone a leaf is painted with, at its top.
    var tone: HairTone? {
        guard case let .shape(_, _, .fill(fill)) = content else { return nil }
        let color = switch fill {
        case .color(let color): color
        case .gradient(let top, _): top
        }
        if case .hair(let tone) = color.ref { return tone }
        return nil
    }

    /// Points of a leaf's outline, clipped, turned about its pivot and placed from its parent's centre.
    var outline: [ArtVector] {
        guard case let .shape(shape, size, _) = content else { return [] }
        let halfWidth = size.width / 2, halfHeight = size.height / 2
        let steps = 72
        let points: [ArtVector] = (0..<steps).map { step in
            let angle = Double(step) / Double(steps) * 2 * .pi
            switch shape {
            case .ellipse, .circle:
                return ArtVector(x: halfWidth * cos(angle), y: halfHeight * sin(angle))
            case .ellipseArc:
                // The upper half, with its flat side.
                return ArtVector(x: halfWidth * cos(angle), y: min(halfHeight * sin(angle), 0))
            case .capsule:
                let radius = min(halfWidth, halfHeight)
                return ArtVector(
                    x: radius * cos(angle) + (cos(angle) < 0 ? -1 : 1) * (halfWidth - radius),
                    y: radius * sin(angle) + (sin(angle) < 0 ? -1 : 1) * (halfHeight - radius)
                )
            default:
                return ArtVector(x: cos(angle) < 0 ? -halfWidth : halfWidth, y: sin(angle) < 0 ? -halfHeight : halfHeight)
            }
        }
        return points.map { point in
            guard case let .rect(x, y, width, height)? = clip else { return placing(point) }
            return placing(ArtVector(
                x: min(max(point.x, x - halfWidth), x - halfWidth + width),
                y: min(max(point.y, y - halfHeight), y - halfHeight + height)
            ))
        }
    }

    /// The highest point a leaf draws, from its parent's centre.
    var top: Double? { outline.map(\.y).min() }
    /// The lowest.
    var bottom: Double? { outline.map(\.y).max() }
}
