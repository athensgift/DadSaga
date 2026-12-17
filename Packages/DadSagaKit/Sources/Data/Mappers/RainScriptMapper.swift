import Domain

extension RainScriptDTO {
    func toDomain() -> RainScript {
        RainScript(
            opening: opening.map { $0.toDomain() },
            refusals: [
                .palm: refusals.palm.map { $0.toDomain() },
                .head: refusals.head.map { $0.toDomain() },
                .noodle: refusals.noodle.map { $0.toDomain() },
                .elsewhere: refusals.elsewhere.map { $0.toDomain() },
                .coatStand: refusals.coatStand.map { $0.toDomain() }
            ],
            keptFeet: keptFeet.map { $0.toDomain() },
            chose: [
                .reach: chose.reach.map { $0.toDomain() },
                .onHand: chose.onHand.map { $0.toDomain() },
                .swap: chose.swap.map { $0.toDomain() },
                .oneOfEach: chose.oneOfEach.map { $0.toDomain() }
            ],
            bootsOn: bootsOn.map { $0.toDomain() },
            refusedHats: refusedHats.map { $0.toDomain() },
            bucketOn: bucketOn.map { $0.toDomain() },
            firstSplash: firstSplash.map { $0.toDomain() },
            goatWet: goatWet.map { $0.toDomain() },
            together: together.map { $0.toDomain() },
            preferredAnother: preferredAnother.map { $0.toDomain() },
            goatsTurn: goatsTurn.map { $0.toDomain() },
            closing: closing.map { $0.toDomain() }
        )
    }
}
