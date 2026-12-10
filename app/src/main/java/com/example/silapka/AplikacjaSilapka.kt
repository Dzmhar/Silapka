package com.example.silapka

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.silapka.ekrany.cwiczenia.DodajCwiczenie
import com.example.silapka.ekrany.cwiczenia.DodajCwiczenieViewModel
import com.example.silapka.ekrany.glowny.EkranGlowny
import com.example.silapka.ekrany.glowny.EkranGlownyViewModel
import com.example.silapka.ekrany.logowanie.EkranLogowania
import com.example.silapka.motyw.MotywAplikacji

// Główny composable: jak nie ma tokenu -> ekran logowania, jak jest -> ekran główny
@Composable
fun AplikacjaSilapka(sesja: SesjaViewModel = viewModel()) {
    val token by sesja.token.collectAsStateWithLifecycle()

    MotywAplikacji {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val aktualnyToken = token
            if (aktualnyToken == null) {
                EkranLogowania(poZalogowaniu = sesja::zalogowano)
            } else {
                // prosta nawigacja bez biblioteki: czy pokazujemy ekran "Dodaj ćwiczenie"
                var pokazDodawanie by rememberSaveable { mutableStateOf(false) }
                BackHandler(enabled = pokazDodawanie) { pokazDodawanie = false }

                if (pokazDodawanie) {
                    val vm: DodajCwiczenieViewModel = viewModel(key = "cwiczenie-$aktualnyToken") { DodajCwiczenieViewModel(aktualnyToken) }
                    DodajCwiczenie(viewModel = vm, wstecz = { pokazDodawanie = false })
                } else {
                    // osobny ViewModel dla każdego tokenu (key), żeby po przelogowaniu nie było starych danych
                    val vm: EkranGlownyViewModel = viewModel(key = aktualnyToken) { EkranGlownyViewModel(aktualnyToken) }
                    EkranGlowny(viewModel = vm, wyloguj = sesja::wyloguj, otworzDodawanieCwiczenia = { pokazDodawanie = true })
                }
            }
        }
    }
}
