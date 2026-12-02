package com.fixit.mobile.data.remote

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionCookiePersistenceTest {
    private val apiUrl = "https://api.example.test/api/v1/".toHttpUrl()

    @Test
    fun persistentSessionAndCsrfCookiesAreRestoredByANewJar() {
        val storage = MemorySessionCookieStorage()
        val first = InMemorySessionCookieJar(storage, apiUrl)
        val session = Cookie.Builder().name("fixit_session").value("opaque-session")
            .domain("api.example.test").path("/").expiresAt(System.currentTimeMillis() + 60_000)
            .httpOnly().secure().build()
        val csrf = Cookie.Builder().name("fixit_csrf").value("csrf-value")
            .domain("api.example.test").path("/").expiresAt(System.currentTimeMillis() + 60_000)
            .secure().build()
        first.saveFromResponse(apiUrl, listOf(session, csrf))

        val restored = InMemorySessionCookieJar(storage, apiUrl)

        assertEquals("opaque-session", restored.loadForRequest(apiUrl).first { it.name == "fixit_session" }.value)
        assertEquals("csrf-value", restored.csrfToken(apiUrl))
        restored.clear()
        assertTrue(InMemorySessionCookieJar(storage, apiUrl).loadForRequest(apiUrl).isEmpty())
    }
}
