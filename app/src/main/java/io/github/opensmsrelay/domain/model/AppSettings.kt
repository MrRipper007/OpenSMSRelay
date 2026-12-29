package io.github.opensmsrelay.domain.model

data class AppSettings(
    val forwardingEnabled: Boolean = false,
    val privacyMode: Boolean = false,
    val otpMasking: Boolean = false,
    val consentAccepted: Boolean = false,
) {
    /** Nothing is forwarded until the consent screen has been accepted. */
    val isForwardingActive: Boolean get() = forwardingEnabled && consentAccepted
}
