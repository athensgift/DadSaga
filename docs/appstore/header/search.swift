// The search results tile (3840 × 2560): the line on the left, two real screens in phones on the right.
import AppKit
let space = CGColorSpace(name: CGColorSpace.sRGB)!
func col(_ h: UInt32, _ a: CGFloat = 1) -> CGColor { CGColor(colorSpace: space, components: [CGFloat(h>>16&255)/255, CGFloat(h>>8&255)/255, CGFloat(h&255)/255, a])! }
let shots = CommandLine.arguments[1]  // docs/appstore/screenshots
let W: CGFloat = 3840, H: CGFloat = 2560
func phone(_ c: CGContext, _ img: CGImage, center: CGPoint, height: CGFloat, angle: CGFloat) {
    let w = height * CGFloat(img.width) / CGFloat(img.height), bezel = w * 0.028, r = w * 0.145
    c.saveGState()
    c.translateBy(x: center.x, y: center.y); c.rotate(by: angle)
    let screen = CGRect(x: -w/2, y: -height/2, width: w, height: height)
    c.setShadow(offset: CGSize(width: 0, height: -w*0.03), blur: w*0.12, color: col(0, 0.4))
    c.addPath(CGPath(roundedRect: screen.insetBy(dx: -bezel, dy: -bezel), cornerWidth: r+bezel, cornerHeight: r+bezel, transform: nil))
    c.setFillColor(col(0x15161C)); c.fillPath()
    c.setShadow(offset: .zero, blur: 0, color: nil)
    c.addPath(CGPath(roundedRect: screen, cornerWidth: r, cornerHeight: r, transform: nil)); c.clip()
    c.draw(img, in: screen)
    let s = height / 2622, pw = 375*s, ph = 110*s
    let pill = CGRect(x: -pw/2, y: screen.maxY - 42*s - ph, width: pw, height: ph)
    c.addPath(CGPath(roundedRect: pill, cornerWidth: ph/2, cornerHeight: ph/2, transform: nil)); c.setFillColor(col(0)); c.fillPath()
    c.restoreGState()
}
for (loc, line) in [("en-US", "You're\nthe hero.\nReal life is\nthe adventure."), ("el", "Εσύ είσαι\nο ήρωας,\nη ζωή η\nπεριπέτεια.")] {
    let c = CGContext(data: nil, width: Int(W), height: Int(H), bitsPerComponent: 8, bytesPerRow: 0, space: space, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
    c.interpolationQuality = .high
    c.drawLinearGradient(CGGradient(colorsSpace: space, colors: [col(0x5D79EE), col(0x2E45B0)] as CFArray, locations: [0,1])!, start: CGPoint(x: 0, y: H), end: CGPoint(x: W*0.4, y: 0), options: [.drawsBeforeStartLocation, .drawsAfterEndLocation])
    c.setFillColor(col(0xFFFFFF, 0.06))
    c.fillEllipse(in: CGRect(x: W*0.55, y: H*0.25, width: H*1.0, height: H*1.0))
    c.fillEllipse(in: CGRect(x: -H*0.3, y: -H*0.35, width: H*0.8, height: H*0.8))
    let load = { (n: String) in NSBitmapImageRep(data: try! Data(contentsOf: URL(fileURLWithPath: "\(shots)/\(loc)/iphone-medium-1206x2622/\(n).jpg")))!.cgImage! }
    phone(c, load("05-first"), center: CGPoint(x: W*0.75, y: H*0.48), height: H*0.74, angle: -0.07)
    phone(c, load("01-home"), center: CGPoint(x: W*0.61, y: H*0.50), height: H*0.80, angle: 0.035)
    NSGraphicsContext.current = NSGraphicsContext(cgContext: c, flipped: false)
    // Apple's safe area for search results: 2168 × 1030 in the middle. The words stay inside it; the phones may run past.
    let safe = CGRect(x: (W - 2168) / 2, y: (H - 1030) / 2, width: 2168, height: 1030)
    let p = NSMutableParagraphStyle(); p.lineHeightMultiple = 0.95
    var size: CGFloat = 220, t = NSAttributedString()
    repeat {
        let f = NSFont(descriptor: NSFont.systemFont(ofSize: 10, weight: .bold).fontDescriptor.withDesign(.rounded)!, size: size)!
        t = NSAttributedString(string: line, attributes: [.font: f, .foregroundColor: NSColor.white, .paragraphStyle: p])
        size -= 4
    } while t.size().width > safe.width * 0.46 || t.size().height > safe.height
    t.draw(at: CGPoint(x: safe.minX, y: safe.midY - t.size().height / 2))
    try! NSBitmapImageRep(cgImage: c.makeImage()!).representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: "search-\(loc).png"))
}
