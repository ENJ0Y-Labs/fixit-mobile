package com.fixit.mobile.data.remote

import okhttp3.Cookie
import okhttp3.HttpUrl

interface SessionCookieStorage {
    fun read(): List<String>
    fun write(values: List<String>)
}

class MemorySessionCookieStorage : SessionCookieStorage {
    private var values: List<String> = emptyList()
    @Synchronized override fun read(): List<String> = values.toList()
    @Synchronized override fun write(values: List<String>) { this.values = values.toList() }
}

class InMemorySessionCookieJar(
    private val storage: SessionCookieStorage = MemorySessionCookieStorage(),
    private val apiUrl: HttpUrl? = null
) : okhttp3.CookieJar {
    private val cookies = mutableMapOf<String, Cookie>()

    init {
        apiUrl?.let { url -> storage.read().mapNotNull { Cookie.parse(url, it) }.forEach(::put) }
        pruneExpired()
    }

    @Synchronized override fun saveFromResponse(url: HttpUrl, newCookies: List<Cookie>) {
        newCookies.forEach(::put)
        pruneExpired()
        persist()
    }

    @Synchronized override fun loadForRequest(url: HttpUrl): List<Cookie> {
        pruneExpired()
        return cookies.values.filter { it.matches(url) }
    }

    @Synchronized fun csrfToken(url: HttpUrl): String? =
        cookies.values.firstOrNull { it.name == "fixit_csrf" && it.matches(url) }?.value

    @Synchronized fun clear() {
        cookies.clear()
        storage.write(emptyList())
    }

    private fun put(cookie: Cookie) {
        val key = "${cookie.domain}|${cookie.path}|${cookie.name}"
        if (cookie.expiresAt <= System.currentTimeMillis()) cookies.remove(key)
        else cookies[key] = cookie
    }

    private fun pruneExpired() {
        cookies.entries.removeAll { it.value.expiresAt <= System.currentTimeMillis() }
    }

    private fun persist() {
        storage.write(cookies.values.filter { it.persistent }.map { it.toString() })
    }
}
