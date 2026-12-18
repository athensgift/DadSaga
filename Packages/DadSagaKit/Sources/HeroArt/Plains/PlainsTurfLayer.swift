import SwiftUI

/// One blade as the graphics processor gets it: twelve numbers, in the shader's order.
struct PlainsBladeInstance {
    var root, bend: SIMD2<Float>
    var height, width, dew, dice, tone, drop, tall, depth: Float
}

/// One oval: a petal, or a drop of dew in the air.
package struct PlainsOvalInstance {
    package var centre, half: SIMD2<Float>
    var turn, water: Float
    var spare = SIMD2<Float>.zero
    var color: SIMD4<Float>

    init(x: Double, y: Double, width: Double, height: Double, turn: Double, color: SIMD4<Float>, isWater: Bool = false) {
        centre = SIMD2(Float(x), Float(y))
        half = SIMD2(Float(width / 2), Float(height / 2))
        self.turn = Float(turn)
        water = isWater ? 1 : 0
        self.color = color
    }
}

/// The meadow's light, the same for every blade.
struct PlainsLight {
    var size = SIMD2<Float>.zero
    var sun = SIMD2<Float>.zero
    var hand = SIMD2<Float>.zero
    var patch = SIMD2<Float>.zero
    var top: Float = 0
    var high: Float = 0
    var handShown: Float = 0
    var handScale: Float = 1
    var patchShown: Float = 0
    var patchReach: Float = 1
    var time: Float = 0
    var pixel: Float = 1
}

#if canImport(UIKit)
import Metal
import QuartzCore
import UIKit

/// Thousands of blades in one drawing call: a `Canvas` fills each on its own, which took 50 ms a frame. It is drawn with the
/// same transaction as the SwiftUI views around it, so the child never slides on the grass.
struct PlainsTurfLayer: UIViewRepresentable {
    let blades: [PlainsBladeInstance]
    let ovals: [PlainsOvalInstance]
    let light: PlainsLight
    let passes: MetalPasses?

    func makeUIView(context: Context) -> PlainsTurfSurface { PlainsTurfSurface(isReady: passes != nil) }
    func updateUIView(_ view: PlainsTurfSurface, context: Context) { view.draw(blades, ovals, light, passes) }
}

final class PlainsTurfSurface: UIView {
    override static var layerClass: AnyClass { CAMetalLayer.self }
    private var metal: CAMetalLayer? { layer as? CAMetalLayer }
    private var smooth: (any MTLTexture)?

    init(isReady: Bool) {
        super.init(frame: .zero)
        isUserInteractionEnabled = false
        isOpaque = false
        // Over the plain lawn: at once where the shader is ready, else it comes up as it gets there.
        alpha = isReady ? 1 : 0
        metal?.device = MTLCreateSystemDefaultDevice()
        metal?.pixelFormat = MetalPasses.pixels
        metal?.colorspace = CGColorSpace(name: CGColorSpace.sRGB)
        metal?.isOpaque = false
        metal?.presentsWithTransaction = true
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Made in code only") }

    func draw(_ blades: [PlainsBladeInstance], _ ovals: [PlainsOvalInstance], _ light: PlainsLight, _ passes: MetalPasses?) {
        let scale = window?.screen.scale ?? 3, wide = bounds.width * scale, high = bounds.height * scale
        guard let metal, let passes, wide > 1, high > 1, light.size.x > 1 else { return }
        let device = passes.device, queue = passes.queue, pipelines = passes.pipelines
        if metal.device !== device { metal.device = device }
        metal.contentsScale = scale
        if metal.drawableSize != CGSize(width: wide, height: high) { metal.drawableSize = CGSize(width: wide, height: high) }
        guard let drawable = metal.nextDrawable(), let commands = queue.makeCommandBuffer() else { return }
        if smooth?.width != drawable.texture.width || smooth?.height != drawable.texture.height {
            let wanted = MTLTextureDescriptor.texture2DDescriptor(
                pixelFormat: .bgra8Unorm, width: drawable.texture.width, height: drawable.texture.height, mipmapped: false
            )
            wanted.textureType = .type2DMultisample
            wanted.sampleCount = 4
            wanted.usage = .renderTarget
            #if targetEnvironment(simulator)
            wanted.storageMode = .private
            #else
            wanted.storageMode = .memoryless
            #endif
            smooth = device.makeTexture(descriptor: wanted)
        }
        let pass = MTLRenderPassDescriptor()
        pass.colorAttachments[0].texture = smooth
        pass.colorAttachments[0].resolveTexture = drawable.texture
        pass.colorAttachments[0].loadAction = .clear
        pass.colorAttachments[0].clearColor = MTLClearColor(red: 0, green: 0, blue: 0, alpha: 0)
        pass.colorAttachments[0].storeAction = .multisampleResolve
        guard let encoder = commands.makeRenderCommandEncoder(descriptor: pass) else { return }
        var light = light
        light.pixel = light.size.x / Float(wide)
        encoder.setVertexBytes(&light, length: MemoryLayout<PlainsLight>.stride, index: 1)
        encoder.setFragmentBytes(&light, length: MemoryLayout<PlainsLight>.stride, index: 1)
        if !blades.isEmpty, let state = pipelines["blade"],
           let buffer = device.makeBuffer(bytes: blades, length: MemoryLayout<PlainsBladeInstance>.stride * blades.count) {
            encoder.setRenderPipelineState(state)
            encoder.setVertexBuffer(buffer, offset: 0, index: 0)
            encoder.drawPrimitives(type: .triangle, vertexStart: 0, vertexCount: 54, instanceCount: blades.count)
        }
        if !ovals.isEmpty, let state = pipelines["oval"],
           let buffer = device.makeBuffer(bytes: ovals, length: MemoryLayout<PlainsOvalInstance>.stride * ovals.count) {
            encoder.setRenderPipelineState(state)
            encoder.setVertexBuffer(buffer, offset: 0, index: 0)
            encoder.drawPrimitives(type: .triangle, vertexStart: 0, vertexCount: 6, instanceCount: ovals.count)
        }
        encoder.endEncoding()
        commands.commit()
        // With the transaction the views around it are in.
        commands.waitUntilScheduled()
        drawable.present()
        if alpha == 0 { UIView.animate(withDuration: 0.3) { self.alpha = 1 } }
    }
}
#endif
