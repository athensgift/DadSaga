import SwiftUI

/// A canvas in the room's units.
struct RoomCanvas: View {
    let room: Room
    let draw: (inout GraphicsContext) -> Void

    var body: some View {
        Canvas { context, _ in
            context.scaleBy(x: room.scale, y: room.scale)
            context.translateBy(x: 0, y: -room.top)
            draw(&context)
        }
    }
}
