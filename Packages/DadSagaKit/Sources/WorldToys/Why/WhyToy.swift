#if os(iOS)
import DesignSystem
import HeroArt
import SwiftUI

struct WhyToy: View {
    let cast: WhyCast
    @State private var theatre = Theatre()

    var body: some View {
        ToyScreen(
            toy: theatre, height: 1, place: { Room($1).place($0) },
            backdrop: { RoomBackdrop(room: Room($0.size)).equatable() },
            picture: { stage in
                TheatreNight(cast: cast, theatre: theatre, room: Room(stage.size))
                    .onChange(of: stage.size, initial: true) { if stage.width > 0 { theatre.room = Room(stage.size) } }
            },
            front: { EmptyView() }
        )
        .background(Color(rgb: 0x171733))
    }
}
#endif
