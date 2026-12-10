package com.example.silapka.motyw

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Kolory z makiet: czarne tło, ciemnoszare karty, biały akcent (monochromatycznie)
object Kolory {
    val Tlo = Color(0xFF000000)
    val Karta = Color(0xFF111111)
    val KartaJasniejsza = Color(0xFF1C1C1C)
    val Ramka = Color(0xFF2A2A2A)
    val Tekst = Color(0xFFFFFFFF)
    val TekstSzary = Color(0xFF8E8E8E)
    val Blad = Color(0xFFFF6B6B)
}

@Composable
fun MotywAplikacji(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Kolory.Tekst,
            onPrimary = Kolory.Tlo,
            background = Kolory.Tlo,
            onBackground = Kolory.Tekst,
            surface = Kolory.Karta,
            onSurface = Kolory.Tekst,
            surfaceVariant = Kolory.KartaJasniejsza,
            onSurfaceVariant = Kolory.TekstSzary,
            outline = Kolory.Ramka,
            error = Kolory.Blad
        ),
        content = content
    )
}
