import Metal
import os

/// A toy's shader, compiled on the phone once for every launch and never on the main thread (ADR-0146 §5). Until it is
/// ready, and for good if it can't be compiled, `pipelines` is `nil` and the toy draws its picture without it.
@MainActor
package final class ToyShader {
    /// One way of drawing with the shader: its two functions, and how what they draw goes on the picture.
    package struct Pass: Sendable {
        let name, vertex, fragment: String
        let samples: Int
        /// Over what is there already, its colours multiplied by its opacity; otherwise in its place.
        let isBlended: Bool

        package init(_ name: String, vertex: String, fragment: String, samples: Int = 1, isBlended: Bool = false) {
            self.name = name
            self.vertex = vertex
            self.fragment = fragment
            self.samples = samples
            self.isBlended = isBlended
        }
    }

    package nonisolated static let pixels = MTLPixelFormat.bgra8Unorm

    package let device = MTLCreateSystemDefaultDevice()
    package let queue: (any MTLCommandQueue)?
    /// Each pass by its name: all of them or none.
    package private(set) var pipelines: [String: any MTLRenderPipelineState]?

    private let source: String
    private let passes: [Pass]
    private var compiling: Task<Void, Never>?

    package init(source: String, passes: [Pass]) {
        self.source = source
        self.passes = passes
        queue = device?.makeCommandQueue()
    }

    /// Starts the compiling, the first time.
    package func warmUp() { _ = started() }

    /// Waits until it is compiled, or has failed.
    package func compile() async { await started().value }

    private func started() -> Task<Void, Never> {
        if let compiling { return compiling }
        let task = Task { pipelines = await made() }
        compiling = task
        return task
    }

    private func made() async -> [String: any MTLRenderPipelineState]? {
        guard let device else { return nil }
        do {
            let library = try await device.makeLibrary(source: source, options: nil)
            var made: [String: any MTLRenderPipelineState] = [:]
            for pass in passes {
                made[pass.name] = try await device.makeRenderPipelineState(descriptor: Self.descriptor(pass, library))
            }
            return made
        } catch {
            Logger(subsystem: "DadSaga", category: "toys").error("A toy's shader doesn't compile: \(error)")
            return nil
        }
    }

    nonisolated private static func descriptor(
        _ pass: Pass, _ library: any MTLLibrary
    ) -> sending MTLRenderPipelineDescriptor {
        let wanted = MTLRenderPipelineDescriptor()
        wanted.vertexFunction = library.makeFunction(name: pass.vertex)
        wanted.fragmentFunction = library.makeFunction(name: pass.fragment)
        wanted.rasterSampleCount = pass.samples
        let color = wanted.colorAttachments[0]
        color?.pixelFormat = pixels
        guard pass.isBlended else { return wanted }
        color?.isBlendingEnabled = true
        color?.sourceRGBBlendFactor = .one
        color?.sourceAlphaBlendFactor = .one
        color?.destinationRGBBlendFactor = .oneMinusSourceAlpha
        color?.destinationAlphaBlendFactor = .oneMinusSourceAlpha
        return wanted
    }
}
