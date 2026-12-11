package by.myscooldiary.app.util

import by.myscooldiary.app.data.AuthSession
import by.myscooldiary.app.data.api.ApiException
import by.myscooldiary.app.data.api.dto.LoginResponseDto
import kotlinx.serialization.json.Json

/**
 * Decodes an auth/refresh response without ever wiping a still-valid refresh
 * token: some responses only return a new auth token.
 */
object SessionResponseParser {
    fun parse(
        body: String,
        json: Json,
        previous: AuthSession?,
        nowMillis: Long,
    ): AuthSession {
        val dto = runCatching {
            json.decodeFromString(LoginResponseDto.serializer(), body)
        }.getOrNull() ?: throw ApiException(null, "Invalid session response")

        val auth = dto.resolvedAuthToken?.trim().orEmpty()
        if (auth.isEmpty()) throw ApiException(null, "Invalid session response")
        val refresh = dto.resolvedRefreshToken?.trim().takeIf { it?.isNotEmpty() == true }
            ?: previous?.refreshToken.orEmpty()
        if (refresh.isEmpty()) throw ApiException(null, "Invalid session response")
        return AuthSession(auth, refresh, nowMillis)
    }
}
