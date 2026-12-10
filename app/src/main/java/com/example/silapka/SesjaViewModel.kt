package com.example.silapka

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.silapka.siec.KlientApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// Trzyma token zalogowanego użytkownika na poziomie całej aktywności.
// ViewModel przeżywa obrót ekranu, a SavedStateHandle nawet ubicie procesu przez system.
class SesjaViewModel(private val stan: SavedStateHandle) : ViewModel() {

    val token: StateFlow<String?> = stan.getStateFlow(KLUCZ_TOKEN, null)

    fun zalogowano(nowyToken: String) {
        stan[KLUCZ_TOKEN] = nowyToken
    }

    // wylogowanie: kasujemy token na serwerze i u siebie
    fun wyloguj() {
        val stary = token.value ?: return
        stan[KLUCZ_TOKEN] = null
        viewModelScope.launch { KlientApi.wyloguj(stary) }
    }

    private companion object {
        const val KLUCZ_TOKEN = "token"
    }
}
