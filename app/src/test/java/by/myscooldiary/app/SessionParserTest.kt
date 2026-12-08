package by.myscooldiary.app

import by.myscooldiary.app.util.SessionParser
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionParserTest {
    private fun encode(json: String): String =
        Json.encodeToString(kotlinx.serialization.serializer<String>(), json)

    @Test
    fun parsesCamelCaseSession() {
        val raw = encode(
            """{"authToken":" a ","refreshToken":" r ","issuedAt":1764585600000,"activeChild":{"profileId":"42"}}""",
        )
        val result = SessionParser.parse(raw)!!
        assertEquals("a", result.first.authToken)
        assertEquals("r", result.first.refreshToken)
        assertEquals("42", result.second)
        assertEquals(1764585600000L, result.first.issuedAt)
    }

    @Test
    fun parsesSnakeCaseSession() {
        val raw = encode(
            """{"auth_token":"a2","refresh_token":"r2","issuedAt":1764585600,"person":{"activeChild":"77"}}""",
        )
        val result = SessionParser.parse(raw)!!
        assertEquals("a2", result.first.authToken)
        assertEquals("77", result.second)
        assertEquals(1764585600000L, result.first.issuedAt)
    }

    @Test
    fun rejectsIncompleteSession() {
        assertNull(SessionParser.parse(encode("""{"authToken":"a"}""")))
        assertNull(SessionParser.parse(encode("""{}""")))
    }
}
