package com.fixit.mobile.data.repository

import com.fixit.mobile.data.remote.ApiResult
import com.fixit.mobile.data.remote.FixItApi
import com.fixit.mobile.data.remote.FixItNetwork
import com.fixit.mobile.data.remote.apiCall
import com.google.gson.JsonObject

class AuthRepository(
    private val apiOverride: FixItApi? = null,
    private val clearSession: () -> Unit = { FixItNetwork.sessionCookieJar.clear() }
) {
    private val api get() = apiOverride ?: FixItNetwork.api

    suspend fun register(name: String, email: String, phone: String?, password: String, role: String) =
        apiCall { api.register(JsonObject().apply {
            addProperty("name", name); addProperty("email", email)
            phone?.let { addProperty("phone", it) }
            addProperty("password", password); addProperty("role", role)
        }) }
    suspend fun login(email: String, password: String) = apiCall { api.login(JsonObject().apply {
        addProperty("email", email); addProperty("password", password)
    }) }
    suspend fun currentUser() = apiCall { api.currentUser() }
    suspend fun logout(): ApiResult<JsonObject> {
        return try { apiCall { api.logout() } }
        finally { clearSession() }
    }
    suspend fun forgotPassword(email: String) = apiCall { api.forgotPassword(JsonObject().apply { addProperty("email", email) }) }
    suspend fun resetPassword(token: String, password: String) = apiCall { api.resetPassword(JsonObject().apply {
        addProperty("token", token); addProperty("password", password)
    }) }
    suspend fun requestVerification(email: String) = apiCall {
        api.requestVerification(JsonObject().apply { addProperty("email", email) })
    }
    suspend fun confirmVerification(token: String) = apiCall {
        api.confirmVerification(JsonObject().apply { addProperty("token", token) })
    }
}
