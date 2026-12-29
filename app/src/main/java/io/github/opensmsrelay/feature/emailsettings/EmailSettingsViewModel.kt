package io.github.opensmsrelay.feature.emailsettings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.opensmsrelay.core.common.Result
import io.github.opensmsrelay.core.common.parseEmailList
import io.github.opensmsrelay.domain.model.EmailSettings
import io.github.opensmsrelay.domain.model.Rule
import io.github.opensmsrelay.domain.model.SenderMatchType
import io.github.opensmsrelay.domain.model.SmsMessage
import io.github.opensmsrelay.domain.repository.EmailSettingsRepository
import io.github.opensmsrelay.domain.usecase.ValidateSmtpSettingsUseCase
import io.github.opensmsrelay.forwarding.EmailForwarder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EmailSettingsUiState(
    val settings: EmailSettings = EmailSettings(),
    // Kept as typed: rebuilding it from the parsed list would remove a comma as it is entered.
    val recipientsText: String = "",
    val isSaving: Boolean = false,
    val isTesting: Boolean = false,
    val testResult: String? = null,
    val saveError: String? = null
)

@HiltViewModel
class EmailSettingsViewModel @Inject constructor(
    private val emailSettingsRepository: EmailSettingsRepository,
    private val validateSmtpSettingsUseCase: ValidateSmtpSettingsUseCase,
    private val emailForwarder: EmailForwarder
) : ViewModel() {

    private val _uiState = MutableStateFlow(EmailSettingsUiState())
    val uiState: StateFlow<EmailSettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = emailSettingsRepository.get()
            _uiState.value = _uiState.value.copy(
                settings = settings,
                recipientsText = settings.recipients.joinToString(", ")
            )
        }
    }

    fun updateSettings(settings: EmailSettings) {
        _uiState.value = _uiState.value.copy(settings = settings, saveError = null, testResult = null)
    }

    fun updateRecipientsText(text: String) {
        updateSettings(_uiState.value.settings.copy(recipients = text.parseEmailList()))
        _uiState.value = _uiState.value.copy(recipientsText = text)
    }

    fun save() {
        val settings = _uiState.value.settings
        when (val validation = validateSmtpSettingsUseCase(settings)) {
            is Result.Error -> {
                _uiState.value = _uiState.value.copy(saveError = validation.message)
                return
            }
            else -> {}
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true)
            emailSettingsRepository.save(settings)
            _uiState.value = _uiState.value.copy(isSaving = false)
        }
    }

    fun testEmail() {
        val settings = _uiState.value.settings
        when (val validation = validateSmtpSettingsUseCase(settings)) {
            is Result.Error -> {
                _uiState.value = _uiState.value.copy(saveError = validation.message)
                return
            }
            else -> {}
        }

        if (settings.recipients.isEmpty()) {
            _uiState.value = _uiState.value.copy(saveError = "At least one recipient email is required")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isTesting = true, saveError = null, testResult = null)
            emailSettingsRepository.save(settings)

            val testMessage = SmsMessage(sender = "Test", body = "Test from Open SMS Relay")
            val testRule = Rule(
                name = "Test Email",
                matchType = SenderMatchType.CONTAINS,
                senderValue = "Test",
                emailDestinations = settings.recipients
            )

            when (val result = emailForwarder.send(testMessage, testRule, settings, testMessage.body)) {
                is Result.Success -> _uiState.value = _uiState.value.copy(testResult = "Test email sent!")
                is Result.Error -> _uiState.value = _uiState.value.copy(testResult = "Failed: ${result.message}")
                else -> {}
            }
            _uiState.value = _uiState.value.copy(isTesting = false)
        }
    }

    fun clearTestResult() {
        _uiState.value = _uiState.value.copy(testResult = null)
    }
}
