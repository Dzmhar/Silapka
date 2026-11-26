package com.example.silapka.backend

import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.lowerCase
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Instant

/** Repozytorium użytkowników i sesji tokenów, tym razem na SQLite (Exposed). */
class UserRepository {

    fun findByEmail(email: String): User? = transaction {
        Users.select { Users.email.lowerCase() eq email.lowercase() }
            .limit(1).map { it.toUser() }.firstOrNull()
    }

    fun register(req: RegisterRequest): User {
        require(findByEmail(req.email) == null) { "user exists" }
        val key = req.email.lowercase()
        val now = Instant.now().toString()
        val id = transaction {
            Users.insert {
                it[Users.email] = key
                it[passwordHash] = hash(req.password)
                it[Users.weightKg] = req.weightKg
                it[Users.heightCm] = req.heightCm
                it[createdAt] = now
            } get Users.id
        }
        return User(id.value, key, hash(req.password), req.weightKg, req.heightCm, now)
    }

    /** Walidacja logowania: true gdy email istnieje i hasło się zgadza. */
    fun verify(email: String, password: String): Boolean {
        val user = findByEmail(email) ?: return false
        return user.passwordHash == hash(password)
    }

    fun updateProfile(email: String, weightKg: Double?, heightCm: Int?): Boolean = transaction {
        Users.update({ Users.email.lowerCase() eq email.lowercase() }) {
            if (weightKg != null) it[Users.weightKg] = weightKg
            if (heightCm != null) it[Users.heightCm] = heightCm
        }
    } > 0

    // ===== Tokeny (dawna mapa in-memory, teraz tabela) =====

    fun saveToken(token: String, email: String) = transaction {
        Tokens.insert {
            it[Tokens.token] = token
            it[Tokens.email] = email.lowercase()
        }
    }

    fun emailForToken(token: String): String? = transaction {
        Tokens.select { Tokens.token eq token }.firstOrNull()?.get(Tokens.email)
    }

    fun deleteToken(token: String) = transaction {
        Tokens.deleteWhere { Tokens.token eq token }
    }

    private fun ResultRow.toUser() = User(
        id = this[Users.id].value,
        email = this[Users.email],
        passwordHash = this[Users.passwordHash],
        weightKg = this[Users.weightKg],
        heightCm = this[Users.heightCm],
        createdAt = this[Users.createdAt]
    )

    private fun hash(password: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(password.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
