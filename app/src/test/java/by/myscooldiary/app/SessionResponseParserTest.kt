package by.myscooldiary.app

import by.myscooldiary.app.data.AuthSession
import by.myscooldiary.app.util.SessionResponseParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.ExperimentalSerializationApi
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalSerializationApi::class)
class SessionResponseParserTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun parse(body: String, previous: AuthSession? = null) =
        SessionResponseParser.parse(body, json, previous, 1_000L)

    @Test
    fun parsesBothTokens() {
        val session = parse("""{"authToken":"a","refreshToken":"r"}""")
        assertEquals("a", session.authToken)
        assertEquals("r", session.refreshToken)
        assertEquals(1_000L, session.issuedAt)
    }

    @Test
    fun parsesSnakeCaseAndAlternativeAuthKey() {
        val session = parse("""{"access_token":"a2","refresh_token":"r2"}""")
        assertEquals("a2", session.authToken)
        assertEquals("r2", session.refreshToken)
    }

    @Test
    fun keepsPreviousRefreshTokenWhenResponseHasOnlyAuthToken() {
        val previous = AuthSession("old", "refresh-kept", 0L)
        val session = parse("""{"authToken":"new"}""", previous)
        assertEquals("new", session.authToken)
        assertEquals("refresh-kept", session.refreshToken)
    }

    @Test(expected = Exception::class)
    fun rejectsInvalidResponse() {
        parse("""{"unexpected":true}""")
    }
}
