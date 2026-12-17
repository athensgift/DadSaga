import HeroArt
import Metal
import QuartzCore
import SwiftUI

/// One light in the harbour, as the water and the air see it.
struct SeaLight {
    /// Where it is, where the water under it begins, and how far it shines.
    var place: SIMD4<Float>
    /// Its colour, and 0 to 1 how much it is lit.
    var color: SIMD4<Float>

    init(_ point: CGPoint, foot: Double, reach: Double, color: SIMD3<Float> = [1, 0.74, 0.36], level: Double) {
        place = [Float(point.x), Float(point.y), Float(foot), Float(reach)]
        self.color = [color.x, color.y, color.z, Float(level)]
    }
}

struct SeaLook {
    var size = SIMD2<Float>.zero, texels = SIMD2<Float>.zero
    var finger = SIMD4<Float>.zero, hint = SIMD4<Float>.zero, beam = SIMD4<Float>.zero
    var horizon: Float = 0, time: Float = 0, night: Float = 0, unit: Float = 1
    var cell: Float = 1, count: Float = 0, turn: Float = 0, spare: Float = 0
}

/// The sky, the hills and the water, drawn by the phone's graphics for every point of the screen.
@MainActor
final class SeaPainter {
    let layer = CAMetalLayer()
    private let shader = ToyShader.sea
    private var surfaces: [any MTLTexture] = []
    private var turn = 0
    private var texels: [SIMD4<Float16>] = []
    private static let fadeSeconds = 0.3
    private var firstDrawn: CFTimeInterval?

    /// It has faded in over all of the picture: nothing under it is seen any more.
    var coversAll: Bool { firstDrawn.map { CACurrentMediaTime() - $0 > Self.fadeSeconds + 0.1 } ?? false }

    init() {
        layer.device = shader.device
        layer.pixelFormat = ToyShader.pixels
        layer.colorspace = CGColorSpace(name: CGColorSpace.sRGB)
        layer.isOpaque = true
        layer.opacity = 0
        layer.framebufferOnly = true
        layer.allowsNextDrawableTimeout = true
        shader.warmUp()
    }

    func draw(_ sea: Sea, look: SeaLook, lights: [SeaLight]) {
        guard let pipeline = shader.pipelines?["sea"], let device = shader.device, sea.rows > 2, layer.bounds.width > 0
        else { return }
        // All of it is soft: two dots a point are enough.
        let dots = CGSize(width: (layer.bounds.width * 2).rounded(), height: (layer.bounds.height * 2).rounded())
        if layer.drawableSize != dots { layer.drawableSize = dots }
        if surfaces.first?.width != sea.columns || surfaces.first?.height != sea.rows {
            let description = MTLTextureDescriptor.texture2DDescriptor(
                pixelFormat: .rgba16Float, width: sea.columns, height: sea.rows, mipmapped: false
            )
            description.usage = .shaderRead
            description.storageMode = .shared
            surfaces = (0..<4).compactMap { _ in device.makeTexture(descriptor: description) }
            texels = .init(repeating: .zero, count: sea.columns * sea.rows)
        }
        guard surfaces.count == 4, let drawable = layer.nextDrawable(), let buffer = shader.queue?.makeCommandBuffer()
        else { return }
        turn = (turn + 1) % 4
        let surface = surfaces[turn]
        texels.withUnsafeMutableBufferPointer { texels in
            guard let start = texels.baseAddress else { return }
            sea.write(to: start)
            surface.replace(
                region: MTLRegionMake2D(0, 0, sea.columns, sea.rows), mipmapLevel: 0, withBytes: start,
                bytesPerRow: sea.columns * MemoryLayout<SIMD4<Float16>>.stride
            )
        }
        let pass = MTLRenderPassDescriptor()
        pass.colorAttachments[0].texture = drawable.texture
        pass.colorAttachments[0].loadAction = .dontCare
        pass.colorAttachments[0].storeAction = .store
        guard let encoder = buffer.makeRenderCommandEncoder(descriptor: pass) else { return }
        var look = look
        look.count = Float(lights.count)
        encoder.setRenderPipelineState(pipeline)
        encoder.setFragmentBytes(&look, length: MemoryLayout<SeaLook>.stride, index: 0)
        encoder.setFragmentBytes(lights, length: max(1, lights.count) * MemoryLayout<SeaLight>.stride, index: 1)
        encoder.setFragmentTexture(surface, index: 0)
        encoder.drawPrimitives(type: .triangle, vertexStart: 0, vertexCount: 3)
        encoder.endEncoding()
        buffer.present(drawable)
        buffer.commit()
        // It comes up softly, once there is something to see.
        guard firstDrawn == nil else { return }
        firstDrawn = CACurrentMediaTime()
        CATransaction.begin()
        CATransaction.setAnimationDuration(Self.fadeSeconds)
        layer.opacity = 1
        CATransaction.commit()
    }
}

#if os(iOS)
import UIKit

struct SeaView: UIViewRepresentable {
    let painter: SeaPainter

    func makeUIView(context: Context) -> Holder { Holder(painter.layer) }
    func updateUIView(_ view: Holder, context: Context) {}

    final class Holder: UIView {
        private let sea: CALayer

        init(_ sea: CALayer) {
            self.sea = sea
            super.init(frame: .zero)
            isUserInteractionEnabled = false
            layer.addSublayer(sea)
        }

        @available(*, unavailable) required init?(coder: NSCoder) { nil }

        override func layoutSubviews() {
            super.layoutSubviews()
            CATransaction.begin()
            CATransaction.setDisableActions(true)
            sea.frame = bounds
            CATransaction.commit()
        }
    }
}
#endif
