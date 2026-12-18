import CoreGraphics

/// Where a toy's picture stands on its screen, from the top.
enum ToyStage {
    /// `height`: how much of an upright screen the picture takes. Below it is room for the thumb, and on its side nearly all
    /// of the screen is the picture's. A picture that fills the screen (1) fills it at every size, to every edge.
    static func frame(in size: CGSize, height: Double) -> CGRect {
        let share = height >= 1 ? 1 : size.width > size.height ? 0.97 : height
        return CGRect(x: 0, y: 0, width: size.width, height: size.height * share)
    }
}
