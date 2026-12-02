package com.fixit.mobile.data.remote

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionCookieJarSecurityTest {
    private val apiUrl = "https://api.example.test/api/v1/".toHttpUrl()

    @Test
    fun sessionCookieIsOnlySentToItsHostAndPath() {
        val jar = InMemorySessionCookieJar()
        val cookie = Cookie.Builder()
            .name("fixit_session")
            .value("opaque-session")
            .domain("api.example.test")
            .path("/api/v1/")
            .httpOnly()
            .secure()
            .build()

        jar.saveFromResponse(apiUrl, listOf(cookie))

        assertEquals(1, jar.loadForRequest(apiUrl).size)
        assertTrue(jar.loadForRequest("https://api.example.test/".toHttpUrl()).isEmpty())
        assertTrue(jar.loadForRequest("https://attacker.example/api/v1/".toHttpUrl()).isEmpty())
    }

    @Test
    fun csrfTokenIsScopedToTheApiHostAndPath() {
        val jar = InMemorySessionCookieJar()
        val csrf = Cookie.Builder()
            .name("fixit_csrf")
            .value("csrf-token")
            .domain("api.example.test")
            .path("/api/v1/")
            .secure()
            .build()

        jar.saveFromResponse(apiUrl, listOf(csrf))

        assertEquals("csrf-token", jar.csrfToken(apiUrl))
        assertEquals(null, jar.csrfToken("https://attacker.example/api/v1/".toHttpUrl()))
        assertEquals(null, jar.csrfToken("https://api.example.test/".toHttpUrl()))
    }

    @Test
    fun expiredSessionCookieIsNotRetained() {
        val jar = InMemorySessionCookieJar()
        val expired = Cookie.Builder()
            .name("fixit_session")
            .value("expired-session")
            .domain("api.example.test")
            .path("/api/v1/")
            .expiresAt(System.currentTimeMillis() - 1_000)
            .build()

        jar.saveFromResponse(apiUrl, listOf(expired))

        assertTrue(jar.loadForRequest(apiUrl).isEmpty())
    }

    @Test
    fun clearingSessionJarRemovesAllCredentials() {
        val jar = InMemorySessionCookieJar()
        val cookie = Cookie.Builder()
            .name("fixit_session")
            .value("opaque-session")
            .domain("api.example.test")
            .path("/api/v1/")
            .build()
        jar.saveFromResponse(apiUrl, listOf(cookie))

        jar.clear()

        assertTrue(jar.loadForRequest(apiUrl).isEmpty())
    }
}
