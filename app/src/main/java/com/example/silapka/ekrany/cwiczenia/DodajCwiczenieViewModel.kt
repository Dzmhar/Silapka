package com.example.silapka.ekrany.cwiczenia

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.silapka.siec.CwiczenieZadanie
import com.example.silapka.siec.KlientApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Stan ekranu "Dodaj ćwiczenie"
data class StanDodawaniaCwiczenia(
    val nazwa: String = "",
    val zapisywanie: Boolean = false,
    val komunikat: String? = null,
    val dodano: Boolean = false
)

class DodajCwiczenieViewModel(private val token: String) : ViewModel() {

    private val _stan = MutableStateFlow(StanDodawaniaCwiczenia())
    val stan: StateFlow<StanDodawaniaCwiczenia> = _stan.asStateFlow()

    fun wyczysc() { _stan.value = StanDodawaniaCwiczenia() }

    fun zmienNazwe(v: String) = _stan.update { it.copy(nazwa = v, komunikat = null, dodano = false) }

    // wysyłamy ćwiczenie na serwer (POST /api/cwiczenia)
    fun zapisz() {
        val s = _stan.value
        if (s.zapisywanie) return
        // sprawdzamy czy nazwa nie jest pusta
        if (s.nazwa.isBlank()) {
            _stan.update { it.copy(komunikat = "Podaj nazwę ćwiczenia") }
            return
        }
        _stan.update { it.copy(zapisywanie = true, komunikat = null) }
        viewModelScope.launch {
            // serwer wymaga też partii mięśniowej i sprzętu – na razie dajemy "nieokreślony"
            val dane = CwiczenieZadanie(nazwa = s.nazwa.trim(), partiaMiesniowa = NIEOKRESLONY, sprzet = NIEOKRESLONY)
            runCatching { KlientApi.dodajCwiczenie(token, dane) }
                .onSuccess { _stan.update { StanDodawaniaCwiczenia(komunikat = "Dodano ✓", dodano = true) } }
                .onFailure { e -> _stan.update { it.copy(zapisywanie = false, komunikat = KlientApi.komunikat(e)) } }
        }
    }

    private companion object {
        const val NIEOKRESLONY = "nieokreślony"
    }
}
