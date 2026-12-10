package com.example.silapka

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.silapka.ekrany.trening.BazaCwiczen
import com.example.silapka.ekrany.trening.BazaCwiczenViewModel
import com.example.silapka.ekrany.trening.EkranTreningu
import com.example.silapka.ekrany.trening.TreningViewModel
import com.example.silapka.motyw.MotywAplikacji

// Ekrany aplikacji po zalogowaniu
private enum class Ekran { GLOWNY, TRENING, BAZA, WLASNE_CWICZENIE }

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
                // prosta nawigacja bez biblioteki: ekran trzymamy w zmiennej (przeżywa obrót ekranu)
                var ekran by rememberSaveable { mutableStateOf(Ekran.GLOWNY) }
                var idTreningu by rememberSaveable { mutableIntStateOf(0) }

                // systemowy "wstecz": biblioteka -> trening, własne ćwiczenie -> biblioteka, trening -> start
                BackHandler(enabled = ekran != Ekran.GLOWNY) {
                    ekran = when (ekran) {
                        Ekran.WLASNE_CWICZENIE -> Ekran.BAZA
                        Ekran.BAZA -> Ekran.TRENING
                        else -> Ekran.GLOWNY
                    }
                }

                when (ekran) {
                    Ekran.GLOWNY -> {
                        // osobny ViewModel dla każdego tokenu (key), żeby po przelogowaniu nie było starych danych
                        val vm: EkranGlownyViewModel = viewModel(key = aktualnyToken) { EkranGlownyViewModel(aktualnyToken) }
                        EkranGlowny(
                            viewModel = vm,
                            wyloguj = sesja::wyloguj,
                            otworzTrening = { id -> idTreningu = id; ekran = Ekran.TRENING }
                        )
                    }
                    Ekran.TRENING -> {
                        val vm: TreningViewModel = viewModel(key = "trening-$idTreningu") { TreningViewModel(aktualnyToken, idTreningu) }
                        EkranTreningu(
                            viewModel = vm,
                            dodajCwiczenie = { ekran = Ekran.BAZA },
                            wroc = { ekran = Ekran.GLOWNY },
                            poZakonczeniu = { ekran = Ekran.GLOWNY }   // ekran główny sam odświeży statystyki
                        )
                    }
                    Ekran.BAZA -> {
                        val vm: BazaCwiczenViewModel = viewModel(key = "baza-$idTreningu") { BazaCwiczenViewModel(aktualnyToken, idTreningu) }
                        BazaCwiczen(
                            viewModel = vm,
                            wstecz = { ekran = Ekran.TRENING },
                            poDodaniu = { ekran = Ekran.TRENING },
                            wlasneCwiczenie = { ekran = Ekran.WLASNE_CWICZENIE }
                        )
                    }
                    Ekran.WLASNE_CWICZENIE -> {
                        val vm: DodajCwiczenieViewModel = viewModel(key = "cwiczenie-$aktualnyToken") { DodajCwiczenieViewModel(aktualnyToken) }
                        DodajCwiczenie(viewModel = vm, wstecz = { ekran = Ekran.BAZA })
                    }
                }
            }
        }
    }
}
