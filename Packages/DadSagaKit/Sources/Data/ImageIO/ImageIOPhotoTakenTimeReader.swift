import Application
import Foundation
import ImageIO

/// Reads when a photo was taken from its metadata with ImageIO, on the device (ADR-0101). Only the properties are
/// read: the image itself is never decoded.
public struct ImageIOPhotoTakenTimeReader: PhotoTakenTimeReader {
    public init() {}

    @concurrent
    public func takenTime(of imageData: Data) async -> DateComponents? {
        let options = [kCGImageSourceShouldCache: false] as CFDictionary
        guard let source = CGImageSourceCreateWithData(imageData as CFData, options),
              CGImageSourceGetCount(source) > 0,
              let properties = CGImageSourceCopyPropertiesAtIndex(source, 0, options) as? [CFString: Any]
        else { return nil }
        let exif = properties[kCGImagePropertyExifDictionary] as? [CFString: Any]
        let tiff = properties[kCGImagePropertyTIFFDictionary] as? [CFString: Any]
        let written = [
            exif?[kCGImagePropertyExifDateTimeOriginal] as? String,
            tiff?[kCGImagePropertyTIFFDateTime] as? String
        ]
        return written.lazy.compactMap { $0.flatMap(Self.components) }.first
    }

    /// `yyyy:MM:dd HH:mm:ss`, exactly, as EXIF writes it; anything else, blanks and zeros included, is no time.
    static func components(_ text: String) -> DateComponents? {
        let parts = text.trimmingCharacters(in: .whitespaces).split(separator: " ")
        guard parts.count == 2 else { return nil }
        let day = parts[0].split(separator: ":", omittingEmptySubsequences: false)
        let clock = parts[1].split(separator: ":", omittingEmptySubsequences: false)
        let widths = [4, 2, 2, 2, 2, 2]
        let fields = day + clock
        guard fields.count == 6,
              zip(fields, widths).allSatisfy({ $0.count == $1 && $0.allSatisfy(\.isASCII) && $0.allSatisfy(\.isNumber) })
        else { return nil }
        let numbers = fields.compactMap { Int($0) }
        guard numbers.count == 6, numbers[0] > 0, numbers[1] > 0, numbers[2] > 0 else { return nil }
        return DateComponents(
            year: numbers[0], month: numbers[1], day: numbers[2],
            hour: numbers[3], minute: numbers[4], second: numbers[5]
        )
    }
}
