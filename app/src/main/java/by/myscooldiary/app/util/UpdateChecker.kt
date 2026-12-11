package by.myscooldiary.app.util

import by.myscooldiary.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val tag: String,
    val releaseUrl: String,
    val apkUrl: String,
)

sealed interface UpdateResult {
    data class Available(val info: UpdateInfo) : UpdateResult
    data object None : UpdateResult
    data object Error : UpdateResult
}

/** Checks the latest GitHub release without adding any new dependencies. */
class UpdateChecker(
    private val releasesUrl: String = "https://api.github.com/repos/aldk50/myscooldiary_android/releases/latest",
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun check(): UpdateResult = withContext(Dispatchers.IO) {
        runCatching<UpdateResult> {
            val connection = URL(releasesUrl).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("User-Agent", "MyScoolDiary/1.0")
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    UpdateResult.Error
                } else {
                    val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val root = json.parseToJsonElement(body) as? JsonObject
                    if (root == null) {
                        UpdateResult.Error
                    } else {
                        val tag = (root["tag_name"] as? JsonPrimitive)?.content?.trim().orEmpty()
                        val releaseUrl = (root["html_url"] as? JsonPrimitive)?.content.orEmpty()
                        val apkUrl = (root["assets"] as? JsonArray)
                            ?.mapNotNull { it as? JsonObject }
                            ?.firstOrNull { asset ->
                                (asset["name"] as? JsonPrimitive)?.content.orEmpty()
                                    .endsWith(".apk", ignoreCase = true)
                            }
                            ?.let { (it["browser_download_url"] as? JsonPrimitive)?.content }
                            .orEmpty()
                        when {
                            tag.isEmpty() || apkUrl.isEmpty() -> UpdateResult.Error
                            !isNewer(tag, BuildConfig.VERSION_NAME) -> UpdateResult.None
                            else -> UpdateResult.Available(UpdateInfo(tag, releaseUrl, apkUrl))
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(UpdateResult.Error)
    }

    /** Compares numeric parts: v1.0.10 is newer than 1.0.9. */
    fun isNewer(latest: String, current: String): Boolean {
        val a = latest.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val b = current.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrElse(i) { 0 }
            val right = b.getOrElse(i) { 0 }
            if (left != right) return left > right
        }
        return false
    }
}
