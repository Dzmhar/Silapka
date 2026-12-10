package com.example.silapka.ekrany.trening

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.silapka.siec.KlientApi
import com.example.silapka.siec.SeriaZadanie
import com.example.silapka.siec.Trening
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Stan ekranu trwającego treningu
data class StanTreningu(
    val trening: Trening? = null,
    val ladowanie: Boolean = true,
    val zajety: Boolean = false,      // trwa jakieś zapytanie (blokujemy przyciski)
    val blad: String? = null
)

class TreningViewModel(private val token: String, private val idTreningu: Int) : ViewModel() {

    private val _stan = MutableStateFlow(StanTreningu())
    val stan: StateFlow<StanTreningu> = _stan.asStateFlow()

    // pobieramy trening z serwera (wywoływane przy wejściu na ekran)
    fun odswiez() {
        viewModelScope.launch {
            runCatching { KlientApi.trening(token, idTreningu) }
                .onSuccess { t -> _stan.update { it.copy(trening = t, ladowanie = false, blad = null) } }
                .onFailure { e -> _stan.update { it.copy(ladowanie = false, blad = KlientApi.komunikat(e)) } }
        }
    }

    // wspólna obsługa zapytania zmieniającego trening: odpowiedź serwera to nowy stan całego treningu
    private fun zmien(wywolanie: suspend () -> Trening) {
        if (_stan.value.zajety) return
        _stan.update { it.copy(zajety = true, blad = null) }
        viewModelScope.launch {
            runCatching { wywolanie() }
                .onSuccess { t -> _stan.update { it.copy(trening = t, zajety = false) } }
                .onFailure { e -> _stan.update { it.copy(zajety = false, blad = KlientApi.komunikat(e)) } }
        }
    }

    // nowa pusta seria dla ćwiczenia
    fun dodajSerie(idCwiczeniaWTreningu: Int) = zmien { KlientApi.dodajSerie(token, idCwiczeniaWTreningu) }

    // zatwierdzenie (✓) albo cofnięcie zatwierdzenia serii
    fun zapiszSerie(idSerii: Int, ciezar: String, powtorzenia: String, zakonczona: Boolean) {
        val kg = ciezar.replace(',', '.').toDoubleOrNull()
        val powt = powtorzenia.toIntOrNull()
        // sprawdzamy czy waga ≥ 0 i powtórzenia > 0 zanim zatwierdzimy serię
        if (zakonczona) {
            if (kg == null || kg < 0) { _stan.update { it.copy(blad = "Wpisz ciężar (0 lub więcej), żeby zatwierdzić serię") }; return }
            if (powt == null || powt <= 0) { _stan.update { it.copy(blad = "Wpisz liczbę powtórzeń większą od 0") }; return }
        }
        zmien { KlientApi.zmienSerie(token, idSerii, SeriaZadanie(kg, powt, zakonczona)) }
    }

    // kończymy trening (dla kardio z dystansem w km), po sukcesie wołamy poZakonczeniu
    fun zakoncz(dystans: String, poZakonczeniu: () -> Unit) {
        val dystansKm = dystans.replace(',', '.').toDoubleOrNull()
        if (dystans.isNotBlank() && (dystansKm == null || dystansKm <= 0)) {
            _stan.update { it.copy(blad = "Dystans musi być dodatni") }
            return
        }
        zakonczLubAnuluj({ KlientApi.zakonczTrening(token, idTreningu, dystansKm) }, poZakonczeniu)
    }

    fun anuluj(poAnulowaniu: () -> Unit) = zakonczLubAnuluj({ KlientApi.anulujTrening(token, idTreningu) }, poAnulowaniu)

    private fun zakonczLubAnuluj(wywolanie: suspend () -> Trening, po: () -> Unit) {
        if (_stan.value.zajety) return
        _stan.update { it.copy(zajety = true, blad = null) }
        viewModelScope.launch {
            runCatching { wywolanie() }
                .onSuccess { _stan.update { s -> s.copy(zajety = false) }; po() }
                .onFailure { e -> _stan.update { it.copy(zajety = false, blad = KlientApi.komunikat(e)) } }
        }
    }

    fun ukryjBlad() = _stan.update { it.copy(blad = null) }
}
