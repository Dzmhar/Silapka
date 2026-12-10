package com.example.silapka.backend

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable

// Obiekty JSON wysyłane między aplikacją a serwerem (pola po polsku, camelCase).

// błąd z kodem HTTP – rzucamy go w repozytoriach, a StatusPages zamienia go na odpowiedź
class BladApi(val kod: HttpStatusCode, override val message: String) : RuntimeException(message)

fun blad(warunek: Boolean, kod: HttpStatusCode = HttpStatusCode.BadRequest, wiadomosc: () -> String) {
    if (!warunek) throw BladApi(kod, wiadomosc())
}

@Serializable data class OdpowiedzBledu(val blad: String)

// ---- konto ----
@Serializable data class RejestracjaZadanie(
    val email: String,
    val haslo: String,
    val nazwaUzytkownika: String,
    val imieNazwisko: String? = null,
    val wzrostCm: Int,
    val masaKg: Double
)
@Serializable data class LogowanieZadanie(val login: String, val haslo: String)
@Serializable data class UzytkownikDto(
    val idUzytkownika: Int,
    val email: String,
    val nazwaUzytkownika: String,
    val imieNazwisko: String?,
    val wzrostCm: Int,
    val dataRejestracji: String,
    val aktualnaMasaKg: Double?
)
@Serializable data class LogowanieOdpowiedz(val token: String, val uzytkownik: UzytkownikDto)

// ---- pomiary ----
@Serializable data class PomiarZadanie(val masaKg: Double)
@Serializable data class PomiarDto(val idPomiaru: Int, val masaKg: Double, val dataPomiaru: String)

// ---- ćwiczenia ----
@Serializable data class CwiczenieZadanie(val nazwa: String, val partiaMiesniowa: String, val sprzet: String)
@Serializable data class CwiczenieDto(
    val idCwiczenia: Int,
    val nazwa: String,
    val partiaMiesniowa: String,
    val sprzet: String,
    val wlasne: Boolean
)

// ---- plany ----
@Serializable data class ElementPlanuZadanie(
    val idCwiczenia: Int,
    val liczbaSerii: Int,
    val powtorzeniaMin: Int,
    val powtorzeniaMax: Int,
    val obciazenieKg: Double? = null,
    val przerwaSek: Int? = null,
    val kolejnosc: Int? = null   // puste = na koniec planu
)
@Serializable data class PlanZadanie(
    val nazwa: String,
    val rodzaj: String,
    val elementy: List<ElementPlanuZadanie> = emptyList()
)
@Serializable data class ElementPlanuDto(
    val idElementu: Int,
    val idCwiczenia: Int,
    val nazwaCwiczenia: String,
    val kolejnosc: Int,
    val liczbaSerii: Int,
    val powtorzeniaMin: Int,
    val powtorzeniaMax: Int,
    val obciazenieKg: Double?,
    val przerwaSek: Int?
)
@Serializable data class PlanDto(val idPlanu: Int, val nazwa: String, val rodzaj: String, val elementy: List<ElementPlanuDto>)

// ---- treningi ----
@Serializable data class StartTreninguZadanie(
    val idPlanu: Int? = null,     // z planu -> nazwa i rodzaj kopiowane z planu
    val nazwa: String? = null,    // bez planu -> trzeba podać nazwę i rodzaj
    val rodzaj: String? = null
)
@Serializable data class DodajCwiczenieZadanie(val idCwiczenia: Int, val przerwaSek: Int? = null)
@Serializable data class SeriaZadanie(val ciezarKg: Double? = null, val powtorzenia: Int? = null, val czyZakonczona: Boolean = false)
@Serializable data class ZakonczZadanie(val dystansKm: Double? = null)

@Serializable data class SeriaDto(
    val idSerii: Int,
    val numerSerii: Int,
    val ciezarKg: Double?,
    val powtorzenia: Int?,
    val czyZakonczona: Boolean
)
@Serializable data class CwiczenieWTreninguDto(
    val idCwiczeniaWTreningu: Int,
    val idCwiczenia: Int,
    val nazwaCwiczenia: String,
    val kolejnosc: Int,
    val przerwaSek: Int?,
    val serie: List<SeriaDto>
)
@Serializable data class TreningDto(
    val idTreningu: Int,
    val idPlanu: Int?,
    val nazwa: String,
    val rodzaj: String,
    val status: String,
    val dataRozpoczecia: String,
    val dataZakonczenia: String?,
    val dystansKm: Double?,
    // pola wyliczane (rozdział 6), nie ma ich w bazie
    val czasSekundy: Long,
    val objetoscKg: Double,
    val liczbaSeriiZatwierdzonych: Int,
    val tempoMinNaKm: Double?,
    val cwiczenia: List<CwiczenieWTreninguDto>
)

// ---- statystyki (rozdział 6) ----
@Serializable data class DzienTygodniaDto(val data: String, val skrot: String, val trening: Boolean, val dzisiaj: Boolean)
@Serializable data class TydzienDto(
    val od: String,
    val doDnia: String,
    val objetoscKg: Double,
    val liczbaTreningow: Int,
    val czasSekundy: Long,
    val zmianaObjetosciProc: Double?,
    val dni: List<DzienTygodniaDto>
)
@Serializable data class MasaDto(val aktualnaKg: Double?, val zmianaWTymTygodniuKg: Double?, val pomiary: List<PomiarDto>)
@Serializable data class RekordDto(val idCwiczenia: Int, val nazwaCwiczenia: String, val ciezarKg: Double, val powtorzenia: Int, val data: String)
@Serializable data class StatystykiDto(
    val tydzien: TydzienDto,
    val aktualnaSeriaDni: Int,
    val najdluzszaSeriaDni: Int,
    val masa: MasaDto,
    val rekordy: List<RekordDto>
)
