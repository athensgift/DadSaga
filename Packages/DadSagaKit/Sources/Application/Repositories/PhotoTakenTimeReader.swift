import Foundation

/// Port for when a photo was taken, read from the image's own metadata on the device (ADR-0101): no photo-library
/// permission, nothing stored or sent.
public protocol PhotoTakenTimeReader: Sendable {
    /// The wall-clock time the image says it was taken, as written, with no zone: EXIF `DateTimeOriginal`, else TIFF
    /// `DateTime`. `nil` when it says none, or the data isn't an image.
    func takenTime(of imageData: Data) async -> DateComponents?
}
