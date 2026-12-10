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
    val aktywnyTrening: Trening? = null,   // trening w trakcie (jeśli jest)
    val startujeTrening: Boolean = false,
    val blad: String? = null
)

// wynik pobrania wszystkich danych ekranu głównego naraz
private class Dane(val uzytkownik: Uzytkownik, val statystyki: Statystyki, val treningi: List<Trening>, val aktywny: Trening?)

class EkranGlownyViewModel(private val token: String) : ViewModel() {

    private val _stan = MutableStateFlow(StanEkranuGlownego())
    val stan: StateFlow<StanEkranuGlownego> = _stan.asStateFlow()

    // dane ładuje sam ekran przy wejściu (LaunchedEffect), dzięki temu po powrocie z treningu są świeże

    // pobieramy profil, statystyki i historię równolegle
    fun odswiez() {
        _stan.update { it.copy(ladowanie = true, blad = null) }
        viewModelScope.launch {
            runCatching {
                val u = async { KlientApi.uzytkownik(token) }
                val s = async { KlientApi.statystyki(token) }
                val t = async { KlientApi.zakonczoneTreningi(token) }
                val a = async { KlientApi.aktywnyTrening(token) }
                Dane(u.await(), s.await(), t.await(), a.await())
            }.onSuccess { d ->
                _stan.update {
                    StanEkranuGlownego(
                        ladowanie = false,
                        uzytkownik = d.uzytkownik,
                        statystyki = d.statystyki,
                        ostatnieTreningi = d.treningi.take(3),
                        aktywnyTrening = d.aktywny
                    )
                }
            }.onFailure { e ->
                _stan.update { it.copy(ladowanie = false, blad = KlientApi.komunikat(e)) }
            }
        }
    }

    // tworzymy nowy trening (W_TRAKCIE) i oddajemy jego id, żeby otworzyć ekran treningu
    fun rozpocznijTrening(nazwa: String, rodzaj: String, poUtworzeniu: (Int) -> Unit) {
        if (_stan.value.startujeTrening) return
        _stan.update { it.copy(startujeTrening = true, blad = null) }
        viewModelScope.launch {
            runCatching { KlientApi.rozpocznijTrening(token, nazwa.trim(), rodzaj) }
                .onSuccess { t ->
                    _stan.update { it.copy(startujeTrening = false, aktywnyTrening = t) }
                    poUtworzeniu(t.idTreningu)
                }
                .onFailure { e -> _stan.update { it.copy(startujeTrening = false, blad = KlientApi.komunikat(e)) } }
        }
    }
}
