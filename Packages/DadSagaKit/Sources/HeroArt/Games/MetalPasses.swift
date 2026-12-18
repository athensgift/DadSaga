import Metal

/// What a picture drawn with Metal is given once its shader is compiled: the toys compile it (ADR-0146 §2, §5), and a
/// picture never waits for it.
package struct MetalPasses {
    /// The drawable's pixels, which the passes are compiled for.
    package static let pixels = MTLPixelFormat.bgra8Unorm

    package let device: any MTLDevice
    package let queue: any MTLCommandQueue
    /// Each pass by its name.
    package let pipelines: [String: any MTLRenderPipelineState]

    package init(device: any MTLDevice, queue: any MTLCommandQueue, pipelines: [String: any MTLRenderPipelineState]) {
        self.device = device
        self.queue = queue
        self.pipelines = pipelines
    }
}
