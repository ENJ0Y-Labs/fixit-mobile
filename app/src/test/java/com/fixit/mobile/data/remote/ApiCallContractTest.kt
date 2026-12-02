package com.fixit.mobile.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class ApiCallContractTest {
    @Test
    fun parsesFastApiDetailCodeAndMessage() {
        val failure = parseApiFailure(
            409,
            """{"detail":{"code":"BID_ALREADY_SUBMITTED","message":"A bid already exists for this job."}}""",
            "3"
        )

        assertEquals("BID_ALREADY_SUBMITTED", failure.code)
        assertEquals("A bid already exists for this job.", failure.message)
        assertEquals(409, failure.httpStatus)
        assertEquals("3", failure.retryAfter)
    }

    @Test
    fun preservesUsefulFallbackForValidationErrors() {
        val failure = parseApiFailure(422, """{"detail":[{"msg":"Field required"}]}""", null)

        assertEquals("HTTP_422", failure.code)
        assertEquals("Some information is invalid. Review it and try again.", failure.message)
    }

    @Test
    fun handlesMalformedErrorBodiesWithoutCrashing() {
        val failure = parseApiFailure(503, "not-json", null)

        assertEquals("HTTP_503", failure.code)
        assertEquals("The server could not complete the request. Try again later.", failure.message)
    }
}
