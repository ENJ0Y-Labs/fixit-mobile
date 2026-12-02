package com.fixit.mobile.data.remote

import okhttp3.Cookie
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NetworkSecurityInterceptorTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun unauthorizedProtectedRequestClearsCookiesAndNotifiesSessionExpiry() {
        val apiUrl = server.url("/api/v1/").toString().toHttpUrl()
        val jar = InMemorySessionCookieJar()
        jar.saveFromResponse(apiUrl, listOf(sessionCookie(apiUrl)))
        var expired = false
        val client = OkHttpClient.Builder()
            .cookieJar(jar)
            .addInterceptor(SessionExpiryInterceptor(jar) { expired = true })
            .build()
        server.enqueue(MockResponse().setResponseCode(401))

        client.newCall(Request.Builder().url(server.url("/api/v1/customer/me")).build()).execute().use {}

        assertTrue(jar.loadForRequest(apiUrl).isEmpty())
        assertTrue(expired)
    }

    @Test
    fun unauthorizedLoginDoesNotClearAnExistingSessionOrTriggerExpiry() {
        val apiUrl = server.url("/api/v1/").toString().toHttpUrl()
        val jar = InMemorySessionCookieJar()
        jar.saveFromResponse(apiUrl, listOf(sessionCookie(apiUrl)))
        var expired = false
        val client = OkHttpClient.Builder()
            .cookieJar(jar)
            .addInterceptor(SessionExpiryInterceptor(jar) { expired = true })
            .build()
        server.enqueue(MockResponse().setResponseCode(401))

        client.newCall(Request.Builder().url(server.url("/api/v1/auth/login")).post(
            "{}".toRequestBody("application/json".toMediaType())
        ).build()).execute().use {}

        assertEquals(1, jar.loadForRequest(apiUrl).size)
        assertFalse(expired)
    }

    @Test
    fun csrfInterceptorAddsTokenOnlyToMutatingRequests() {
        val apiUrl = server.url("/api/v1/").toString().toHttpUrl()
        val jar = InMemorySessionCookieJar()
        val csrf = Cookie.Builder()
            .name("fixit_csrf")
            .value("csrf-test-token")
            .domain(apiUrl.host)
            .path("/api/v1/")
            .build()
        jar.saveFromResponse(apiUrl, listOf(csrf))
        val client = OkHttpClient.Builder()
            .cookieJar(jar)
            .addInterceptor(CsrfHeaderInterceptor(jar))
            .build()
        server.enqueue(MockResponse().setResponseCode(200))
        server.enqueue(MockResponse().setResponseCode(200))

        client.newCall(Request.Builder().url(server.url("/api/v1/customer/me")).post(
            "{}".toRequestBody("application/json".toMediaType())
        ).build()).execute().use {}
        client.newCall(Request.Builder().url(server.url("/api/v1/customer/me")).get().build()).execute().use {}

        assertEquals("csrf-test-token", server.takeRequest().getHeader("X-CSRF-Token"))
        assertEquals(null, server.takeRequest().getHeader("X-CSRF-Token"))
    }

    private fun sessionCookie(url: okhttp3.HttpUrl) = Cookie.Builder()
        .name("fixit_session")
        .value("opaque-session")
        .domain(url.host)
        .path("/api/v1/")
        .expiresAt(System.currentTimeMillis() + 60_000)
        .httpOnly()
        .build()
}
