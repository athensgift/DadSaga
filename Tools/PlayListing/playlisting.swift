// The Play listing's drawn graphics (docs/play/listing/README.md). Compiled, since the script interpreter can't load
// AppKit; `screenshots.sh` beside it does both. From the repository root:
//   swiftc -O Tools/PlayListing/playlisting.swift -o /tmp/playlisting
//   /tmp/playlisting feature <out.png>
//       the feature graphic, 1024 × 500, no alpha
//   /tmp/playlisting widget <launcher screenshot.png> <x1,y1,x2,y2> <out.png>
//       the widget, cut from a launcher screenshot at its bounds, on the same ground, 1080 × 1920
// It reads the family's figures from web/assets/family/ and the colours from contract/design-tokens.json, so it draws
// the app's own art in the app's own colours and draws no text.
import AppKit
import CoreGraphics
import Foundation

let root = FileManager.default.currentDirectoryPath

func fail(_ message: String) -> Never {
    FileHandle.standardError.write(Data("playlisting: \(message)\n".utf8))
    exit(1)
}

func image(_ path: String) -> CGImage {
    guard let image = NSImage(contentsOfFile: path),
          let cgImage = image.cgImage(forProposedRect: nil, context: nil, hints: nil) else {
        fail("cannot read \(path)")
    }
    return cgImage
}

/// A figure of the family, cut to what it draws: the PNGs keep a clear margin, and a figure stands on its feet.
func figure(_ name: String) -> CGImage {
    let art = image(root + "/web/assets/family/" + name + ".png")
    let width = art.width
    let height = art.height
    var pixels = [UInt8](repeating: 0, count: width * height * 4)
    guard let space = CGColorSpace(name: CGColorSpace.sRGB),
          let context = CGContext(data: &pixels, width: width, height: height, bitsPerComponent: 8,
                                  bytesPerRow: width * 4, space: space,
                                  bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else {
        fail("cannot read \(name)")
    }
    context.draw(art, in: CGRect(x: 0, y: 0, width: width, height: height))
    var rows = [Int]()
    var columns = [Int]()
    for row in 0..<height {
        for column in 0..<width where pixels[(row * width + column) * 4 + 3] > 8 {
            rows.append(row)
            columns.append(column)
        }
    }
    guard let top = rows.min(), let bottom = rows.max(), let left = columns.min(), let right = columns.max(),
          let cut = art.cropping(to: CGRect(x: left, y: top, width: right - left + 1, height: bottom - top + 1)) else {
        fail("\(name) draws nothing")
    }
    return cut
}

/// A light colour of the design tokens, such as `tint.colors.accent`.
func token(_ path: String) -> CGColor {
    let url = URL(fileURLWithPath: root + "/contract/design-tokens.json")
    guard let data = try? Data(contentsOf: url),
          var node = try? JSONSerialization.jsonObject(with: data) else { fail("cannot read the design tokens") }
    for key in path.split(separator: ".") {
        guard let next = (node as? [String: Any])?[String(key)] else { fail("no token \(path)") }
        node = next
    }
    guard let hex = (node as? [String: String])?["light"], hex.count == 7,
          let value = UInt32(hex.dropFirst(), radix: 16) else { fail("no light colour for \(path)") }
    return CGColor(srgbRed: CGFloat((value >> 16) & 0xFF) / 255, green: CGFloat((value >> 8) & 0xFF) / 255,
                   blue: CGFloat(value & 0xFF) / 255, alpha: 1)
}

func canvas(width: Int, height: Int) -> CGContext {
    guard let space = CGColorSpace(name: CGColorSpace.sRGB),
          let context = CGContext(data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0,
                                  space: space, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue) else {
        fail("cannot make a canvas")
    }
    context.interpolationQuality = .high
    return context
}

/// The ground: the accent above, its lighter wash below, and a soft light behind where the family stands.
func ground(_ context: CGContext, halo: CGPoint, radius: CGFloat) {
    let width = CGFloat(context.width)
    let height = CGFloat(context.height)
    let accent = token("tint.colors.accent")
    let light = token("ground.background")
    guard let space = CGColorSpace(name: CGColorSpace.sRGB),
          let wash = accent.copy(alpha: 0.55),
          let fall = CGGradient(colorsSpace: space, colors: [accent, wash] as CFArray, locations: [0, 1]),
          let glow = CGGradient(colorsSpace: space,
                                colors: [light.copy(alpha: 0.85) ?? light, light.copy(alpha: 0) ?? light] as CFArray,
                                locations: [0, 1]) else { fail("cannot make the gradients") }
    context.setFillColor(light)
    context.fill(CGRect(x: 0, y: 0, width: width, height: height))
    context.drawLinearGradient(fall, start: CGPoint(x: 0, y: height), end: CGPoint(x: 0, y: 0), options: [])
    context.drawRadialGradient(glow, startCenter: halo, startRadius: 0, endCenter: halo, endRadius: radius,
                               options: [])
}

/// A figure standing on the line `floor`, centred on `centerX`, `height` tall: its PNG draws its own shadow.
func stand(_ context: CGContext, _ name: String, centerX: CGFloat, floor: CGFloat, height: CGFloat) {
    let art = figure(name)
    let width = height * CGFloat(art.width) / CGFloat(art.height)
    context.draw(art, in: CGRect(x: centerX - width / 2, y: floor, width: width, height: height))
}

func save(_ context: CGContext, _ path: String) {
    guard let made = context.makeImage(),
          let data = NSBitmapImageRep(cgImage: made).representation(using: .png, properties: [:]) else {
        fail("cannot encode \(path)")
    }
    do { try data.write(to: URL(fileURLWithPath: path)) } catch { fail("cannot write \(path)") }
}

/// 1024 × 500: the dad cheering between his two children, in the middle, clear of the edges Play may cut.
func feature(_ out: String) {
    let context = canvas(width: 1024, height: 500)
    ground(context, halo: CGPoint(x: 512, y: 230), radius: 330)
    let floor: CGFloat = 70
    stand(context, "baby-rest-light", centerX: 340, floor: floor, height: 150)
    stand(context, "baby-cheer-light", centerX: 684, floor: floor, height: 165)
    stand(context, "dad-cheer-light", centerX: 512, floor: floor, height: 360)
    save(context, out)
}

/// 1080 × 1920: the widget as the launcher draws it, half as large again, above the dad and a child.
func widget(_ screenshot: String, _ bounds: String, _ out: String) {
    let numbers = bounds.split(separator: ",").compactMap { Int($0) }
    guard numbers.count == 4, numbers[2] > numbers[0], numbers[3] > numbers[1] else { fail("bounds are x1,y1,x2,y2") }
    let shot = image(screenshot)
    let cut = CGRect(x: numbers[0], y: numbers[1], width: numbers[2] - numbers[0], height: numbers[3] - numbers[1])
    guard CGRect(x: 0, y: 0, width: shot.width, height: shot.height).contains(cut), cut.width * 1.5 <= 1000,
          let piece = shot.cropping(to: cut) else { fail("the bounds aren't a widget inside the screenshot") }
    let context = canvas(width: 1080, height: 1920)
    ground(context, halo: CGPoint(x: 540, y: 1180), radius: 900)
    let scale: CGFloat = 1.5
    let size = CGSize(width: cut.width * scale, height: cut.height * scale)
    let place = CGRect(x: (1080 - size.width) / 2, y: 1920 - 260 - size.height, width: size.width,
                       height: size.height)
    // The launcher rounds the widget's corners; the wallpaper behind them is cut away.
    let corner = 62 * scale
    let card = place.insetBy(dx: 3 * scale, dy: 3 * scale)
    context.saveGState()
    context.setShadow(offset: CGSize(width: 0, height: -12), blur: 40,
                      color: token("heroInk.ink").copy(alpha: 0.3))
    context.addPath(CGPath(roundedRect: card, cornerWidth: corner, cornerHeight: corner, transform: nil))
    context.setFillColor(token("ground.surface"))
    context.fillPath()
    context.restoreGState()
    context.saveGState()
    context.addPath(CGPath(roundedRect: card, cornerWidth: corner, cornerHeight: corner, transform: nil))
    context.clip()
    context.draw(piece, in: place)
    context.restoreGState()
    stand(context, "dad-rest-light", centerX: 470, floor: 240, height: 640)
    stand(context, "baby-rest-light", centerX: 720, floor: 240, height: 230)
    save(context, out)
}

let arguments = CommandLine.arguments
switch arguments.count > 1 ? arguments[1] : "" {
case "feature" where arguments.count == 3: feature(arguments[2])
case "widget" where arguments.count == 5: widget(arguments[2], arguments[3], arguments[4])
default: fail("usage: feature <out.png> | widget <screenshot.png> <x1,y1,x2,y2> <out.png>")
}
