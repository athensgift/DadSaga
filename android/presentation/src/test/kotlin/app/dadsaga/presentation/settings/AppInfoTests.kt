package app.dadsaga.presentation.settings

import app.dadsaga.localization.LocalizedText
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** iOS's `AppInfoTests`, with the build's values in place of the bundle's (ADR-0109 §6). */
class AppInfoTests {
    @Test
    fun `given the build's values, when read, then each is kept, trimmed`() {
        val info = info(address = " hello@dadsaga.app ", english = "https://dadsaga.app/privacy/")

        assertEquals("hello@dadsaga.app", info.feedbackAddress)
        assertEquals(
            LocalizedText.Bilingual(el = "https://dadsaga.app/el/privacy/", en = "https://dadsaga.app/privacy/"),
            info.privacyPolicy,
        )
        assertEquals("app.dadsaga", info.packageName)
        assertEquals("16", info.androidRelease)
    }

    @Test
    fun `given an address without @, when read, then there is no address`() {
        assertNull(info(address = "hello.dadsaga.app").feedbackAddress)
    }

    @Test
    fun `given an empty address, when read, then there is no address`() {
        assertNull(info(address = "  ").feedbackAddress)
    }

    @Test
    fun `given a policy that isn't https, when read, then there is no policy`() {
        assertNull(info(english = "http://dadsaga.app/privacy/").privacyPolicy)
    }

    @Test
    fun `given a policy without a host, when read, then there is no policy`() {
        assertNull(info(english = "https:///privacy").privacyPolicy)
    }

    @Test
    fun `given a malformed policy, when read, then there is no policy`() {
        assertNull(info(english = "https://dad saga.app/").privacyPolicy)
    }

    @Test
    fun `given no app id, when read, then there is no listing`() {
        assertNull(info(packageName = "").packageName)
    }

    private fun info(
        address: String = "hello@dadsaga.app",
        english: String = "https://dadsaga.app/privacy/",
        packageName: String = "app.dadsaga",
    ) = AppInfo.of(
        version = "0.1.0",
        build = "1",
        androidRelease = "16",
        feedbackAddress = address,
        privacyPolicyEnglish = english,
        privacyPolicyGreek = "https://dadsaga.app/el/privacy/",
        packageName = packageName,
    )
}
