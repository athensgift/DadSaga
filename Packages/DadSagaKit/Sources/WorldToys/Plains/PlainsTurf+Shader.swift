import HeroArt

extension ToyShader {
    /// The Plains' grass, drawn by HeroArt. One for the whole app, compiled once (ADR-0146 §5).
    static let plainsTurf = ToyShader(source: PlainsTurfShader.source, passes: [
        Pass("blade", vertex: "bladeVertex", fragment: "bladeFragment", samples: 4, isBlended: true),
        Pass("oval", vertex: "ovalVertex", fragment: "ovalFragment", samples: 4, isBlended: true)
    ])
}
