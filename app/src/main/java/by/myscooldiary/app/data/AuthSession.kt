package by.myscooldiary.app.data

data class AuthSession(
    val authToken: String,
    val refreshToken: String,
    val issuedAt: Long,
)
