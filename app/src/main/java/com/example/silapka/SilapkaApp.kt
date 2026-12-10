package com.example.silapka

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import java.io.IOException

/** Monochromatyczny, ciemny motyw — zgodnie z opisem w README. */
@Composable
fun SilapkaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFFFFFFF),
            onPrimary = Color(0xFF000000),
            background = Color(0xFF0B0B0B),
            onBackground = Color(0xFFEDEDED),
            surface = Color(0xFF121212),
            onSurface = Color(0xFFEDEDED),
            surfaceVariant = Color(0xFF1C1C1C),
            onSurfaceVariant = Color(0xFFB4B4B4),
            outline = Color(0xFF3A3A3A),
            error = Color(0xFFFF6B6B)
        ),
        content = content
    )
}

/** Zalogowana sesja: token Bearer + e-mail. */
data class AuthSession(val token: String, val email: String)

@Composable
fun SilapkaApp() {
    var session by remember { mutableStateOf<AuthSession?>(null) }

    SilapkaTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            val current = session
            if (current == null) {
                LoginScreen(
                    onAuthenticated = { token, email -> session = AuthSession(token, email) }
                )
            } else {
                DashboardScreen(
                    session = current,
                    onLogout = { session = null }
                )
            }
        }
    }
}

/** Ludzkie komunikaty z wyjątków API — te same dla logowania i dashboardu. */
fun messageFor(error: Throwable): String = when (error) {
    is Api.ApiException -> when (error.code) {
        401 -> "Zły e-mail lub hasło"
        409 -> "Taki użytkownik już istnieje"
        else -> error.message ?: "Błąd ${error.code}"
    }
    is IOException -> "Brak połączenia z backendem pod ${Api.BASE_URL} (${error.message})"
    else -> error.message ?: "Nieznany błąd"
}
