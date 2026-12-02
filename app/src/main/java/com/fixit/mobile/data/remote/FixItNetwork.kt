package com.fixit.mobile.data.remote

import android.content.Context
import okhttp3.HttpUrl.Companion.toHttpUrl
import com.fixit.mobile.BuildConfig
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.net.URI
import java.util.concurrent.TimeUnit

object ApiConfig {
    val baseUrl: String get() = BuildConfig.API_BASE_URL.trim().let { if (it.endsWith("/")) it else "$it/" }
    fun isConfigured(): Boolean = runCatching {
        val parsed = URI(baseUrl)
        (parsed.scheme == "http" || parsed.scheme == "https") &&
            !parsed.host.isNullOrBlank() && parsed.path.orEmpty().contains("/api/v1/")
    }.getOrDefault(false)
}

class InMemorySessionCookieJar : CookieJar {
    private val cookies = mutableMapOf<String, Cookie>()
    @Synchronized override fun saveFromResponse(url: HttpUrl, newCookies: List<Cookie>) {
        newCookies.forEach { cookie ->
            val key = cookie.domain + "|" + cookie.path + "|" + cookie.name
            if (cookie.expiresAt <= System.currentTimeMillis()) cookies.remove(key) else cookies[key] = cookie
        }
    }
    @Synchronized override fun loadForRequest(url: HttpUrl): List<Cookie> {
        cookies.entries.removeAll { it.value.expiresAt <= System.currentTimeMillis() }
        return cookies.values.filter { it.matches(url) }
    }
    @Synchronized fun csrfToken(url: HttpUrl): String? =
        cookies.values.firstOrNull { it.name == "fixit_csrf" && it.matches(url) }?.value

    @Synchronized fun clear() = cookies.clear()
}

class CsrfHeaderInterceptor(
    private val sessionCookieJar: InMemorySessionCookieJar
) : okhttp3.Interceptor {
    override fun intercept(chain: okhttp3.Interceptor.Chain): okhttp3.Response {
        val request = chain.request()
        if (request.method in setOf("GET", "HEAD", "OPTIONS")) {
            return chain.proceed(request)
        }
        val token = sessionCookieJar.csrfToken(request.url)
        val protectedRequest = if (token.isNullOrBlank()) request else {
            request.newBuilder().header("X-CSRF-Token", token).build()
        }
        return chain.proceed(protectedRequest)
    }
}

object FixItNetwork {
    @Volatile private var configuredCookieJar: InMemorySessionCookieJar? = null
    val sessionCookieJar: InMemorySessionCookieJar
        get() = configuredCookieJar ?: synchronized(this) {
            configuredCookieJar ?: InMemorySessionCookieJar().also { configuredCookieJar = it }
        }

    fun initialize(context: Context) {
        synchronized(this) {
            if (configuredCookieJar == null) configuredCookieJar = InMemorySessionCookieJar(
                EncryptedSessionCookieStorage(context), ApiConfig.baseUrl.toHttpUrl()
            )
        }
    }
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder().cookieJar(sessionCookieJar)
            .addInterceptor(CsrfHeaderInterceptor(sessionCookieJar))
            .addInterceptor { chain ->
                val response = chain.proceed(chain.request())
                if (response.code == 401) sessionCookieJar.clear()
                response
            }
            .connectTimeout(20, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS).callTimeout(45, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true).build()
    }
    val api: FixItApi by lazy {
        require(ApiConfig.isConfigured()) { "Set FIXIT_API_BASE_URL to the backend /api/v1/ URL." }
        Retrofit.Builder().baseUrl(ApiConfig.baseUrl).client(client)
            .addConverterFactory(GsonConverterFactory.create()).build().create(FixItApi::class.java)
    }
}
