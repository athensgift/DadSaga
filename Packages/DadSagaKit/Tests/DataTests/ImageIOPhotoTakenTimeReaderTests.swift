import CoreGraphics
import Foundation
import ImageIO
import Testing
import UniformTypeIdentifiers
@testable import Data

/// When a photo was taken, from its own metadata (ADR-0101).
@Suite("ImageIOPhotoTakenTimeReader")
struct ImageIOPhotoTakenTimeReaderTests {
    let sut = ImageIOPhotoTakenTimeReader()

    /// A small JPEG carrying the given EXIF and TIFF dates.
    func jpeg(exif: String? = nil, offset: String? = nil, tiff: String? = nil) throws -> Data {
        let context = try #require(CGContext(
            data: nil, width: 4, height: 4, bitsPerComponent: 8, bytesPerRow: 0,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
        ))
        let image = try #require(context.makeImage())
        let data = NSMutableData()
        let destination = try #require(
            CGImageDestinationCreateWithData(data, UTType.jpeg.identifier as CFString, 1, nil)
        )
        var exifProperties: [CFString: Any] = [:]
        if let exif { exifProperties[kCGImagePropertyExifDateTimeOriginal] = exif }
        if let offset { exifProperties[kCGImagePropertyExifOffsetTimeOriginal] = offset }
        var properties: [CFString: Any] = [:]
        if !exifProperties.isEmpty { properties[kCGImagePropertyExifDictionary] = exifProperties }
        // With its maker, as a camera writes it: ImageIO leaves out a TIFF dictionary holding the date alone.
        if let tiff {
            properties[kCGImagePropertyTIFFDictionary] = [kCGImagePropertyTIFFDateTime: tiff, kCGImagePropertyTIFFMake: "Camera"]
        }
        CGImageDestinationAddImage(destination, image, properties as CFDictionary)
        #expect(CGImageDestinationFinalize(destination))
        return data as Data
    }

    let time = DateComponents(year: 2026, month: 3, day: 14, hour: 18, minute: 5, second: 12)

    @Test("Given a photo with EXIF's original time, when read, then it is that wall clock, offset or not")
    func readsExif() async throws {
        #expect(await sut.takenTime(of: try jpeg(exif: "2026:03:14 18:05:12")) == time)
        #expect(await sut.takenTime(of: try jpeg(exif: "2026:03:14 18:05:12", offset: "+13:00")) == time)
    }

    @Test("Given a photo with TIFF's time only, when read, then it is TIFF's; with both, EXIF's")
    func fallsBackToTiff() async throws {
        #expect(await sut.takenTime(of: try jpeg(tiff: "2026:03:14 18:05:12")) == time)
        #expect(await sut.takenTime(of: try jpeg(exif: "2026:03:14 18:05:12", tiff: "2020:01:01 00:00:00")) == time)
    }

    @Test("Given a photo with a blank, zero or no time, or data that isn't an image, when read, then there is none")
    func noTime() async throws {
        #expect(await sut.takenTime(of: try jpeg(exif: "0000:00:00 00:00:00")) == nil)
        #expect(await sut.takenTime(of: try jpeg(exif: "    :  :     :  :  ")) == nil)
        #expect(await sut.takenTime(of: try jpeg()) == nil)
        #expect(await sut.takenTime(of: Data([1, 2, 3])) == nil)
    }

    @Test("Given a written time, when parsed, then only EXIF's exact form is a time")
    func parsesOnlyTheExactForm() {
        #expect(ImageIOPhotoTakenTimeReader.components("2026:03:14 18:05:12") == time)
        #expect(ImageIOPhotoTakenTimeReader.components("2026-03-14 18:05:12") == nil)
        #expect(ImageIOPhotoTakenTimeReader.components("2026:3:14 18:05:12") == nil)
        #expect(ImageIOPhotoTakenTimeReader.components("2026:03:14") == nil)
    }
}
