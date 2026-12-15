import Foundation

/// Draws a saga film from its script and writes it to a file (ADR-0036 §5). The view model holds this protocol, so
/// it needs neither SwiftUI nor AVFoundation; `SagaFilmRenderer` is the implementation.
public protocol SagaFilmRendering: Sendable {
    /// Writes the film to a temporary file in a folder of its own and returns it; no other film is touched. Whoever
    /// asked for it deletes it with `discard(_:)`. Cancelling the calling task stops it with `CancellationError` and
    /// leaves no file.
    ///
    /// - Parameter progress: rising, and 1 once the file is complete; called on the main actor, in order, and never
    ///   after this returns or throws.
    func render(_ script: SagaFilmScript, progress: @escaping @MainActor @Sendable (Double) -> Void) async throws -> URL

    /// Deletes a film `render` returned, with its folder, and no other: another sheet may hold or be making one
    /// (ADR-0130). Never fails.
    func discard(_ film: URL) async
}
