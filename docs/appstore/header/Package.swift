// swift-tools-version: 6.2
import PackageDescription
let package = Package(
    name: "HeaderArt",
    platforms: [.macOS(.v26)],
    dependencies: [.package(path: "/Volumes/LionDisk/Projects/DadSaga/Packages/DadSagaKit")],
    targets: [.executableTarget(name: "HeaderArt", dependencies: [.product(name: "HeroArt", package: "DadSagaKit")])]
)
