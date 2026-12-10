package com.example.silapka.ekrany.trening

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.silapka.ekrany.wspolne.Chip
import com.example.silapka.motyw.Kolory

// Biblioteka ćwiczeń: wyszukiwarka, filtr partii i lista do dodania do treningu.
@Composable
fun BazaCwiczen(
    viewModel: BazaCwiczenViewModel,
    wstecz: () -> Unit,
    poDodaniu: () -> Unit,       // po dodaniu ćwiczenia wracamy do treningu
    wlasneCwiczenie: () -> Unit  // przejście do ekranu "Własne ćwiczenie"
) {
    val stan by viewModel.stan.collectAsStateWithLifecycle()
    BackHandler { wstecz() }
    // odświeżamy listę przy każdym wejściu (też po dodaniu własnego ćwiczenia)
    LaunchedEffect(Unit) { viewModel.odswiez() }

    Column(Modifier.fillMaxSize().background(Kolory.Tlo).safeDrawingPadding().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("←", color = Kolory.Tekst, fontSize = 24.sp, modifier = Modifier.clickable { wstecz() }.padding(end = 16.dp))
            Text("Dodaj ćwiczenie", color = Kolory.Tekst, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(14.dp))

        // wyszukiwarka po nazwie
        OutlinedTextField(
            value = stan.szukaj,
            onValueChange = viewModel::zmienSzukaj,
            singleLine = true,
            placeholder = { Text("Szukaj ćwiczenia…", color = Kolory.TekstSzary) },
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Kolory.Tekst,
                unfocusedBorderColor = Kolory.Ramka,
                focusedContainerColor = Kolory.Karta,
                unfocusedContainerColor = Kolory.Karta,
                cursorColor = Kolory.Tekst
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        // chipy z partiami mięśniowymi
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Chip("Wszystkie", stan.partia == null, { viewModel.wybierzPartie(null) }) }
            items(stan.partie) { p -> Chip(p, stan.partia == p, { viewModel.wybierzPartie(if (stan.partia == p) null else p) }) }
        }
        Spacer(Modifier.height(8.dp))
        stan.blad?.let { Text(it, color = Kolory.Blad, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp)) }

        LazyColumn(Modifier.weight(1f)) {
            if (stan.ladowanie) item { Text("Ładowanie…", color = Kolory.TekstSzary, modifier = Modifier.padding(16.dp)) }
            items(stan.widoczne, key = { it.idCwiczenia }) { c ->
                Column(
                    Modifier.fillMaxWidth()
                        .clickable(enabled = !stan.dodaje) { viewModel.dodajDoTreningu(c, poDodaniu) }
                        .padding(vertical = 12.dp)
                ) {
                    Text(c.nazwa, color = Kolory.Tekst, fontSize = 16.sp)
                    Text("${c.partiaMiesniowa} · ${c.sprzet}" + if (c.wlasne) " · własne" else "", color = Kolory.TekstSzary, fontSize = 12.sp)
                }
                Spacer(Modifier.fillMaxWidth().height(1.dp).background(Kolory.Karta))
            }
            if (!stan.ladowanie && stan.widoczne.isEmpty()) {
                item { Text("Nic nie znaleziono.", color = Kolory.TekstSzary, modifier = Modifier.padding(16.dp)) }
            }
        }
        // na dole: własne ćwiczenie
        Column(Modifier.padding(vertical = 10.dp)) { PrzyciskKontur("+ Własne ćwiczenie", wlasneCwiczenie) }
    }
}
