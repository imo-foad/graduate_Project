package com.alumniconnect.ai.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.alumniconnect.ai.core.common.AppClock
import com.alumniconnect.ai.feature.auth.domain.AuthRepository

class AuthViewModelFactory(
    private val authRepository: AuthRepository,
    private val clock: AppClock
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(AuthViewModel::class.java)) {
            "Unsupported ViewModel type: ${modelClass.name}"
        }
        return AuthViewModel(authRepository, clock) as T
    }
}
