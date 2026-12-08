package by.myscooldiary.app.data.api

import android.webkit.CookieManager
import by.myscooldiary.app.data.AuthSession
import by.myscooldiary.app.data.TokenStore
import by.myscooldiary.app.data.api.dto.ClassesResponseDto
import by.myscooldiary.app.data.api.dto.DiaryDayDto
import by.myscooldiary.app.data.api.dto.FinalMarksDto
import by.myscooldiary.app.data.api.dto.LoginResponseDto
import kotlinx.serialization.json.JsonElement
import by.myscooldiary.app.data.api.dto.MeDto
import by.myscooldiary.app.data.api.dto.SchoolYearDto
import by.myscooldiary.app.data.api.dto.SubjectDto
import by.myscooldiary.app.data.api.dto.TimeActivityDto
import by.myscooldiary.app.data.api.dto.WeekActivityDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.serializer
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

open class ApiException(val code: Int? = null, message: String? = null) : Exception(message)
class UnauthorizedException : ApiException(401, "Unauthorized")

@Serializable
data class ParentLoginRequest(val login: String, val password: String)

private data class HttpResult(val code: Int, val body: String)

/**
 * Direct client for https://diary.e-schools.by/api/v1.
 *
 * The token is sent verbatim in `Authorization` (no Bearer prefix) and the
 * explicit `User-Agent: MyScoolDiary/1.0` is required: the server rejects generic
 * client UAs such as okhttp/curl with 502.
 */
@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
class ESchoolApi(
    private val tokenStore: TokenStore,
    private val baseUrl: String = "https://diary.e-schools.by/api/v1",
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        namingStrategy = JsonNamingStrategy.Builtins.SnakeCase
    }

    suspend fun loginParent(login: String, password: String): AuthSession {
        val body = json.encodeToString(
            ParentLoginRequest.serializer(),
            ParentLoginRequest(login, password),
        )
        val result = send("POST", url("auth/login/parent"), body, "application/json", null)
        requireSuccess(result)
        return parseSession(result.body).also { tokenStore.save(it) }
    }

    suspend fun refreshIfNeeded() {
        val current = tokenStore.load() ?: return
        if (nowMillis() - current.issuedAt > 3_300_000L) {
            try {
                refresh()
            } catch (e: UnauthorizedException) {
                throw e
            } catch (e: Exception) {
                // A transient failure must not block startup with a valid token.
            }
        }
    }

    suspend fun bells(school: String): JsonElement =
        authorized("education/diary/schools/$school/bells/whole", JsonElement.serializer())

    suspend fun me(): MeDto = authorized("admin/auth/me", MeDto.serializer())
    suspend fun schoolYear(): SchoolYearDto = authorized("education/diary/school_year", SchoolYearDto.serializer())
    suspend fun timeActivities(): List<TimeActivityDto> =
        authorized("education/diary/time_activities", serializer())

    suspend fun weekActivities(): List<WeekActivityDto> =
        authorized("education/diary/time_activities/week_activities", serializer())

    suspend fun classes(school: String, student: String, from: String, to: String): ClassesResponseDto =
        authorized(
            path = "education/diary/schools/$school/students/$student/classes",
            serializer = ClassesResponseDto.serializer(),
            method = "POST",
            body = json.encodeToString(DateRangeRequest.serializer(), DateRangeRequest(from, to)),
            contentType = "application/json",
        )

    suspend fun lessons(school: String, clazz: String, student: String, week: String): List<DiaryDayDto> =
        authorized(
            path = "education/diary/schools/$school/classes/$clazz/students/$student/lessons",
            serializer = serializer(),
            query = mapOf("week_activity_uuid" to week),
        )

    suspend fun subjects(school: String, clazz: String, student: String): List<SubjectDto> =
        authorized(
            path = "education/diary/schools/$school/classes/$clazz/students/$student/educational_subjects",
            serializer = serializer(),
        )

    suspend fun finalMarks(school: String, clazz: String, student: String): FinalMarksDto =
        authorized(
            path = "education/diary/schools/$school/classes/$clazz/students/$student/final/whole",
            serializer = FinalMarksDto.serializer(),
        )

    private suspend fun <T> authorized(
        path: String,
        serializer: KSerializer<T>,
        method: String = "GET",
        query: Map<String, String> = emptyMap(),
        body: String? = null,
        contentType: String? = null,
        retried: Boolean = false,
    ): T {
        val token = tokenStore.load()?.authToken
        val result = send(method, url(path, query), body, contentType, token)
        if (result.code == 401) {
            if (retried) throw UnauthorizedException()
            refresh()
            return authorized(path, serializer, method, query, body, contentType, retried = true)
        }
        requireSuccess(result)
        return json.decodeFromString(serializer, result.body)
    }

    private suspend fun refresh(): AuthSession {
        val current = tokenStore.load() ?: throw UnauthorizedException()
        val result = send("PUT", url("auth/refresh"), current.refreshToken, "text/plain", null)
        if (result.code == 401) throw UnauthorizedException()
        requireSuccess(result)
        return parseSession(result.body).also { tokenStore.save(it) }
    }

    private fun parseSession(body: String): AuthSession {
        val dto = json.decodeFromString(LoginResponseDto.serializer(), body)
        return AuthSession(dto.authToken.trim(), dto.refreshToken.trim(), nowMillis())
    }

    private fun requireSuccess(result: HttpResult) {
        if (result.code !in 200..299) throw ApiException(result.code, "HTTP ${result.code}")
    }

    private fun url(path: String, query: Map<String, String> = emptyMap()): String {
        val normalized = path.removePrefix("/")
        val base = "$baseUrl/$normalized"
        if (query.isEmpty()) return base
        val encoded = query.entries.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
        }
        return "$base?$encoded"
    }

    private suspend fun send(
        method: String,
        url: String,
        body: String?,
        contentType: String?,
        token: String?,
    ): HttpResult = withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.setRequestProperty("User-Agent", "MyScoolDiary/1.0")
        connection.setRequestProperty("Accept", "application/json")
        contentType?.let { connection.setRequestProperty("Content-Type", it) }
        token?.let { connection.setRequestProperty("Authorization", it.trim()) }
        runCatching { CookieManager.getInstance().getCookie(url) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?.let { connection.setRequestProperty("Cookie", it) }

        if (body != null) {
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }

        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        connection.disconnect()
        HttpResult(code, text)
    }
}

@Serializable
private data class DateRangeRequest(val from: String, val to: String)
