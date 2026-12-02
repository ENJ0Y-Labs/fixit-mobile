package com.fixit.mobile.data.repository

import com.fixit.mobile.data.remote.ApiResult
import com.fixit.mobile.data.remote.FixItApi
import com.google.gson.JsonObject
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class RepositoryIntegrationTest {
    private lateinit var server: MockWebServer
    private lateinit var api: FixItApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = Retrofit.Builder()
            .baseUrl(server.url("/api/v1/"))
            .client(OkHttpClient.Builder().retryOnConnectionFailure(false).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FixItApi::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun loginSendsCredentialsToTheDocumentedAuthRoute() = runBlocking {
        server.enqueue(jsonResponse("""{"data":{"user":{"id":"u-1","name":"Ada","email":"ada@example.com","role":"customer"}}}"""))

        val result = AuthRepository(api).login("ada@example.com", "correct horse battery")

        assertTrue(result is ApiResult.Success)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/auth/login", request.path)
        assertEquals("ada@example.com", request.body.readUtf8().let {
            com.google.gson.JsonParser.parseString(it).asJsonObject.get("email").asString
        })
    }

    @Test
    fun registrationSendsSelectedRoleAndOptionalPhone() = runBlocking {
        server.enqueue(jsonResponse("""{"data":{"message":"verification_required"}}"""))

        val result = AuthRepository(api).register(
            name = "Ada Example",
            email = "ada@example.com",
            phone = "+2348012345678",
            password = "a-very-long-password",
            role = "provider"
        )

        assertTrue(result is ApiResult.Success)
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/register", request.path)
        val body = com.google.gson.JsonParser.parseString(request.body.readUtf8()).asJsonObject
        assertEquals("provider", body.get("role").asString)
        assertEquals("+2348012345678", body.get("phone").asString)
    }

    @Test
    fun logoutClearsLocalSessionEvenWhenServerRejectsLogout() = runBlocking {
        server.enqueue(jsonResponse(
            """{"detail":{"code":"SESSION_EXPIRED","message":"Session already expired."}}""",
            401
        ))
        var cleared = false

        val result = AuthRepository(api) { cleared = true }.logout()

        assertTrue(result is ApiResult.Failure)
        assertTrue(cleared)
        assertEquals("/api/v1/auth/logout", server.takeRequest().path)
    }

    @Test
    fun passwordRecoveryAndVerificationUseTheDocumentedTokenRoutes() = runBlocking {
        repeat(4) { server.enqueue(jsonResponse("""{"data":{"message":"accepted"}}""")) }
        val repository = AuthRepository(api)

        assertTrue(repository.forgotPassword("ada@example.com") is ApiResult.Success)
        assertTrue(repository.resetPassword("reset-token", "a-very-long-password") is ApiResult.Success)
        assertTrue(repository.requestVerification("ada@example.com") is ApiResult.Success)
        assertTrue(repository.confirmVerification("verification-token") is ApiResult.Success)

        assertEquals("/api/v1/auth/password/forgot", server.takeRequest().path)
        assertEquals("/api/v1/auth/password/reset", server.takeRequest().path)
        assertEquals("/api/v1/auth/verification/request", server.takeRequest().path)
        assertEquals("/api/v1/auth/verification/confirm", server.takeRequest().path)
    }

    @Test
    fun customerJobsPreservePaginationQueryParameters() = runBlocking {
        server.enqueue(jsonResponse("""{"data":{"items":[],"nextCursor":null}}"""))

        val result = CustomerRepository(api).jobs(limit = 10, cursor = "cursor-2")

        assertTrue(result is ApiResult.Success)
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/customer/me/jobs?limit=10&cursor=cursor-2", request.path)
    }

    @Test
    fun providerBidUsesTheProviderJobRouteAndPayload() = runBlocking {
        server.enqueue(jsonResponse("""{"data":{"id":"bid-1"}}"""))
        val body = JsonObject().apply { addProperty("price", 25000); addProperty("currency", "NGN"); addProperty("message", "Available tomorrow"); addProperty("proposedSchedule", "2026-12-03T10:30") }

        val result = ProviderRepository(api).submitBid("job-7", body)

        assertTrue(result is ApiResult.Success)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/provider/jobs/job-7/bids", request.path)
        val sent = com.google.gson.JsonParser.parseString(request.body.readUtf8()).asJsonObject
        assertEquals(25000, sent.get("price").asInt)
        assertEquals("NGN", sent.get("currency").asString)
        assertEquals("Available tomorrow", sent.get("message").asString)
    }

    @Test
    fun adminVerificationDecisionUsesTheAdminRoute() = runBlocking {
        server.enqueue(jsonResponse("""{"data":{"status":"approved"}}"""))
        val body = JsonObject().apply { addProperty("decision", "APPROVED"); addProperty("reason", "Identity reviewed") }

        val result = AdminRepository(api).decideVerification("provider-4", body)

        assertTrue(result is ApiResult.Success)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/admin/verifications/provider-4/decision", request.path)
        val sent = com.google.gson.JsonParser.parseString(request.body.readUtf8()).asJsonObject
        assertEquals("APPROVED", sent.get("decision").asString)
        assertEquals("Identity reviewed", sent.get("reason").asString)
    }

    @Test
    fun forbiddenResponsesRemainAuthorizationFailures() = runBlocking {
        server.enqueue(jsonResponse(
            """{"detail":{"code":"FORBIDDEN","message":"You cannot access this resource."}}""",
            403
        ))

        val result = CustomerRepository(api).jobs()

        assertTrue(result is ApiResult.Failure)
        val failure = (result as ApiResult.Failure).error
        assertEquals(403, failure.httpStatus)
        assertEquals("FORBIDDEN", failure.code)
        assertFalse(failure.message.isBlank())
    }

    @Test
    fun networkFailureCanRecoverOnTheNextRequest() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
        server.enqueue(jsonResponse("""{"data":{"items":[]}}"""))
        val repository = CustomerRepository(api)

        val offline = repository.categories()
        val failedRequest = server.takeRequest()
        val reconnected = repository.categories()
        val recoveredRequest = server.takeRequest()

        assertTrue(offline is ApiResult.Failure)
        assertEquals("NETWORK_ERROR", (offline as ApiResult.Failure).error.code)
        assertEquals("/api/v1/public/categories", failedRequest.path)
        assertTrue(reconnected is ApiResult.Success)
        assertEquals("/api/v1/public/categories", recoveredRequest.path)
        assertEquals(2, server.requestCount)
    }

    private fun jsonResponse(body: String, status: Int = 200) = MockResponse()
        .setResponseCode(status)
        .addHeader("Content-Type", "application/json")
        .setBody(body)
}
