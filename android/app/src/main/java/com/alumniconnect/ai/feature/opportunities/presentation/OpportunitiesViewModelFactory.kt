package com.alumniconnect.ai.feature.opportunities.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.alumniconnect.ai.feature.opportunities.domain.OpportunitiesRepository

class OpportunitiesViewModelFactory(
    private val repository: OpportunitiesRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(OpportunitiesViewModel::class.java)) {
            throw IllegalArgumentException("Unknown ViewModel class: " + modelClass.name)
        }
        @Suppress("UNCHECKED_CAST")
        return OpportunitiesViewModel(repository) as T
    }
}
