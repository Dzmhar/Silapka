package com.example.silapka.ekrany.logowanie

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.silapka.siec.KlientApi
import com.example.silapka.siec.RejestracjaZadanie
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Cały stan ekranu logowania/rejestracji w jednym obiekcie (UI tylko go wyświetla)
data class StanLogowania(
    val rejestracja: Boolean = false,
    val email: String = "",
    val haslo: String = "",
    val nazwaUzytkownika: String = "",
    val imie: String = "",
    val masaKg: String = "",
    val wzrostCm: String = "",
    val pokazHaslo: Boolean = false,
    val ladowanie: Boolean = false,
    val blad: String? = null
)

class LogowanieViewModel : ViewModel() {

    private val _stan = MutableStateFlow(StanLogowania())
    val stan: StateFlow<StanLogowania> = _stan.asStateFlow()

    // ---- zmiany pól formularza ----
    fun zmienEmail(v: String) = _stan.update { it.copy(email = v, blad = null) }
    fun zmienHaslo(v: String) = _stan.update { it.copy(haslo = v, blad = null) }
    fun zmienNazwe(v: String) = _stan.update { it.copy(nazwaUzytkownika = v, blad = null) }
    fun zmienImie(v: String) = _stan.update { it.copy(imie = v, blad = null) }
    fun zmienMase(v: String) = _stan.update { it.copy(masaKg = v.filter { c -> c.isDigit() || c == ',' || c == '.' }, blad = null) }
    fun zmienWzrost(v: String) = _stan.update { it.copy(wzrostCm = v.filter { c -> c.isDigit() }, blad = null) }
    fun przelaczHaslo() = _stan.update { it.copy(pokazHaslo = !it.pokazHaslo) }
    fun przelaczTryb() = _stan.update { it.copy(rejestracja = !it.rejestracja, blad = null) }

    // walidacja formularza – zwraca komunikat błędu albo null jak wszystko ok
    private fun sprawdzFormularz(s: StanLogowania): String? {
        if (s.email.isBlank()) return if (s.rejestracja) "Podaj e-mail" else "Podaj e-mail lub nazwę użytkownika"
        if (s.haslo.length < 6) return "Hasło musi mieć co najmniej 6 znaków"
        if (!s.rejestracja) return null
        if (!s.email.contains("@")) return "Niepoprawny e-mail"
        if (s.nazwaUzytkownika.trim().length < 3) return "Nazwa użytkownika musi mieć min. 3 znaki"
        // sprawdzamy czy waga i wzrost są dodatnie
        val masa = s.masaKg.replace(',', '.').toDoubleOrNull()
        if (masa == null || masa <= 0) return "Podaj poprawną masę ciała"
        val wzrost = s.wzrostCm.toIntOrNull()
        if (wzrost == null || wzrost <= 0) return "Podaj poprawny wzrost"
        return null
    }

    // logowanie albo rejestracja – po sukcesie oddajemy token wyżej (do SesjaViewModel)
    fun wyslij(poZalogowaniu: (String) -> Unit) {
        val s = _stan.value
        if (s.ladowanie) return
        sprawdzFormularz(s)?.let { blad -> _stan.update { it.copy(blad = blad) }; return }

        _stan.update { it.copy(ladowanie = true, blad = null) }
        viewModelScope.launch {
            runCatching {
                if (s.rejestracja) {
                    KlientApi.zarejestruj(
                        RejestracjaZadanie(
                            email = s.email.trim(),
                            haslo = s.haslo,
                            nazwaUzytkownika = s.nazwaUzytkownika.trim(),
                            imieNazwisko = s.imie.trim().ifBlank { null },
                            wzrostCm = s.wzrostCm.toInt(),
                            masaKg = s.masaKg.replace(',', '.').toDouble()
                        )
                    )
                } else {
                    KlientApi.zaloguj(s.email.trim(), s.haslo)
                }
            }.onSuccess { odp ->
                _stan.update { it.copy(ladowanie = false, haslo = "") }
                poZalogowaniu(odp.token)
            }.onFailure { e ->
                _stan.update { it.copy(ladowanie = false, blad = KlientApi.komunikat(e)) }
            }
        }
    }
}
