package com.example.silapka.backend

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

// Wszystkie daty w bazie zapisujemy w UTC jako tekst o stałej długości,
// np. "2026-12-11T09:30:00Z" – dzięki temu porównanie tekstów = porównanie dat.
object Czas {
    private val format = DateTimeFormatter.ISO_INSTANT

    fun teraz(): Instant = Instant.now().truncatedTo(ChronoUnit.SECONDS)

    fun naTekst(chwila: Instant): String = format.format(chwila.truncatedTo(ChronoUnit.SECONDS))

    fun zTekstu(tekst: String): Instant = Instant.parse(tekst)

    // dni i tygodnie liczymy w lokalnej strefie użytkownika (dokument, rozdział 6)
    fun strefa(nazwa: String?): ZoneId = runCatching { ZoneId.of(nazwa ?: "Europe/Warsaw") }
        .getOrDefault(ZoneId.of("Europe/Warsaw"))
}
