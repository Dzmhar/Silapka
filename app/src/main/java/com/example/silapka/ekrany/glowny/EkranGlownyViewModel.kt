package com.example.silapka.ekrany.glowny

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.silapka.siec.KlientApi
import com.example.silapka.siec.Statystyki
import com.example.silapka.siec.Trening
import com.example.silapka.siec.Uzytkownik
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Stan ekranu głównego: dane z serwera + flagi ładowania/błędu
data class StanEkranuGlownego(
    val ladowanie: Boolean = true,
    val uzytkownik: Uzytkownik? = null,
    val statystyki: Statystyki? = null,
    val ostatnieTreningi: List<Trening> = emptyList(),
    val blad: String? = null
)

class EkranGlownyViewModel(private val token: String) : ViewModel() {

    private val _stan = MutableStateFlow(StanEkranuGlownego())
    val stan: StateFlow<StanEkranuGlownego> = _stan.asStateFlow()

    // ładujemy dane od razu po utworzeniu (obrót ekranu NIE ładuje ich ponownie)
    init {
        odswiez()
    }

    // pobieramy profil, statystyki i historię równolegle
    fun odswiez() {
        _stan.update { it.copy(ladowanie = true, blad = null) }
        viewModelScope.launch {
            runCatching {
                val u = async { KlientApi.uzytkownik(token) }
                val s = async { KlientApi.statystyki(token) }
                val t = async { KlientApi.zakonczoneTreningi(token) }
                Triple(u.await(), s.await(), t.await())
            }.onSuccess { (u, s, t) ->
                _stan.update { StanEkranuGlownego(ladowanie = false, uzytkownik = u, statystyki = s, ostatnieTreningi = t.take(3)) }
            }.onFailure { e ->
                _stan.update { it.copy(ladowanie = false, blad = KlientApi.komunikat(e)) }
            }
        }
    }
}
