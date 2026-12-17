import HeroArt
import SwiftUI

/// Back to front: the shadows on the wall, the child, its bed, and the toys with the light.
struct TheatreNight: View {
    let cast: WhyCast
    let theatre: Theatre
    let room: Room

    var body: some View {
        ZStack {
            TheatreWall(theatre: theatre, room: room)
            Child(cast: cast, theatre: theatre, room: room)
            Bed(room: room).equatable()
            TheatreFloor(theatre: theatre, room: room)
        }
        .allowsHitTesting(false)
    }
}

private struct Child: View {
    let cast: WhyCast
    let theatre: Theatre
    let room: Room

    var body: some View {
        WhyToyChild(cast: cast, pose: theatre.scene.child)
            .scaleEffect(1.7 * room.scale)
            .position(x: room.seat.x * room.scale, y: (room.seat.y - room.top) * room.scale)
    }
}
