import Foundation
import Testing

/// The fixtures recorded once, at the first App Store release, for the build submitted for review (ADR-0060 §5). Each
/// recorder runs only when its variable is `1`, and refuses to write over a fixture that is already there: a recorded
/// fixture is never recorded again (ADR-0026 §2, ADR-0057 §4).
enum FixtureRecorder {
    /// The version and build the record is made for, as the app writes it in a copy's manifest.
    static let build = "1.0.0 (3)"

    static func isOn(_ variable: String) -> Bool {
        ProcessInfo.processInfo.environment[variable] == "1"
    }

    struct AlreadyRecorded: Error, CustomStringConvertible {
        let url: URL
        var description: String { "\(url.lastPathComponent) is recorded and is never recorded again" }
    }

    /// Throws when `url` exists, so a fixture written once is never written over.
    static func refuseIfRecorded(_ url: URL) throws {
        guard !FileManager.default.fileExists(atPath: url.path) else { throw AlreadyRecorded(url: url) }
    }
}
