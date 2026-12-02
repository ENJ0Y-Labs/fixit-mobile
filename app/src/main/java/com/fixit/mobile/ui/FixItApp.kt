package com.fixit.mobile.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.fixit.mobile.data.remote.ApiResult
import com.fixit.mobile.data.remote.FixItNetwork
import com.fixit.mobile.data.repository.AuthRepository
import com.fixit.mobile.ui.admin.AdminApp
import com.fixit.mobile.ui.auth.AuthScreen
import com.fixit.mobile.ui.auth.FixItUser
import com.fixit.mobile.ui.auth.parseFixItUser
import com.fixit.mobile.ui.customer.CustomerApp
import com.fixit.mobile.ui.provider.ProviderApp
import kotlinx.coroutines.launch

@Composable
fun FixItApp(context: Context) {
    FixItNetwork.initialize(context)
    val authRepository = remember { AuthRepository() }
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf<FixItUser?>(null) }
    var checkingSession by remember { mutableStateOf(true) }
    var authMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(scope) {
        FixItNetwork.onSessionExpired = {
            scope.launch {
                user = null
                authMessage = "Your session has expired. Sign in again."
            }
        }
        onDispose { FixItNetwork.onSessionExpired = null }
    }

    LaunchedEffect(Unit) {
        when (val result = authRepository.currentUser()) {
            is ApiResult.Success -> {
                user = parseFixItUser(result.value)
                if (user == null) authMessage = "The server returned an invalid session. Please sign in again."
            }
            is ApiResult.Failure -> if (result.error.httpStatus != 401) authMessage = result.error.message
        }
        checkingSession = false
    }

    if (checkingSession) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val activeUser = user
    if (activeUser == null) {
        AuthScreen(repository = authRepository, initialMessage = authMessage) { authenticatedUser ->
            authMessage = null
            user = authenticatedUser
        }
        return
    }

    val logout: () -> Unit = {
        scope.launch {
            authRepository.logout()
            user = null
            authMessage = "You have been signed out."
        }
    }
    when (activeUser.role) {
        "customer" -> CustomerApp(onLogout = logout)
        "provider" -> ProviderApp(onLogout = logout)
        "admin" -> AdminApp(onLogout = logout)
        else -> user = null
    }
}
