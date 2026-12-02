package com.fixit.mobile.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.fixit.mobile.data.remote.ApiResult
import com.fixit.mobile.data.repository.AuthRepository
import com.fixit.mobile.ui.theme.FixItInk
import com.fixit.mobile.ui.theme.FixItMuted
import com.fixit.mobile.ui.theme.FixItPrimary
import com.google.gson.JsonObject

data class FixItUser(val id: String, val name: String, val email: String, val role: String, val emailVerified: Boolean)
private enum class AuthMode { LOGIN, REGISTER, FORGOT, RESET, VERIFY }

fun parseFixItUser(response: JsonObject): FixItUser? {
    val data = response.get("data")?.takeIf { it.isJsonObject }?.asJsonObject ?: response
    val user = data.get("user")?.takeIf { it.isJsonObject }?.asJsonObject ?: data
    val role = user.get("role")?.takeIf { it.isJsonPrimitive }?.asString?.lowercase() ?: return null
    if (role !in setOf("customer", "provider", "admin")) return null
    return FixItUser(
        user.get("id")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty(),
        user.get("name")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty(),
        user.get("email")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty(),
        role,
        user.get("emailVerified")?.takeIf { it.isJsonPrimitive }?.asBoolean ?: false
    )
}

@Composable
fun AuthScreen(repository: AuthRepository, initialMessage: String? = null, onAuthenticated: (FixItUser) -> Unit) {
    var mode by remember { mutableStateOf(AuthMode.LOGIN) }
    var role by remember { mutableStateOf("customer") }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf(initialMessage.orEmpty()) }

    val registering = mode == AuthMode.REGISTER
    val title = when (mode) {
        AuthMode.LOGIN -> "Welcome back"
        AuthMode.REGISTER -> "Create your FixIt account"
        AuthMode.FORGOT -> "Reset your password"
        AuthMode.RESET -> "Choose a new password"
        AuthMode.VERIFY -> "Verify your email"
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("FIXIT", color = FixItPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, color = FixItInk, fontWeight = FontWeight.Bold)
        Text(when (mode) {
            AuthMode.LOGIN -> "Sign in to continue to your workspace."
            AuthMode.REGISTER -> "Create a customer or provider account. Admin access is provisioned privately."
            AuthMode.FORGOT -> "Enter your account email. If it exists, reset instructions will be sent."
            AuthMode.RESET -> "Enter the single-use reset token from your email."
            AuthMode.VERIFY -> "Enter the single-use verification token from your email."
        }, color = FixItMuted)
        Spacer(Modifier.height(18.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (mode == AuthMode.LOGIN || registering) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = role == "customer", onClick = { role = "customer" }, label = { Text("Customer") }, enabled = !busy)
                        FilterChip(selected = role == "provider", onClick = { role = "provider" }, label = { Text("Provider") }, enabled = !busy)
                        if (mode == AuthMode.LOGIN) FilterChip(selected = role == "admin", onClick = { role = "admin" }, label = { Text("Admin") }, enabled = !busy)
                    }
                }
                if (registering) {
                    OutlinedTextField(name, { name = it; errorMessage = "" }, label = { Text("Full name") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !busy)
                    OutlinedTextField(phone, { phone = it; errorMessage = "" }, label = { Text("Phone number (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), enabled = !busy)
                }
                if (mode != AuthMode.RESET && mode != AuthMode.VERIFY) {
                    OutlinedTextField(email, { email = it.trim(); errorMessage = "" }, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), enabled = !busy)
                }
                if (mode == AuthMode.LOGIN || registering || mode == AuthMode.RESET) {
                    OutlinedTextField(password, { password = it; errorMessage = "" }, label = { Text(if (registering || mode == AuthMode.RESET) "Password (minimum 12 characters)" else "Password") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation(), enabled = !busy)
                }
                if (mode == AuthMode.RESET || mode == AuthMode.VERIFY) {
                    OutlinedTextField(token, { token = it.trim(); errorMessage = "" }, label = { Text("Email token") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !busy)
                }
                if (errorMessage.isNotBlank()) Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (notice.isNotBlank()) Text(notice, color = FixItPrimary, style = MaterialTheme.typography.bodySmall)
                Button(onClick = { busy = true; errorMessage = ""; notice = "" }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                    if (busy) CircularProgressIndicator(strokeWidth = 2.dp) else Text(when (mode) {
                        AuthMode.LOGIN -> "Sign in"; AuthMode.REGISTER -> "Create account"; AuthMode.FORGOT -> "Send reset instructions"; AuthMode.RESET -> "Reset password"; AuthMode.VERIFY -> "Verify email"
                    })
                }
                LaunchedEffect(busy) {
                    if (!busy) return@LaunchedEffect
                    val failure = runCatching {
                        when (mode) {
                            AuthMode.LOGIN -> {
                                require(email.isNotBlank() && password.isNotBlank()) { "Enter your email and password." }
                                when (val result = repository.login(email, password)) {
                                    is ApiResult.Success -> {
                                        val user = parseFixItUser(result.value) ?: error("The server returned an invalid account.")
                                        if (user.role != role) {
                                            repository.logout()
                                            error("This account belongs to the ${user.role} workspace. Select the matching role and sign in again.")
                                        } else {
                                            onAuthenticated(user)
                                        }
                                    }
                                    is ApiResult.Failure -> error(result.error.message)
                                }
                            }
                            AuthMode.REGISTER -> {
                                require(name.trim().length >= 2) { "Enter your full name." }
                                require(email.isNotBlank()) { "Enter your email address." }
                                require(password.length >= 12) { "Use a password with at least 12 characters." }
                                when (val result = repository.register(name.trim(), email, phone.trim().ifBlank { null }, password, role)) {
                                    is ApiResult.Success -> { mode = AuthMode.LOGIN; password = ""; notice = "Account created. Check your email for verification, then sign in." }
                                    is ApiResult.Failure -> error(result.error.message)
                                }
                            }
                            AuthMode.FORGOT -> {
                                require(email.isNotBlank()) { "Enter your account email." }
                                when (val result = repository.forgotPassword(email)) {
                                    is ApiResult.Success -> notice = "If the account exists, reset instructions will be sent."
                                    is ApiResult.Failure -> error(result.error.message)
                                }
                            }
                            AuthMode.RESET -> {
                                require(token.isNotBlank()) { "Enter the reset token from your email." }
                                require(password.length >= 12) { "Use a password with at least 12 characters." }
                                when (val result = repository.resetPassword(token, password)) {
                                    is ApiResult.Success -> { mode = AuthMode.LOGIN; password = ""; token = ""; notice = "Password reset. Sign in with your new password." }
                                    is ApiResult.Failure -> error(result.error.message)
                                }
                            }
                            AuthMode.VERIFY -> {
                                require(token.isNotBlank()) { "Enter the verification token from your email." }
                                when (val result = repository.confirmVerification(token)) {
                                    is ApiResult.Success -> { mode = AuthMode.LOGIN; token = ""; notice = "Email verified. You can now sign in." }
                                    is ApiResult.Failure -> error(result.error.message)
                                }
                            }
                        }
                    }.exceptionOrNull()
                    if (failure != null) errorMessage = failure.message ?: "Could not complete the request."
                    busy = false
                }
                if (mode == AuthMode.LOGIN) {
                    TextButton(onClick = { mode = AuthMode.REGISTER; role = "customer"; errorMessage = ""; notice = "" }, enabled = !busy) { Text("Create a customer or provider account") }
                    TextButton(onClick = { mode = AuthMode.FORGOT; errorMessage = ""; notice = "" }, enabled = !busy) { Text("Forgot password?") }
                    TextButton(onClick = { mode = AuthMode.VERIFY; errorMessage = ""; notice = "" }, enabled = !busy) { Text("Verify email") }
                } else {
                    TextButton(onClick = { mode = AuthMode.LOGIN; errorMessage = ""; notice = "" }, enabled = !busy) { Text("Back to sign in") }
                    if (mode == AuthMode.FORGOT) TextButton(onClick = { mode = AuthMode.RESET; errorMessage = ""; notice = "" }, enabled = !busy) { Text("I already have a reset token") }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Admin accounts cannot be created from this screen.", color = FixItMuted, style = MaterialTheme.typography.bodySmall)
    }
}
