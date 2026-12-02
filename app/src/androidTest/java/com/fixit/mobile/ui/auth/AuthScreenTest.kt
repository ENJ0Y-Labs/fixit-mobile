package com.fixit.mobile.ui.auth

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.fetchSemanticsNodes
import com.fixit.mobile.data.remote.FixItApi
import com.fixit.mobile.data.repository.AuthRepository
import com.fixit.mobile.ui.theme.FixItTheme
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class AuthScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var server: MockWebServer
    private lateinit var repository: AuthRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/api/v1/"))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FixItApi::class.java)
        repository = AuthRepository(api) {}
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun blankLoginShowsValidationWithoutCallingBackend() {
        composeRule.setContent {
            FixItTheme { AuthScreen(repository = repository, onAuthenticated = {}) }
        }

        composeRule.onNodeWithText("Sign in").performClick()
        composeRule.onNodeWithText("Enter your email and password.").assertIsDisplayed()
        assertFalse(server.requestCount > 0)
    }

    @Test
    fun registrationRequiresANameBeforeSendingRequest() {
        composeRule.setContent {
            FixItTheme { AuthScreen(repository = repository, onAuthenticated = {}) }
        }

        composeRule.onNodeWithText("Create a customer or provider account").performClick()
        composeRule.onNodeWithText("Create account").performClick()

        composeRule.onNodeWithText("Enter your full name.").assertIsDisplayed()
        assertFalse(server.requestCount > 0)
    }

    @Test
    fun loginRejectsAnAccountWhoseBackendRoleDiffersFromSelectedRole() {
        server.enqueue(jsonResponse(
            """{"data":{"user":{"id":"p-1","name":"Provider","email":"provider@example.com","role":"provider"}}}"""
        ))
        server.enqueue(jsonResponse("""{"data":{"message":"signed_out"}}"""))
        var authenticated = false

        composeRule.setContent {
            FixItTheme {
                AuthScreen(repository = repository, onAuthenticated = { authenticated = true })
            }
        }
        composeRule.onNodeWithText("Email address").performTextInput("provider@example.com")
        composeRule.onNodeWithText("Password").performTextInput("long-password")
        composeRule.onNodeWithText("Sign in").performClick()

        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText(
                "This account belongs to the provider workspace. Select the matching role and sign in again."
            ).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(
            "This account belongs to the provider workspace. Select the matching role and sign in again."
        ).assertIsDisplayed()
        assertFalse(authenticated)
        assertEquals(2, server.requestCount)
    }

    private fun jsonResponse(body: String) = MockResponse()
        .setResponseCode(200)
        .addHeader("Content-Type", "application/json")
        .setBody(body)
}
