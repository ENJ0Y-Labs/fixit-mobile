package com.fixit.mobile.data.remote

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException

internal fun parseApiFailure(status: Int, rawBody: String, retryAfter: String?): ApiFailure {
    val payload = runCatching { JsonParser.parseString(rawBody).takeIf { it.isJsonObject }?.asJsonObject }.getOrNull()
    // FastAPI's documented error contract is {"detail":{"code":"...","message":"..."}}.
    // Keep support for simple top-level errors so non-FastAPI gateways remain readable.
    val detail = payload?.get("detail")?.takeIf { it.isJsonObject }?.asJsonObject
    val legacyError = payload?.get("error")?.takeIf { it.isJsonObject }?.asJsonObject
    val error = detail ?: legacyError
    val message = error?.get("message")?.takeIf { it.isJsonPrimitive }?.asString
        ?: payload?.get("message")?.takeIf { it.isJsonPrimitive }?.asString
        ?: when (status) {
            400, 422 -> "Some information is invalid. Review it and try again."
            401 -> "Your session has expired. Sign in again."
            403 -> "You do not have permission to perform this action."
            404 -> "The requested item could not be found."
            409 -> "This item has changed. Refresh and try again."
            429 -> "Too many requests. Wait before trying again."
            in 500..599 -> "The server could not complete the request. Try again later."
            else -> "The request failed. Please try again."
        }
    val code = error?.get("code")?.takeIf { it.isJsonPrimitive }?.asString ?: "HTTP_$status"
    return ApiFailure(message, code, status, retryAfter)
}

suspend fun apiCall(block: suspend () -> Response<JsonObject>): ApiResult<JsonObject> = try {
    val response = block()
    if (response.isSuccessful) ApiResult.Success(response.body() ?: JsonObject())
    else ApiResult.Failure(
        parseApiFailure(
            response.code(),
            response.errorBody()?.string().orEmpty(),
            response.headers()["Retry-After"]
        )
    )
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: IOException) {
    ApiResult.Failure(ApiFailure("Could not reach FixIt. Check your connection and try again.", "NETWORK_ERROR"))
} catch (error: Exception) {
    ApiResult.Failure(ApiFailure(error.message ?: "Unexpected API error.", "API_ERROR"))
}
