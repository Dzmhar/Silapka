package com.example.silapka

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Minimalny klient HTTP na HttpURLConnection + kotlinx.serialization.
 * Bez Ktor/Retrofit = jedna rzecz mniej do wersji i zależności.
 * Wołania są synchroniczne — wywołujemy je z Dispatchers.IO.
 */
object Api {

    /** Emulator ma własny localhost, więc host komputera widać pod 10.0.2.2. Na telefonie: IP komputera. */
    const val BASE_URL = "http://192.168.0.155:8080"

    private val json = Json { ignoreUnknownKeys = true }

    class ApiException(val code: Int, message: String) : Exception(message)

    @Serializable data class LoginRequest(val email: String, val password: String)
    @Serializable data class LoginResponse(val token: String, val email: String)
    @Serializable data class ErrorResponse(val error: String)
    @Serializable data class MeResponse(val email: String, val weightKg: String, val heightCm: String)
    @Serializable data class CompletedSet(
        val id: Long,
        val exerciseId: Long,
        val exerciseName: String,
        val setNumber: Int,
        val weightKg: Double,
        val reps: Int,
        val completed: Boolean
    )
    @Serializable data class Session(
        val id: Long,
        val ownerEmail: String,
        val planId: Long? = null,
        val startedAt: String,
        val durationSeconds: Int? = null,
        val totalTonnageKg: Double = 0.0,
        val sets: List<CompletedSet> = emptyList()
    )

    private fun request(method: String, path: String, body: String? = null, token: String? = null): String {
        val connection = URL(BASE_URL + path).openConnection() as HttpURLConnection
        connection.apply {
            requestMethod = method
            connectTimeout = 5000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json")
            token?.let { setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) {
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
                outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
        }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        connection.disconnect()
        if (code !in 200..299) {
            val message = runCatching { json.decodeFromString<ErrorResponse>(text).error }.getOrDefault("HTTP $code")
            throw ApiException(code, message)
        }
        return text
    }

    /** 200 -> LoginResponse(token, email); 401 -> ApiException("bad email or password"). */
    fun login(email: String, password: String): LoginResponse =
        json.decodeFromString(request("POST", "/api/auth/login", json.encodeToString(LoginRequest(email, password))))

    /** 201 = utworzono; 409 = "user exists". Token zwracany przy rejestracji jest pusty, więc po rejestracji i tak robimy login. */
    fun register(email: String, password: String) {
        request("POST", "/api/auth/register", json.encodeToString(LoginRequest(email, password)))
    }

    fun me(token: String): MeResponse =
        json.decodeFromString(request("GET", "/api/auth/me", token = token))

    fun sessions(token: String): List<Session> =
        json.decodeFromString(request("GET", "/api/sessions", token = token))
}
