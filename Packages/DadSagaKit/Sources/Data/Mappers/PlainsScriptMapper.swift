import Domain

extension PlainsScriptDTO {
    func toDomain() -> PlainsScript {
        PlainsScript(
            opening: opening.map { $0.toDomain() },
            ways: [
                .allFours: ways.allFours.map { $0.toDomain() },
                .twoFeet: ways.twoFeet.map { $0.toDomain() },
                .blanket: ways.blanket.map { $0.toDomain() }
            ],
            finds: [
                .stick: finds.stick.map { $0.toDomain() },
                .ant: finds.ant.map { $0.toDomain() },
                .shadow: finds.shadow.map { $0.toDomain() }
            ],
            surprises: [
                .onceRound: surprises.onceRound.map { $0.toDomain() },
                .drum: surprises.drum.map { $0.toDomain() },
                .lookBack: surprises.lookBack.map { $0.toDomain() }
            ],
            sat: sat.map { $0.toDomain() },
            hand: hand.map { $0.toDomain() },
            closing: closing.map { $0.toDomain() }
        )
    }
}
