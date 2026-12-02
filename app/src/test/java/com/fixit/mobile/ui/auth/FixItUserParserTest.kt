package com.fixit.mobile.ui.auth

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FixItUserParserTest {
    @Test fun parsesLoginEnvelopeAndRole() {
        val payload = JsonParser.parseString("""{"data":{"user":{"id":"1","name":"Ada","email":"ada@example.com","role":"provider","emailVerified":true}}}""").asJsonObject
        assertEquals("provider", parseFixItUser(payload)?.role)
        assertEquals(true, parseFixItUser(payload)?.emailVerified)
    }

    @Test fun parsesCurrentSessionEnvelope() {
        val payload = JsonParser.parseString("""{"data":{"id":"2","name":"Admin","email":"admin@example.com","role":"admin"}}""").asJsonObject
        assertEquals("admin", parseFixItUser(payload)?.role)
    }

    @Test fun rejectsUnknownRole() {
        val payload = JsonParser.parseString("""{"data":{"user":{"role":"superuser"}}}""").asJsonObject
        assertNull(parseFixItUser(payload))
    }
}
