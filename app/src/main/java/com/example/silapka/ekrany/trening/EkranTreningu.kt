package com.example.silapka.ekrany.trening

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.silapka.motyw.Kolory
import com.example.silapka.siec.CwiczenieWTreningu
import com.example.silapka.siec.Seria
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.delay

// Ekran trwającego treningu: stoper, ćwiczenia z tabelką serii, dodawanie ćwiczeń, zakończenie.
@Composable
fun EkranTreningu(
    viewModel: TreningViewModel,
    dodajCwiczenie: () -> Unit,      // otwiera bibliotekę ćwiczeń
    wroc: () -> Unit,                // wyjście bez kończenia (trening dalej trwa)
    poZakonczeniu: () -> Unit        // po zakończeniu / anulowaniu wracamy na ekran główny
) {
    val stan by viewModel.stan.collectAsStateWithLifecycle()
    var pytajOZakonczenie by remember { mutableStateOf(false) }
    var pytajOAnulowanie by remember { mutableStateOf(false) }
    var dystans by remember { mutableStateOf("") }

    // przy każdym wejściu na ekran pobieramy świeży stan (np. po dodaniu ćwiczenia z biblioteki)
    LaunchedEffect(Unit) { viewModel.odswiez() }

    val t = stan.trening
    val kardio = t?.rodzaj == "KARDIO"

    // stoper: licznik odświeżany co sekundę, liczony od data_rozpoczecia z serwera
    var teraz by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { teraz = System.currentTimeMillis(); delay(1000) } }
    val sekundy = t?.let { runCatching { Duration.between(Instant.parse(it.dataRozpoczecia), Instant.ofEpochMilli(teraz)).seconds }.getOrDefault(0) }?.coerceAtLeast(0) ?: 0

    Column(Modifier.fillMaxSize().background(Kolory.Tlo).safeDrawingPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            // górny pasek: strzałka, nazwa treningu i stoper
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("←", color = Kolory.Tekst, fontSize = 24.sp, modifier = Modifier.clickable { wroc() }.padding(end = 14.dp))
                Column(Modifier.weight(1f)) {
                    Text(t?.nazwa ?: "Trening", color = Kolory.Tekst, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(t?.rodzaj ?: "", color = Kolory.TekstSzary, fontSize = 11.sp, letterSpacing = 1.sp)
                }
                Text(formatCzasu(sekundy), color = Kolory.Tekst, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))

            if (stan.ladowanie && t == null) {
                Text("Ładowanie…", color = Kolory.TekstSzary, fontSize = 14.sp)
            }
            if (t != null) {
                // podsumowanie na żywo: zatwierdzone serie i objętość
                Row(Modifier.fillMaxWidth().background(Kolory.Karta, RoundedCornerShape(14.dp)).border(1.dp, Kolory.Ramka, RoundedCornerShape(14.dp)).padding(14.dp)) {
                    Podsumowanie("${t.liczbaSeriiZatwierdzonych}", "Serie", Modifier.weight(1f))
                    Podsumowanie("%.0f".format(t.objetoscKg), "Objętość · kg", Modifier.weight(1f))
                }
                Spacer(Modifier.height(16.dp))
                if (kardio) {
                    Text("Trening kardio – nie ma tu ćwiczeń ani serii. Na końcu podasz dystans.", color = Kolory.TekstSzary, fontSize = 13.sp)
                } else {
                    if (t.cwiczenia.isEmpty()) {
                        Text("Brak ćwiczeń – dodaj pierwsze z biblioteki.", color = Kolory.TekstSzary, fontSize = 13.sp)
                    }
                    t.cwiczenia.forEach { c ->
                        KartaCwiczenia(c, stan.zajety, viewModel)
                        Spacer(Modifier.height(12.dp))
                    }
                    PrzyciskKontur("+ Dodaj ćwiczenie", dodajCwiczenie)
                }
            }
            stan.blad?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = Kolory.Blad, fontSize = 13.sp)
            }
            Spacer(Modifier.height(20.dp))
        }

        // dolny pasek: Anuluj + Zakończ trening
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { pytajOAnulowanie = true }, enabled = !stan.zajety) {
                Text("Anuluj", color = Kolory.TekstSzary)
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { if (kardio) pytajOZakonczenie = true else viewModel.zakoncz("", poZakonczeniu) },
                enabled = !stan.zajety && t != null,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = Kolory.Tekst, contentColor = Kolory.Tlo),
                modifier = Modifier.weight(1f).height(52.dp)
            ) { Text("Zakończ trening", fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }
        }
    }

    // kardio: pytamy o dystans przed zakończeniem
    if (pytajOZakonczenie) {
        AlertDialog(
            onDismissRequest = { pytajOZakonczenie = false },
            containerColor = Kolory.Karta,
            title = { Text("Zakończ kardio", color = Kolory.Tekst) },
            text = {
                Column {
                    Text("Dystans w km (opcjonalnie)", color = Kolory.TekstSzary, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    PoleTekstowe(dystans, { dystans = it.filter { c -> c.isDigit() || c == ',' || c == '.' } }, "np. 5,2", KeyboardType.Decimal)
                }
            },
            confirmButton = {
                TextButton(onClick = { pytajOZakonczenie = false; viewModel.zakoncz(dystans, poZakonczeniu) }) {
                    Text("Zakończ", color = Kolory.Tekst, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { pytajOZakonczenie = false }) { Text("Wróć", color = Kolory.TekstSzary) } }
        )
    }
    // anulowanie wymaga potwierdzenia, bo kasuje cały wysiłek z historii statystyk
    if (pytajOAnulowanie) {
        AlertDialog(
            onDismissRequest = { pytajOAnulowanie = false },
            containerColor = Kolory.Karta,
            title = { Text("Anulować trening?", color = Kolory.Tekst) },
            text = { Text("Trening nie trafi do historii ani statystyk.", color = Kolory.TekstSzary) },
            confirmButton = {
                TextButton(onClick = { pytajOAnulowanie = false; viewModel.anuluj(poZakonczeniu) }) {
                    Text("Anuluj trening", color = Kolory.Blad, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { pytajOAnulowanie = false }) { Text("Wróć", color = Kolory.TekstSzary) } }
        )
    }
}

// zamieniamy sekundy na "g:mm:ss" albo "mm:ss"
private fun formatCzasu(s: Long): String =
    if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)

@Composable
private fun Podsumowanie(wartosc: String, opis: String, modifier: Modifier) = Column(modifier) {
    Text(wartosc, color = Kolory.Tekst, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    Text(opis, color = Kolory.TekstSzary, fontSize = 11.sp)
}

// karta jednego ćwiczenia: nazwa + tabelka serii (Nr, kg, Powt., ✓) + "+ Seria"
@Composable
private fun KartaCwiczenia(c: CwiczenieWTreningu, zajety: Boolean, vm: TreningViewModel) {
    Column(Modifier.fillMaxWidth().background(Kolory.Karta, RoundedCornerShape(14.dp)).border(1.dp, Kolory.Ramka, RoundedCornerShape(14.dp)).padding(14.dp)) {
        Text(c.nazwaCwiczenia, color = Kolory.Tekst, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            Text("Nr", color = Kolory.TekstSzary, fontSize = 11.sp, modifier = Modifier.width(32.dp))
            Text("kg", color = Kolory.TekstSzary, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Text("Powt.", color = Kolory.TekstSzary, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Text("✓", color = Kolory.TekstSzary, fontSize = 11.sp, modifier = Modifier.width(48.dp), textAlign = TextAlign.Center)
        }
        c.serie.forEach { s -> WierszSerii(s, zajety, vm) }
        Spacer(Modifier.height(8.dp))
        Text("+ Seria", color = Kolory.Tekst, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable(enabled = !zajety) { vm.dodajSerie(c.idCwiczeniaWTreningu) }.padding(vertical = 8.dp))
    }
}

// jeden wiersz serii; wpisane wartości trzymamy lokalnie aż do kliknięcia ✓
@Composable
private fun WierszSerii(s: Seria, zajety: Boolean, vm: TreningViewModel) {
    var kg by remember(s.idSerii, s.ciezarKg) { mutableStateOf(s.ciezarKg?.let { liczba(it) } ?: "") }
    var powt by remember(s.idSerii, s.powtorzenia) { mutableStateOf(s.powtorzenia?.toString() ?: "") }
    val zrobiona = s.czyZakonczona

    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("${s.numerSerii}", color = Kolory.Tekst, fontSize = 14.sp, modifier = Modifier.width(32.dp))
        Box(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            PoleTekstowe(kg, { kg = it.filter { c -> c.isDigit() || c == ',' || c == '.' } }, "kg", KeyboardType.Decimal, enabled = !zrobiona)
        }
        Box(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            PoleTekstowe(powt, { powt = it.filter { c -> c.isDigit() } }, "powt.", KeyboardType.Number, enabled = !zrobiona)
        }
        // okrągły przycisk ✓ – biały gdy seria zatwierdzona
        Box(
            Modifier.width(48.dp).height(48.dp).padding(6.dp)
                .background(if (zrobiona) Kolory.Tekst else Color.Transparent, RoundedCornerShape(50))
                .border(1.dp, if (zrobiona) Kolory.Tekst else Kolory.Ramka, RoundedCornerShape(50))
                .clickable(enabled = !zajety) { vm.zapiszSerie(s.idSerii, kg, powt, !zrobiona) },
            Alignment.Center
        ) { Text("✓", color = if (zrobiona) Kolory.Tlo else Kolory.TekstSzary, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}

private fun liczba(d: Double): String = if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString().replace('.', ',')

@Composable
fun PoleTekstowe(wartosc: String, naZmiane: (String) -> Unit, podpowiedz: String, klawiatura: KeyboardType, enabled: Boolean = true) {
    OutlinedTextField(
        value = wartosc,
        onValueChange = naZmiane,
        enabled = enabled,
        singleLine = true,
        placeholder = { Text(podpowiedz, color = Kolory.TekstSzary, fontSize = 13.sp) },
        textStyle = androidx.compose.ui.text.TextStyle(color = Kolory.Tekst, fontSize = 15.sp, textAlign = TextAlign.Center),
        shape = RoundedCornerShape(10.dp),
        keyboardOptions = KeyboardOptions(keyboardType = klawiatura),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Kolory.Tekst,
            unfocusedBorderColor = Kolory.Ramka,
            disabledBorderColor = Kolory.Ramka,
            disabledTextColor = Kolory.TekstSzary,
            focusedContainerColor = Kolory.KartaJasniejsza,
            unfocusedContainerColor = Kolory.KartaJasniejsza,
            disabledContainerColor = Kolory.Karta,
            cursorColor = Kolory.Tekst
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun PrzyciskKontur(tekst: String, naKlik: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(50.dp)
            .border(1.dp, Kolory.Ramka, RoundedCornerShape(50))
            .clickable { naKlik() },
        Alignment.Center
    ) { Text(tekst, color = Kolory.Tekst, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
}
