package com.example.silapka

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Liczby pokazywane na ekranie głównym — policzone z /api/auth/me i /api/sessions. */
data class DashboardStats(
    val weightKg: String,
    val heightCm: String,
    val sessionCount: Int,
    val tonnageKg: Double,
    val tonnageLast7Days: Double,
    val setCount: Int,
    val bestWeightKg: Double,
    val bestExercise: String,
    val lastSessionAt: String
)

private fun buildStats(me: Api.MeResponse, sessions: List<Api.Session>): DashboardStats {
    val cutoff = Instant.now().minus(7, ChronoUnit.DAYS)
    val last = sessions.maxByOrNull { it.startedAt }
    val best = sessions.flatMap { it.sets }.maxByOrNull { it.weightKg }
    val lastShown = last?.startedAt?.let { raw ->
        runCatching {
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                .withZone(ZoneId.systemDefault())
                .format(Instant.parse(raw))
        }.getOrDefault(raw)
    } ?: "brak"

    return DashboardStats(
        weightKg = me.weightKg,
        heightCm = me.heightCm,
        sessionCount = sessions.size,
        tonnageKg = sessions.sumOf { it.totalTonnageKg },
        tonnageLast7Days = sessions.filter { session ->
            runCatching { Instant.parse(session.startedAt).isAfter(cutoff) }.getOrDefault(false)
        }.sumOf { it.totalTonnageKg },
        setCount = sessions.sumOf { it.sets.size },
        bestWeightKg = best?.weightKg ?: 0.0,
        bestExercise = best?.exerciseName ?: "brak serii",
        lastSessionAt = lastShown
    )
}

private fun fmt(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)

/** Ekran główny po zalogowaniu: statystyki z backendu. */
@Composable
fun DashboardScreen(session: AuthSession, onLogout: () -> Unit) {
    var stats by remember(session.token) { mutableStateOf<DashboardStats?>(null) }
    var message by remember(session.token) { mutableStateOf<String?>(null) }
    var busy by remember(session.token) { mutableStateOf(true) }
    var refreshKey by remember(session.token) { mutableStateOf(0) }

    LaunchedEffect(refreshKey, session.token) {
        busy = true
        message = null
        runCatching {
            withContext(Dispatchers.IO) {
                val me = Api.me(session.token)
                val sessions = Api.sessions(session.token)
                buildStats(me, sessions)
            }
        }.onSuccess { stats = it }.onFailure { error -> message = messageFor(error) }
        busy = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Ekran główny", style = MaterialTheme.typography.headlineMedium)
                Text(
                    session.email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                TextButton(onClick = { refreshKey++ }, enabled = !busy) { Text("Odśwież") }
                TextButton(onClick = onLogout) { Text("Wyloguj") }
            }
        }

        Spacer(Modifier.height(20.dp))

        val loaded = stats
        val problem = message

        when {
            loaded == null && busy -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text("Wczytywanie statystyk…", style = MaterialTheme.typography.bodyMedium)
            }

            problem != null && loaded == null ->
                Text(problem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)

            loaded != null -> {
                if (loaded.sessionCount == 0) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(
                            "Nie masz jeszcze żadnego treningu. Backend już odpowiada — statystyki pojawią się po pierwszej sesji.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Treningi", loaded.sessionCount.toString(), "w sumie", Modifier.weight(1f))
                    StatCard("Tonaż", "${fmt(loaded.tonnageKg)} kg", "wszystkie sesje", Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Tonaż 7 dni", "${fmt(loaded.tonnageLast7Days)} kg", "ostatni tydzień", Modifier.weight(1f))
                    StatCard("Serie", loaded.setCount.toString(), "zapisane", Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Rekord", "${fmt(loaded.bestWeightKg)} kg", loaded.bestExercise, Modifier.weight(1f))
                    StatCard("Ostatni trening", loaded.lastSessionAt, "data rozpoczęcia", Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Masa ciała", loaded.weightKg, "z profilu", Modifier.weight(1f))
                    StatCard("Wzrost", loaded.heightCm, "z profilu", Modifier.weight(1f))
                }

                if (busy) {
                    Spacer(Modifier.height(14.dp))
                    Text("Odświeżanie…", style = MaterialTheme.typography.labelMedium)
                }
                val warning = message
                if (warning != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(warning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "Backend: ${Api.BASE_URL}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
