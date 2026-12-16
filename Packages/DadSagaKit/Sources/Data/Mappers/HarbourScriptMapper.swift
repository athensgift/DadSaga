import Domain

extension HarbourScriptDTO {
    func toDomain() -> HarbourScript {
        HarbourScript(
            opening: opening.map { $0.toDomain() },
            openingBorn: openingBorn.map { $0.toDomain() },
            crate: crate.map { $0.toDomain() },
            choosing: choosing.map { $0.toDomain() },
            gently: gently.map { $0.toDomain() },
            seat: seat.toDomain(),
            cot: cot.toDomain(),
            lamp: lamp.toDomain(),
            song: song.toDomain(),
            sea: sea.map { $0.toDomain() },
            closing: closing.map { $0.toDomain() }
        )
    }
}

private extension HarbourScriptDTO.Seat {
    func toDomain() -> HarbourScript.Seat {
        HarbourScript.Seat(
            start: start.map { $0.toDomain() },
            gull: gull.map { $0.toDomain() },
            lowered: lowered.map { $0.toDomain() },
            straightened: straightened.map { $0.toDomain() },
            buckled: buckled.map { $0.toDomain() },
            liftedOut: liftedOut.map { $0.toDomain() }
        )
    }
}

private extension HarbourScriptDTO.Cot {
    func toDomain() -> HarbourScript.Cot {
        HarbourScript.Cot(
            start: start.map { $0.toDomain() },
            gifts: [
                .pillow: gifts.pillow.map { $0.toDomain() },
                .duvet: gifts.duvet.map { $0.toDomain() },
                .bumper: gifts.bumper.map { $0.toDomain() },
                .nest: gifts.nest.map { $0.toDomain() },
                .wedge: gifts.wedge.map { $0.toDomain() },
                .rabbit: gifts.rabbit.map { $0.toDomain() },
                .whale: gifts.whale.map { $0.toDomain() }
            ],
            mattress: mattress.map { $0.toDomain() },
            turnedDown: turnedDown.map { $0.toDomain() }
        )
    }
}

private extension HarbourScriptDTO.Lamp {
    func toDomain() -> HarbourScript.Lamp {
        HarbourScript.Lamp(
            start: start.map { $0.toDomain() },
            helpers: [
                .food: food.map { $0.toDomain() },
                .roughHours: roughHours.map { $0.toDomain() },
                .knowsBabies: knowsBabies.map { $0.toDomain() }
            ]
        )
    }
}

private extension HarbourScriptDTO.Song {
    func toDomain() -> HarbourScript.Song {
        HarbourScript.Song(
            start: start.map { $0.toDomain() }, verse: verse.map { $0.toDomain() }, chorus: chorus.map { $0.toDomain() }
        )
    }
}
