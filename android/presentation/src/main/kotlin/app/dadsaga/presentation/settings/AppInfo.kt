package app.dadsaga.presentation.settings

import app.dadsaga.localization.LocalizedText
import java.net.URI
import java.net.URISyntaxException

/**
 * Facts about the running app that Settings shows or links to: iOS's `AppInfo` (ADR-0030, ADR-0109 §6), read by the
 * container from `BuildConfig`. A value that is empty or malformed counts as missing and hides its row: an address
 * without "@", a policy that isn't https with a host.
 *
 * @property privacyPolicy the policy's page in each language, so the link follows the language shown.
 * @property packageName the app's id, which names its Play listing; `null` hides "Rate DadSaga" and "Tell a friend".
 */
data class AppInfo(
    val version: String,
    val build: String,
    val androidRelease: String,
    val feedbackAddress: String? = null,
    val privacyPolicy: LocalizedText.Bilingual? = null,
    val packageName: String? = null,
) {
    companion object {
        /** iOS's `init(infoDictionary:systemVersion:)`: each value trimmed, checked, or dropped. */
        @Suppress("LongParameterList") // The six values `BuildConfig` and `Build` give.
        fun of(
            version: String,
            build: String,
            androidRelease: String,
            feedbackAddress: String,
            privacyPolicyEnglish: String,
            privacyPolicyGreek: String,
            packageName: String,
        ): AppInfo {
            val english = privacyPolicyEnglish.trim().takeIf(::isWebPage)
            val greek = privacyPolicyGreek.trim().takeIf(::isWebPage)
            return AppInfo(
                version = version.trim(),
                build = build.trim(),
                androidRelease = androidRelease.trim(),
                feedbackAddress = feedbackAddress.trim().takeIf { it.contains("@") },
                privacyPolicy =
                    if (english != null && greek != null) LocalizedText.Bilingual(el = greek, en = english) else null,
                packageName = packageName.trim().ifEmpty { null },
            )
        }

        private fun isWebPage(text: String): Boolean =
            try {
                val uri = URI(text)
                uri.scheme == "https" && !uri.host.isNullOrEmpty()
            } catch (_: URISyntaxException) {
                false
            }
    }
}
