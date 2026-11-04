package com.example.silapka.backend

import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** Prosty repozytorium użytkowników in-memory (później Room/SQL po stronie serwera). */
class UserRepository {
    private val users = ConcurrentHashMap<String, User>() // klucz: email (lowercase)
    private val nextId = AtomicLong(1)

    fun findByEmail(email: String): User? = users[email.lowercase()]

    fun register(email: String, password: String): User {
        val key = email.lowercase()
        require(!users.containsKey(key)) { "user exists" }
        val user = User(
            id = nextId.getAndIncrement(),
            email = key,
            passwordHash = hash(password),
            createdAt = Instant.now().toString()
        )
        users[key] = user
        return user
    }

    /** Walidacja logowania: true gdy email istnieje i hasło się zgadza. */
    fun verify(email: String, password: String): Boolean {
        val user = findByEmail(email) ?: return false
        return user.passwordHash == hash(password)
    }

    private fun hash(password: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(password.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
