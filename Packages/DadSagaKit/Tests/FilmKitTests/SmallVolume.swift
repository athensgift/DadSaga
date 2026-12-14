#if os(macOS)
import Foundation

/// A real disk, a few megabytes big, mounted for one test: the only way to see what `AVAssetWriter` does when the disk
/// fills under it, which no fake can tell. Made with `hdiutil`, which the Mac running the tests has; `fill(leaving:)`
/// takes the free space down to what the test needs. Its verbs print a deprecation warning on macOS 27, pointing to
/// `diskutil image`, which makes no HFS+ volume: if these tests stop mounting on a later macOS, that is why.
struct SmallVolume {
    let root: URL
    private let base: URL

    static func mount(megabytes: Int = 8) throws -> SmallVolume {
        let base = FileManager.default.temporaryDirectory.appending(path: "filmkit-volume-\(UUID().uuidString)")
        let image = base.appending(path: "volume.dmg")
        let root = base.appending(path: "mount")
        do {
            try FileManager.default.createDirectory(at: root, withIntermediateDirectories: true)
            try run("create", "-size", "\(megabytes)m", "-fs", "HFS+", "-volname", "FilmKitTest", "-layout", "NONE", image.path)
            try run("attach", "-nobrowse", "-noautoopen", "-mountpoint", root.path, image.path)
        } catch {
            try? FileManager.default.removeItem(at: base)
            throw error
        }
        return SmallVolume(root: root, base: base)
    }

    /// Room left for files, as the volume counts it now: asked of the file system each time, because a URL's resource
    /// values keep the first answer.
    var freeBytes: Int {
        get throws {
            (try FileManager.default.attributesOfFileSystem(forPath: root.path)[.systemFreeSize] as? NSNumber)?.intValue ?? 0
        }
    }

    /// What the test's code left on the volume: everything but the filler and the file system's own hidden files.
    var leftovers: [String] {
        get throws {
            try FileManager.default.contentsOfDirectory(atPath: root.path)
                .filter { !$0.hasPrefix("filler-") && !$0.hasPrefix(".") }
        }
    }

    /// `leftovers` once the writer has tidied up: it deletes a small file of its own, `<film>.sb-…`, a moment after it
    /// stops, whether the film was finished, cancelled or failed.
    func leftoversOnceSettled() async throws -> [String] {
        let clock = ContinuousClock()
        let deadline = clock.now + .seconds(5)
        while try !leftovers.isEmpty, clock.now < deadline {
            try await Task.sleep(for: .milliseconds(100))
        }
        return try leftovers
    }

    /// Writes a file that leaves about `bytes` free: to the block, as the file system rounds what it gives out.
    func fill(leaving bytes: Int) throws {
        let filler = root.appending(path: "filler-\(UUID().uuidString)")
        try Data(count: max(0, try freeBytes - bytes)).write(to: filler)
    }

    /// Unmounts the volume, by force if a plain detach is refused, and deletes its image once it is no longer mounted.
    /// `force` skips the plain try, for a test that pulls the disk out from under an open file.
    func eject(force: Bool = false) {
        let detached = (!force && (try? Self.run("detach", root.path, "-quiet")) != nil)
            || (try? Self.run("detach", root.path, "-quiet", "-force")) != nil
        if detached {
            try? FileManager.default.removeItem(at: base)
        }
    }

    private static func run(_ arguments: String...) throws {
        try run(arguments)
    }

    private static func run(_ arguments: [String]) throws {
        let process = Process()
        process.executableURL = URL(filePath: "/usr/bin/hdiutil")
        process.arguments = arguments
        let errors = Pipe()
        process.standardOutput = FileHandle.nullDevice
        process.standardError = errors
        try process.run()
        let said = String(bytes: errors.fileHandleForReading.readDataToEndOfFile(), encoding: .utf8) ?? ""
        process.waitUntilExit()
        guard process.terminationStatus == 0 else {
            throw CocoaError(.executableLoad, userInfo: [
                NSDebugDescriptionErrorKey: "hdiutil \(arguments.joined(separator: " ")): \(said)"
            ])
        }
    }
}
#endif
