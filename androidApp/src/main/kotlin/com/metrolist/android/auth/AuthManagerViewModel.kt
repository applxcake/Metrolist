package com.metrolist.android.auth

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class AuthManagerViewModel @Inject constructor(
    val authManager: AuthManager,
) : ViewModel()
