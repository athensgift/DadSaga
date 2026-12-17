import DesignSystem

/// The child's own head, hair and face as `ChildFigureArt` draws them, for a game that gives it another body (ADR-0136 §1).
/// The middle of the head is at zero, in the units of its stage.
enum GameChildHead {
    /// What is taken from the child's own drawing. `hairBehind` is there only for the hair that has it.
    static let reliedOn = ["head", "hair", "face"]
    static let reliedOnFace = ["eye.left", "eye.right", "blush.left", "blush.right", "mouth"]

    /// - Parameter look: where it looks, -1 to 1 across, and up (-1) or down (1).
    static func parts( // swiftlint:disable:this function_parameter_count
        stage: ChildAvatar.Stage, gender: ChildAvatar.Gender, skin: AvatarSkin, features: ChildFeatures, look: ArtVector,
        isLaughing: Bool, idle: HeroPose
    ) -> [ArtNode] {
        let figure = ChildFigureArt.figure(
            stage: stage, gender: gender, skin: skin, traits: .smile, features: features, pose: idle, isCheering: false
        )
        let child = figure.children.first { $0.part == "child" }?.children ?? []
        return child.filter { $0.part == "hairBehind" || reliedOn.contains($0.part) }.map { part in
            let part = part.placed(part.part)
            return part.part == "face" ? looking(part, look, isLaughing: isLaughing) : part
        }
    }

    /// The face moved to where it looks, a little narrower, so that it stays on the round head.
    private static func looking(_ face: ArtNode, _ look: ArtVector, isLaughing: Bool) -> ArtNode {
        var face = face
        let across = min(1, max(-1, look.x)), down = min(1, max(-1, look.y))
        face.scale = ArtScale(x: 1 - 0.16 * abs(across), y: 1)
        face.offset = ArtVector(x: 5 * across, y: 3.5 * down)
        guard isLaughing else { return face }
        return face.replacing(["mouth"]) { mouth in
            var mouth = mouth
            mouth.content = .shape(.mouth(openness: 0.85), size: ArtSize(width: 10, height: 7), paint: .solid(.ink(.ink, 0.85)))
            return mouth
        }
    }
}
