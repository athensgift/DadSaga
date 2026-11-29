@testable import DesignSystem
import Testing

/// ADR-0033: primary and secondary text reach AA on the grounds they are drawn on, in both modes and with Increase
/// Contrast, and so does a label on a photo.
@Suite("Text contrast")
struct DSTextContrastTests {
    @Test("Given primary and secondary text, when they are on the background or the surface, then it reaches AA in every mode")
    func textOnGrounds() {
        for pair in [DSText.primary, DSText.secondary, DSText.secondaryIncreased] {
            for ground in DSTintContrastTests.lightGrounds {
                #expect(WCAG.contrast(pair.light, ground) >= WCAG.smallText, "light \(hex(pair.light)) on \(hex(ground))")
            }
            for ground in DSTintContrastTests.darkGrounds {
                #expect(WCAG.contrast(pair.dark, ground) >= WCAG.smallText, "dark \(hex(pair.dark)) on \(hex(ground))")
            }
        }
    }

    @Test("Given Increase Contrast, when secondary text changes, then it moves towards the primary text")
    func increasedContrastIsStronger() {
        let (light, dark) = (DSGround.background.light, DSGround.background.dark)
        #expect(WCAG.contrast(DSText.secondaryIncreased.light, light) > WCAG.contrast(DSText.secondary.light, light))
        #expect(WCAG.contrast(DSText.secondaryIncreased.dark, dark) > WCAG.contrast(DSText.secondary.dark, dark))
    }

    @Test("Given a label on a photo, when its ground darkens a white photo, then the label reaches AA")
    func labelOnPhoto() {
        let ground = WCAG.blend(DSPhotoLabel.ground, over: 0xFFFFFF, opacity: DSPhotoLabel.groundOpacity)
        #expect(WCAG.contrast(DSPhotoLabel.text, ground) >= WCAG.smallText, "\(hex(DSPhotoLabel.text)) on \(hex(ground))")
    }
}
