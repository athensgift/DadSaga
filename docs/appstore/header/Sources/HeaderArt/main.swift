import AppKit
import SwiftUI
@testable import HeroArt

struct Family: View {
    let heroHeight: CGFloat
    var body: some View {
        let childHeight = heroHeight * 0.62
        HStack(alignment: .bottom, spacing: -heroHeight * 0.20) {
            HeroFigure(style: .hero, skin: .mediumLight, features: .standard, equipment: HeroEquipment(), pose: .rest,
                       isCheering: true)
                .scaleEffect(heroHeight / HeroFigure.designSize.height)
                .frame(width: heroHeight * HeroAvatar.aspectRatio, height: heroHeight)
                .zIndex(1)
            ChildFigure(stage: .baby, gender: .boy, skin: .mediumLight, traits: .smile, pose: .rest, isCheering: true)
                .scaleEffect(childHeight / ChildFigure.designSize.height)
                .frame(width: childHeight * ChildAvatar.aspectRatio, height: childHeight)
                .padding(.bottom, HeroAvatar.groundInset(forSize: heroHeight) - ChildAvatar.groundInset(forSize: childHeight))
        }
        .padding(.top, heroHeight * 0.25)
    }
}
@MainActor func run() {
    let r = ImageRenderer(content: Family(heroHeight: 600).environment(\.colorScheme, .light))
    r.scale = 3
    let img = r.cgImage!
    let rep = NSBitmapImageRep(cgImage: img)
    try! rep.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: CommandLine.arguments[1]))
    print(img.width, img.height)
}
MainActor.assumeIsolated { run() }
