package com.example.silapka.siec

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// Prosty klient HTTP (HttpURLConnection + kotlinx.serialization), bez Retrofita.
// Każda funkcja jest suspend i sama przechodzi na Dispatchers.IO, więc ViewModel woła ją normalnie.
object KlientApi {

    private val json = Json { ignoreUnknownKeys = true }

    class BladApi(val kod: Int, message: String) : Exception(message)

    // wysyłamy zapytanie i zwracamy tekst odpowiedzi albo rzucamy BladApi z komunikatem z serwera
    private suspend fun zapytanie(metoda: String, sciezka: String, cialo: String? = null, token: String? = null): String =
        withContext(Dispatchers.IO) {
            val polaczenie = URL(ADRES_SERWERA + sciezka).openConnection() as HttpURLConnection
            try {
                polaczenie.requestMethod = metoda
                polaczenie.connectTimeout = 5000
                polaczenie.readTimeout = 8000
                polaczenie.setRequestProperty("Accept", "application/json")
                token?.let { polaczenie.setRequestProperty("Authorization", "Bearer $it") }
                if (cialo != null) {
                    polaczenie.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    polaczenie.doOutput = true
                    polaczenie.outputStream.use { it.write(cialo.toByteArray(Charsets.UTF_8)) }
                }
                val kod = polaczenie.responseCode
                val strumien = if (kod in 200..299) polaczenie.inputStream else polaczenie.errorStream
                val tekst = strumien?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (kod !in 200..299) {
                    val wiadomosc = runCatching { json.decodeFromString<OdpowiedzBledu>(tekst).blad }.getOrDefault("Błąd serwera ($kod)")
                    throw BladApi(kod, wiadomosc)
                }
                tekst
            } finally {
                polaczenie.disconnect()
            }
        }

    suspend fun zaloguj(login: String, haslo: String): LogowanieOdpowiedz =
        json.decodeFromString(zapytanie("POST", "/api/auth/logowanie", json.encodeToString(LogowanieZadanie(login, haslo))))

    // rejestracja od razu zwraca token, więc nie trzeba się potem osobno logować
    suspend fun zarejestruj(dane: RejestracjaZadanie): LogowanieOdpowiedz =
        json.decodeFromString(zapytanie("POST", "/api/auth/rejestracja", json.encodeToString(dane)))

    suspend fun wyloguj(token: String) {
        runCatching { zapytanie("POST", "/api/auth/wyloguj", token = token) }
    }

    suspend fun uzytkownik(token: String): Uzytkownik =
        json.decodeFromString(zapytanie("GET", "/api/uzytkownik", token = token))

    suspend fun statystyki(token: String): Statystyki =
        json.decodeFromString(zapytanie("GET", "/api/statystyki?strefa=${java.util.TimeZone.getDefault().id}", token = token))

    suspend fun zakonczoneTreningi(token: String): List<Trening> =
        json.decodeFromString(zapytanie("GET", "/api/treningi?status=ZAKONCZONY", token = token))

    // ---- trening na żywo ----

    // aktywny trening użytkownika albo null (serwer odpowiada wtedy 204 bez treści)
    suspend fun aktywnyTrening(token: String): Trening? {
        val tekst = zapytanie("GET", "/api/treningi/aktywny", token = token)
        return if (tekst.isBlank()) null else json.decodeFromString<Trening>(tekst)
    }

    suspend fun rozpocznijTrening(token: String, nazwa: String, rodzaj: String): Trening =
        json.decodeFromString(zapytanie("POST", "/api/treningi", json.encodeToString(StartTreninguZadanie(nazwa, rodzaj)), token))

    suspend fun trening(token: String, idTreningu: Int): Trening =
        json.decodeFromString(zapytanie("GET", "/api/treningi/$idTreningu", token = token))

    suspend fun dodajCwiczenieDoTreningu(token: String, idTreningu: Int, idCwiczenia: Int): Trening =
        json.decodeFromString(zapytanie("POST", "/api/treningi/$idTreningu/cwiczenia",
            json.encodeToString(DodajCwiczenieDoTreninguZadanie(idCwiczenia)), token))

    suspend fun dodajSerie(token: String, idCwiczeniaWTreningu: Int, dane: SeriaZadanie = SeriaZadanie()): Trening =
        json.decodeFromString(zapytanie("POST", "/api/cwiczenia-w-treningu/$idCwiczeniaWTreningu/serie",
            json.encodeToString(dane), token))

    // zmiana ciężaru/powtórzeń i potwierdzenie serii
    suspend fun zmienSerie(token: String, idSerii: Int, dane: SeriaZadanie): Trening =
        json.decodeFromString(zapytanie("PUT", "/api/serie/$idSerii", json.encodeToString(dane), token))

    suspend fun zakonczTrening(token: String, idTreningu: Int, dystansKm: Double?): Trening =
        json.decodeFromString(zapytanie("POST", "/api/treningi/$idTreningu/zakoncz", json.encodeToString(ZakonczZadanie(dystansKm)), token))

    suspend fun anulujTrening(token: String, idTreningu: Int): Trening =
        json.decodeFromString(zapytanie("POST", "/api/treningi/$idTreningu/anuluj", token = token))

    // cała biblioteka ćwiczeń widoczna dla użytkownika (globalne + własne)
    suspend fun cwiczenia(token: String): List<Cwiczenie> =
        json.decodeFromString(zapytanie("GET", "/api/cwiczenia", token = token))

    // dodajemy prywatne ćwiczenie zalogowanego użytkownika
    suspend fun dodajCwiczenie(token: String, dane: CwiczenieZadanie): Cwiczenie =
        json.decodeFromString(zapytanie("POST", "/api/cwiczenia", json.encodeToString(dane), token))

    // zamieniamy wyjątek na zdanie, które da się pokazać użytkownikowi
    fun komunikat(blad: Throwable): String = when (blad) {
        is BladApi -> blad.message ?: "Błąd ${blad.kod}"
        is IOException -> "Brak połączenia z serwerem ($ADRES_SERWERA). Sprawdź adres w Konfiguracja.kt i czy backend działa."
        else -> blad.message ?: "Nieznany błąd"
    }
}
