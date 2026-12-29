package io.github.opensmsrelay.feature.consent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.opensmsrelay.domain.repository.AppSettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ConsentViewModel @Inject constructor(
    private val appSettingsRepository: AppSettingsRepository
) : ViewModel() {

    /** Null until the stored value has loaded, so the consent screen never flashes. */
    val consentAccepted: StateFlow<Boolean?> = appSettingsRepository.getFlow()
        .map<_, Boolean?> { it.consentAccepted }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    fun accept() {
        viewModelScope.launch {
            val current = appSettingsRepository.get()
            appSettingsRepository.save(current.copy(consentAccepted = true))
        }
    }
}
