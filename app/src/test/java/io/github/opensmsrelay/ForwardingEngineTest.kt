package io.github.opensmsrelay

import io.github.opensmsrelay.core.common.Result
import io.github.opensmsrelay.domain.model.AppSettings
import io.github.opensmsrelay.domain.model.EmailSettings
import io.github.opensmsrelay.domain.model.ForwardingLog
import io.github.opensmsrelay.domain.model.ForwardingStatus
import io.github.opensmsrelay.domain.model.Rule
import io.github.opensmsrelay.domain.model.SenderMatchType
import io.github.opensmsrelay.domain.model.SmsMessage
import io.github.opensmsrelay.domain.model.SmsSettings
import io.github.opensmsrelay.domain.repository.AppSettingsRepository
import io.github.opensmsrelay.domain.repository.EmailSettingsRepository
import io.github.opensmsrelay.domain.repository.LogRepository
import io.github.opensmsrelay.domain.repository.SmsSettingsRepository
import io.github.opensmsrelay.domain.usecase.MatchRulesUseCase
import io.github.opensmsrelay.forwarding.EmailForwarder
import io.github.opensmsrelay.forwarding.ForwardingEngine
import io.github.opensmsrelay.forwarding.SmsForwarder
import io.github.opensmsrelay.worker.EmailRetryScheduler
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ForwardingEngineTest {

    private val matchRules = mockk<MatchRulesUseCase>()
    private val logs = mockk<LogRepository>(relaxed = true)
    private val emailForwarder = mockk<EmailForwarder>()
    private val smsForwarder = mockk<SmsForwarder>()
    private val emailSettings = mockk<EmailSettingsRepository>()
    private val smsSettings = mockk<SmsSettingsRepository>()
    private val appSettings = mockk<AppSettingsRepository>()
    private val retryScheduler = mockk<EmailRetryScheduler>(relaxed = true)

    private val engine = ForwardingEngine(
        matchRules,
        logs,
        emailForwarder,
        smsForwarder,
        emailSettings,
        smsSettings,
        appSettings,
        retryScheduler
    )

    @Test
    fun `failed private email stores encrypted retry snapshot and schedules work`() = runTest {
        val message = SmsMessage(sender = "BANK", body = "OTP 123456", receivedAt = 100L)
        val rule = Rule(
            id = 7L,
            name = "Bank",
            matchType = SenderMatchType.EXACT,
            senderValue = "BANK",
            forwardEmail = true,
            emailDestinations = listOf("owner@example.com")
        )
        val inserted = slot<ForwardingLog>()

        coEvery { appSettings.get() } returns AppSettings(
            forwardingEnabled = true,
            privacyMode = true,
            otpMasking = true,
            consentAccepted = true
        )
        coEvery { matchRules(message) } returns listOf(rule)
        coEvery { emailSettings.get() } returns EmailSettings(isEnabled = true)
        coEvery { smsSettings.get() } returns SmsSettings()
        coEvery { emailForwarder.send(any(), any(), any(), any()) } returns Result.Error("offline")
        coEvery { logs.insert(capture(inserted)) } returns 42L

        engine.process(message)

        assertEquals("OTP ******", inserted.captured.body)
        assertEquals(listOf("owner@example.com"), inserted.captured.emailRecipients)
        assertTrue(inserted.captured.isBodyPrivate)
        assertEquals(ForwardingStatus.FAILED, inserted.captured.emailStatus)
        verify { retryScheduler.enqueue(42L) }
    }

    @Test
    fun `unmatched private message remains available only in encrypted storage`() = runTest {
        val message = SmsMessage(sender = "OTHER", body = "Private text", receivedAt = 200L)
        val inserted = slot<ForwardingLog>()

        coEvery { appSettings.get() } returns AppSettings(
            forwardingEnabled = true,
            privacyMode = true,
            consentAccepted = true
        )
        coEvery { matchRules(message) } returns emptyList()
        coEvery { logs.insert(capture(inserted)) } returns 1L

        engine.process(message)

        assertEquals("Private text", inserted.captured.body)
        assertTrue(inserted.captured.isBodyPrivate)
        assertEquals(ForwardingStatus.NOT_ATTEMPTED, inserted.captured.emailStatus)
        coVerify(exactly = 1) { logs.insert(any()) }
        verify(exactly = 0) { retryScheduler.enqueue(any()) }
    }

    private suspend fun smsStatusWhen(smsForwardingEnabled: Boolean): ForwardingStatus {
        val message = SmsMessage(sender = "BANK", body = "Hello", receivedAt = 400L)
        val rule = Rule(
            id = 8L,
            name = "Bank",
            matchType = SenderMatchType.EXACT,
            senderValue = "BANK",
            forwardEmail = false,
            forwardSms = true,
            smsDestinations = listOf("0771234567")
        )
        val inserted = slot<ForwardingLog>()

        coEvery { appSettings.get() } returns AppSettings(
            forwardingEnabled = true,
            consentAccepted = true
        )
        coEvery { matchRules(message) } returns listOf(rule)
        coEvery { emailSettings.get() } returns EmailSettings()
        coEvery { smsSettings.get() } returns SmsSettings(isEnabled = smsForwardingEnabled)
        coEvery { smsForwarder.send(any(), any(), any()) } returns Result.Success(Unit)
        coEvery { logs.insert(capture(inserted)) } returns 1L

        engine.process(message)
        return inserted.captured.smsStatus
    }

    @Test
    fun `sms is not sent while sms forwarding is off`() = runTest {
        assertEquals(ForwardingStatus.DISABLED, smsStatusWhen(smsForwardingEnabled = false))
        coVerify(exactly = 0) { smsForwarder.send(any(), any(), any()) }
    }

    @Test
    fun `sms is sent to the rule's numbers while sms forwarding is on`() = runTest {
        assertEquals(ForwardingStatus.SUCCESS, smsStatusWhen(smsForwardingEnabled = true))
        coVerify(exactly = 1) { smsForwarder.send(any(), listOf("0771234567"), any()) }
    }

    @Test
    fun `nothing is forwarded before consent is accepted`() = runTest {
        val message = SmsMessage(sender = "BANK", body = "Hello", receivedAt = 300L)
        val inserted = slot<ForwardingLog>()

        coEvery { appSettings.get() } returns AppSettings(
            forwardingEnabled = true,
            consentAccepted = false
        )
        coEvery { logs.insert(capture(inserted)) } returns 1L

        engine.process(message)

        assertEquals(ForwardingStatus.DISABLED, inserted.captured.emailStatus)
        assertEquals(ForwardingStatus.DISABLED, inserted.captured.smsStatus)
        coVerify(exactly = 0) { matchRules(any()) }
        coVerify(exactly = 0) { emailForwarder.send(any(), any(), any(), any()) }
        coVerify(exactly = 0) { smsForwarder.send(any(), any(), any()) }
    }
}
