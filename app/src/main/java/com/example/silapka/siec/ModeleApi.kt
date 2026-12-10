package com.example.silapka.siec

import kotlinx.serialization.Serializable

// Te same obiekty JSON co w backendzie (Modele.kt) – tylko te, których używa aplikacja.

@Serializable data class RejestracjaZadanie(
    val email: String,
    val haslo: String,
    val nazwaUzytkownika: String,
    val imieNazwisko: String? = null,
    val wzrostCm: Int,
    val masaKg: Double
)
@Serializable data class LogowanieZadanie(val login: String, val haslo: String)
@Serializable data class OdpowiedzBledu(val blad: String)

@Serializable data class Uzytkownik(
    val idUzytkownika: Int,
    val email: String,
    val nazwaUzytkownika: String,
    val imieNazwisko: String? = null,
    val wzrostCm: Int,
    val dataRejestracji: String,
    val aktualnaMasaKg: Double? = null
)
@Serializable data class LogowanieOdpowiedz(val token: String, val uzytkownik: Uzytkownik)

@Serializable data class Pomiar(val idPomiaru: Int, val masaKg: Double, val dataPomiaru: String)

@Serializable data class Trening(
    val idTreningu: Int,
    val idPlanu: Int? = null,
    val nazwa: String,
    val rodzaj: String,
    val status: String,
    val dataRozpoczecia: String,
    val dataZakonczenia: String? = null,
    val dystansKm: Double? = null,
    val czasSekundy: Long = 0,
    val objetoscKg: Double = 0.0,
    val liczbaSeriiZatwierdzonych: Int = 0,
    val cwiczenia: List<CwiczenieWTreningu> = emptyList()
)

// ---- trening na żywo: ćwiczenia w treningu i serie (kształt jak w backendzie) ----
@Serializable data class Seria(
    val idSerii: Int,
    val numerSerii: Int,
    val ciezarKg: Double? = null,
    val powtorzenia: Int? = null,
    val czyZakonczona: Boolean = false
)
@Serializable data class CwiczenieWTreningu(
    val idCwiczeniaWTreningu: Int,
    val idCwiczenia: Int,
    val nazwaCwiczenia: String,
    val kolejnosc: Int,
    val przerwaSek: Int? = null,
    val serie: List<Seria> = emptyList()
)

// ---- żądania do serwera ----
@Serializable data class StartTreninguZadanie(val nazwa: String, val rodzaj: String)
@Serializable data class DodajCwiczenieDoTreninguZadanie(val idCwiczenia: Int)
@Serializable data class SeriaZadanie(val ciezarKg: Double? = null, val powtorzenia: Int? = null, val czyZakonczona: Boolean = false)
@Serializable data class ZakonczZadanie(val dystansKm: Double? = null)

@Serializable data class DzienTygodnia(val data: String, val skrot: String, val trening: Boolean, val dzisiaj: Boolean)
@Serializable data class Tydzien(
    val od: String,
    val doDnia: String,
    val objetoscKg: Double,
    val liczbaTreningow: Int,
    val czasSekundy: Long,
    val zmianaObjetosciProc: Double? = null,
    val dni: List<DzienTygodnia>
)
@Serializable data class Masa(val aktualnaKg: Double? = null, val zmianaWTymTygodniuKg: Double? = null, val pomiary: List<Pomiar> = emptyList())
@Serializable data class Statystyki(
    val tydzien: Tydzien,
    val aktualnaSeriaDni: Int,
    val najdluzszaSeriaDni: Int,
    val masa: Masa
)

// ---- ćwiczenia (słownik) ----
@Serializable data class CwiczenieZadanie(val nazwa: String, val partiaMiesniowa: String, val sprzet: String)
@Serializable data class Cwiczenie(val idCwiczenia: Int, val nazwa: String, val partiaMiesniowa: String, val sprzet: String, val wlasne: Boolean = false)
