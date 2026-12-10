// Draws the App Store images: a real screenshot on a coloured background under a short line.
// usage: frame <screenshots dir> <output dir>
import AppKit

struct Shot { let name: String, en: String, el: String, top: UInt32, bottom: UInt32 }
let shots: [String: Shot] = Dictionary(uniqueKeysWithValues: [
    Shot(name: "home", en: "You're the hero.\nReal life is the adventure.", el: "Εσύ είσαι ο ήρωας,\nη ζωή η περιπέτεια", top: 0x5470E8, bottom: 0x3048B8),
    Shot(name: "boss", en: "Calm guides\nfor the hard days", el: "Ήρεμοι οδηγοί\nγια τα δύσκολα", top: 0xD9602C, bottom: 0xA23206),
    Shot(name: "first", en: "Keep every first\nwith a photo", el: "Κράτα κάθε πρώτη φορά\nμε μια φωτογραφία", top: 0xC98208, bottom: 0x875700),
    Shot(name: "quest", en: "Real-life quests\nwith practical tips", el: "Αληθινές αποστολές\nμε πρακτικές συμβουλές", top: 0x1C8FA0, bottom: 0x0B5F70),
    Shot(name: "title", en: "New titles\nfor what you do", el: "Νέοι τίτλοι\nγια όσα κάνεις", top: 0x12906A, bottom: 0x04583F),
    Shot(name: "timeline", en: "Your saga,\nmonth by month", el: "Η ιστορία σου,\nμήνα με τον μήνα", top: 0x7C6BD9, bottom: 0x4C3FA3),
    Shot(name: "film", en: "Turn it into\na short film", el: "Όλα μαζί\nσε μια μικρή ταινία", top: 0x3A4684, bottom: 0x181E42),
    Shot(name: "map", en: "Five worlds,\nall of them open", el: "Πέντε κόσμοι,\nόλοι ανοιχτοί", top: 0x1F8FB0, bottom: 0x0F4F86),
].map { ($0.name, $0) })
// The Duo's screens are not plain rounded rectangles (the closed display is almost square on the hinge side), so they
// are cut with the screen masks of the simulator's iPhone Duo profile.
let duoProfile = "/Library/Developer/CoreSimulator/Profiles/DeviceTypes/iPhone Duo.simdevicetype/Contents/Resources/"
let displays: [(folder: String, order: [String], device: CGFloat, radius: CGFloat, island: Bool, mask: String?)] = [
    ("iphone-medium-1206x2622", ["home", "boss", "first", "quest", "title", "timeline", "film", "map"], 0.80, 0.145, true, nil),
    ("duo-outer-1398x2034", ["home", "boss", "first", "timeline", "film", "map"], 0.78, 0, false, "1C896A2B-F0D7-405C-8D0F-66E4B80AD044.pdf"),
    ("duo-inner-2007x2853", ["home", "boss", "first", "timeline", "film", "map"], 0.80, 0, false, "BF0DC480-5EE2-4EC1-B02B-C75E94759832.pdf"),
]
let space = CGColorSpace(name: CGColorSpace.sRGB)!
func color(_ hex: UInt32, _ a: CGFloat = 1) -> CGColor {
    CGColor(colorSpace: space, components: [CGFloat(hex >> 16 & 255) / 255, CGFloat(hex >> 8 & 255) / 255, CGFloat(hex & 255) / 255, a])!
}
/// The mask's shape drawn at a size, as an image whose alpha is the screen.
func shape(_ pdf: String, _ size: CGSize) -> CGImage {
    let c = CGContext(data: nil, width: Int(size.width), height: Int(size.height), bitsPerComponent: 8, bytesPerRow: 0, space: space, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
    NSGraphicsContext.current = NSGraphicsContext(cgContext: c, flipped: false)
    NSImage(contentsOfFile: duoProfile + pdf)!.draw(in: CGRect(origin: .zero, size: size))
    return c.makeImage()!
}
func headline(_ text: String, size: CGFloat) -> NSAttributedString {
    let base = NSFont.systemFont(ofSize: size, weight: .bold)
    let font = NSFont(descriptor: base.fontDescriptor.withDesign(.rounded)!, size: size)!
    let p = NSMutableParagraphStyle(); p.alignment = .center; p.lineHeightMultiple = 0.98
    return NSAttributedString(string: text, attributes: [.font: font, .foregroundColor: NSColor.white, .paragraphStyle: p])
}
let root = URL(fileURLWithPath: CommandLine.arguments[1]), out = URL(fileURLWithPath: CommandLine.arguments[2])
for locale in ["en-US", "el"] {
    for d in displays {
        let dir = root.appending(path: "\(locale)/\(d.folder)"), files = try FileManager.default.contentsOfDirectory(atPath: dir.path)
        let to = out.appending(path: "\(locale)/\(d.folder)")
        try FileManager.default.createDirectory(at: to, withIntermediateDirectories: true)
        // One size of text for the whole set: the largest at which every line fits.
        let size = d.folder.split(separator: "-").last!.split(separator: "x").map { CGFloat(Double($0)!) }
        let W = size[0], H = size[1]
        let texts = d.order.map { locale == "el" ? shots[$0]!.el : shots[$0]!.en }
        var pt = W * 0.088
        while texts.contains(where: { headline($0, size: pt).size().width > W * 0.9 }) { pt -= 1 }
        for (i, name) in d.order.enumerated() {
            guard let file = files.first(where: { $0.hasSuffix("-\(name).jpg") }) else { fatalError("no \(name) in \(dir.path)") }
            let image = NSBitmapImageRep(data: try Data(contentsOf: dir.appending(path: file)))!.cgImage!
            precondition(image.width == Int(W) && image.height == Int(H))
            let s = shots[name]!
            let c = CGContext(data: nil, width: Int(W), height: Int(H), bitsPerComponent: 8, bytesPerRow: 0, space: space, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
            c.interpolationQuality = .high
            c.drawLinearGradient(CGGradient(colorsSpace: space, colors: [color(s.top), color(s.bottom)] as CFArray, locations: [0, 1])!, start: CGPoint(x: 0, y: H), end: .zero, options: [])
            c.setFillColor(color(0xFFFFFF, 0.07))
            c.fillEllipse(in: CGRect(x: W * 0.62, y: H - W * 0.42, width: W * 0.62, height: W * 0.62))
            c.fillEllipse(in: CGRect(x: -W * 0.35, y: H * 0.30, width: W * 0.8, height: W * 0.8))
            let text = headline(texts[i], size: pt), th = text.size().height
            let deviceW = W * d.device, scale = deviceW / W, deviceH = H * scale, bezel = W * 0.014
            let gap = W * 0.075
            let textTop = H - W * 0.095
            let deviceTop = textTop - th - gap
            NSGraphicsContext.current = NSGraphicsContext(cgContext: c, flipped: false)
            text.draw(in: CGRect(x: 0, y: textTop - th, width: W, height: th))
            let screen = CGRect(x: (W - deviceW) / 2, y: deviceTop - bezel - deviceH, width: deviceW, height: deviceH)
            let r = deviceW * d.radius
            c.saveGState()
            c.setShadow(offset: CGSize(width: 0, height: -W * 0.015), blur: W * 0.06, color: color(0, 0.35))
            let outer = screen.insetBy(dx: -bezel, dy: -bezel)
            if let mask = d.mask {
                c.beginTransparencyLayer(auxiliaryInfo: nil)
                c.clip(to: outer, mask: shape(mask, outer.size))
                c.setFillColor(color(0x15161C)); c.fill(outer); c.endTransparencyLayer()
            } else {
                c.addPath(CGPath(roundedRect: outer, cornerWidth: r + bezel, cornerHeight: r + bezel, transform: nil))
                c.setFillColor(color(0x15161C)); c.fillPath()
            }
            c.restoreGState()
            c.saveGState()
            if let mask = d.mask { c.clip(to: screen, mask: shape(mask, screen.size)) }
            else { c.addPath(CGPath(roundedRect: screen, cornerWidth: r, cornerHeight: r, transform: nil)); c.clip() }
            c.draw(image, in: screen)
            if d.island { // the hardware's cut-out, which the simulator leaves out of most captures
                let w = 375 * scale, h = 110 * scale
                let pill = CGRect(x: W / 2 - w / 2, y: screen.maxY - 42 * scale - h, width: w, height: h)
                c.addPath(CGPath(roundedRect: pill, cornerWidth: h / 2, cornerHeight: h / 2, transform: nil)); c.setFillColor(color(0)); c.fillPath()
            }
            c.restoreGState()
            let jpeg = NSBitmapImageRep(cgImage: c.makeImage()!).representation(using: .jpeg, properties: [.compressionFactor: 0.93])!
            try jpeg.write(to: to.appending(path: String(format: "%02d-%@.jpg", i + 1, name)))
        }
    }
}
