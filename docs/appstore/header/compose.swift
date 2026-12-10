import AppKit
let space = CGColorSpace(name: CGColorSpace.sRGB)!
func col(_ h: UInt32, _ a: CGFloat = 1) -> CGColor { CGColor(colorSpace: space, components: [CGFloat(h>>16&255)/255, CGFloat(h>>8&255)/255, CGFloat(h&255)/255, a])! }
func trim(_ i: CGImage) -> CGImage {
    let w = i.width, h = i.height
    let c = CGContext(data: nil, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w*4, space: space, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
    c.draw(i, in: CGRect(x: 0, y: 0, width: w, height: h))
    let p = c.data!.bindMemory(to: UInt8.self, capacity: w*h*4)
    var x0 = w, y0 = h, x1 = 0, y1 = 0
    for y in 0..<h { for x in 0..<w where p[(y*w+x)*4+3] > 8 { x0 = min(x0,x); x1 = max(x1,x); y0 = min(y0,y); y1 = max(y1,y) } }
    return i.cropping(to: CGRect(x: x0, y: y0, width: x1-x0+1, height: y1-y0+1))!
}
let fam = trim(NSBitmapImageRep(data: try! Data(contentsOf: URL(fileURLWithPath: "family.png")))!.cgImage!)
let W: CGFloat = 5244, H: CGFloat = 2950
for (loc, title, line) in [("en-US", "DadSaga", "You're the hero.\nReal life is the adventure."),
                           ("el", "DadSaga", "Εσύ είσαι ο ήρωας,\nη ζωή η περιπέτεια.")] {
    let c = CGContext(data: nil, width: Int(W), height: Int(H), bitsPerComponent: 8, bytesPerRow: 0, space: space, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
    c.interpolationQuality = .high
    c.drawLinearGradient(CGGradient(colorsSpace: space, colors: [col(0x5D79EE), col(0x2E45B0)] as CFArray, locations: [0,1])!, start: CGPoint(x: 0, y: H), end: CGPoint(x: W*0.35, y: 0), options: [.drawsBeforeStartLocation, .drawsAfterEndLocation])
    // soft circles, as on the screenshots
    c.setFillColor(col(0xFFFFFF, 0.06))
    c.fillEllipse(in: CGRect(x: W*0.60, y: H*0.05, width: H*0.95, height: H*0.95))
    c.fillEllipse(in: CGRect(x: -H*0.25, y: H*0.55, width: H*0.8, height: H*0.8))
    c.setFillColor(col(0xFFFFFF, 0.04))
    c.fillEllipse(in: CGRect(x: W*0.38, y: -H*0.45, width: H*0.9, height: H*0.9))
    // the family, right of centre, standing on a soft light
    let fh = H * 0.70, fw = fh * CGFloat(fam.width) / CGFloat(fam.height)
    let fx = W * 0.585, fy = H * 0.13
    c.draw(fam, in: CGRect(x: fx, y: fy, width: fw, height: fh))
    // the words, left of centre
    NSGraphicsContext.current = NSGraphicsContext(cgContext: c, flipped: false)
    func font(_ s: CGFloat, _ w: NSFont.Weight) -> NSFont { NSFont(descriptor: NSFont.systemFont(ofSize: s, weight: w).fontDescriptor.withDesign(.rounded)!, size: s)! }
    let right = NSMutableParagraphStyle(); right.alignment = .left; right.lineHeightMultiple = 0.95
    let t = NSAttributedString(string: title, attributes: [.font: font(H*0.15, .heavy), .foregroundColor: NSColor.white, .paragraphStyle: right])
    let l = NSAttributedString(string: line, attributes: [.font: font(H*0.072, .semibold), .foregroundColor: NSColor(white: 1, alpha: 0.92), .paragraphStyle: right])
    let tx = W * 0.15
    let ts = t.size(), ls = l.size()
    let block = ts.height + H*0.03 + ls.height, top = H/2 + block/2
    t.draw(at: CGPoint(x: tx, y: top - ts.height))
    l.draw(at: CGPoint(x: tx + H*0.008, y: top - ts.height - H*0.03 - ls.height))
    let out = NSBitmapImageRep(cgImage: c.makeImage()!).representation(using: .jpeg, properties: [.compressionFactor: 0.92])!
    try! out.write(to: URL(fileURLWithPath: "header-\(loc).jpg"))
}
