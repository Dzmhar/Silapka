package com.example.silapka.backend

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Hashowanie haseł: PBKDF2-HMAC-SHA256 z losową solą (wbudowane w JDK, bez dodatkowych bibliotek).
// Dokument podaje Argon2id jako przykład – PBKDF2 też jest bezpiecznym, solonym skrótem.
// Format w kolumnie hash_hasla: pbkdf2_sha256$iteracje$sol$skrot
object Hasla {
    private const val ITERACJE = 120_000
    private const val DLUGOSC_BITY = 256
    private val losowe = SecureRandom()

    fun zahashuj(haslo: String): String {
        val sol = ByteArray(16).also { losowe.nextBytes(it) }
        val skrot = pbkdf2(haslo, sol, ITERACJE)
        val b64 = Base64.getEncoder()
        return "pbkdf2_sha256\$$ITERACJE\$${b64.encodeToString(sol)}\$${b64.encodeToString(skrot)}"
    }

    // sprawdzamy hasło liczac skrót jeszcze raz z tą samą solą
    fun sprawdz(haslo: String, zapisany: String): Boolean {
        val czesci = zapisany.split("$")
        if (czesci.size != 4 || czesci[0] != "pbkdf2_sha256") return false
        val dec = Base64.getDecoder()
        val wyliczony = pbkdf2(haslo, dec.decode(czesci[2]), czesci[1].toInt())
        return MessageDigest.isEqual(wyliczony, dec.decode(czesci[3]))
    }

    private fun pbkdf2(haslo: String, sol: ByteArray, iteracje: Int): ByteArray {
        val spec = PBEKeySpec(haslo.toCharArray(), sol, iteracje, DLUGOSC_BITY)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}
