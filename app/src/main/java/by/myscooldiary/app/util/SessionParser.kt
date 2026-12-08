package by.myscooldiary.app.util

import by.myscooldiary.app.data.AuthSession
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Parses `localStorage["e-school-auth-diary"]` written by the web app. */
object SessionParser {
    fun parse(value: String): Pair<AuthSession, String?>? = runCatching {
        val unescaped = Json.decodeFromString<String>(value)
        val root = Json.parseToJsonElement(unescaped) as? JsonObject ?: return null

        fun string(obj: JsonObject, vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
            (obj[key] as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
        }

        val auth = string(root, "authToken", "auth_token").orEmpty()
        val refresh = string(root, "refreshToken", "refresh_token").orEmpty()
        if (auth.isEmpty() || refresh.isEmpty()) return null

        val issued = (root["issuedAt"] as? JsonPrimitive)?.content?.toDoubleOrNull()
            ?: System.currentTimeMillis().toDouble()
        val seconds = if (issued < 10_000_000_000) issued else issued / 1000.0

        fun activeChild(element: JsonElement?): String? = when (element) {
            is JsonPrimitive -> element.content.trim().takeIf { it.isNotEmpty() }
            is JsonObject -> string(element, "profile_id", "profileId", "id")
            else -> null
        }

        val child = activeChild(root["activeChild"])
            ?: activeChild((root["person"] as? JsonObject)?.get("activeChild"))

        AuthSession(auth, refresh, (seconds * 1000).toLong()) to child
    }.getOrNull()
}
