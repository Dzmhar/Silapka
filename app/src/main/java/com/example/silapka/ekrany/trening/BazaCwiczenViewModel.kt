package com.example.silapka.ekrany.trening

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.silapka.siec.Cwiczenie
import com.example.silapka.siec.KlientApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StanBazyCwiczen(
    val cwiczenia: List<Cwiczenie> = emptyList(),
    val szukaj: String = "",
    val partia: String? = null,     // null = wszystkie partie
    val ladowanie: Boolean = true,
    val dodaje: Boolean = false,
    val blad: String? = null
) {
    // lista partii do chipów, w kolejności jak w bibliotece
    val partie: List<String> get() = cwiczenia.map { it.partiaMiesniowa }.distinct()

    // filtrujemy po wyszukiwarce i po wybranej partii
    val widoczne: List<Cwiczenie> get() = cwiczenia.filter {
        (partia == null || it.partiaMiesniowa == partia) &&
            (szukaj.isBlank() || it.nazwa.contains(szukaj.trim(), ignoreCase = true))
    }
}

class BazaCwiczenViewModel(private val token: String, private val idTreningu: Int) : ViewModel() {

    private val _stan = MutableStateFlow(StanBazyCwiczen())
    val stan: StateFlow<StanBazyCwiczen> = _stan.asStateFlow()

    // ładujemy bibliotekę (też po powrocie z "Własne ćwiczenie", żeby nowe było na liście)
    fun odswiez() {
        viewModelScope.launch {
            runCatching { KlientApi.cwiczenia(token) }
                .onSuccess { l -> _stan.update { it.copy(cwiczenia = l, ladowanie = false, blad = null) } }
                .onFailure { e -> _stan.update { it.copy(ladowanie = false, blad = KlientApi.komunikat(e)) } }
        }
    }

    fun zmienSzukaj(v: String) = _stan.update { it.copy(szukaj = v) }
    fun wybierzPartie(p: String?) = _stan.update { it.copy(partia = p) }

    // dodajemy wybrane ćwiczenie do trwającego treningu
    fun dodajDoTreningu(c: Cwiczenie, poDodaniu: () -> Unit) {
        if (_stan.value.dodaje) return
        _stan.update { it.copy(dodaje = true, blad = null) }
        viewModelScope.launch {
            runCatching { KlientApi.dodajCwiczenieDoTreningu(token, idTreningu, c.idCwiczenia) }
                .onSuccess { _stan.update { s -> s.copy(dodaje = false) }; poDodaniu() }
                .onFailure { e -> _stan.update { it.copy(dodaje = false, blad = KlientApi.komunikat(e)) } }
        }
    }
}
