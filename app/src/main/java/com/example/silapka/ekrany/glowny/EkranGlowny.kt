package com.example.silapka.ekrany.glowny

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import com.example.silapka.ekrany.wspolne.Chip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.silapka.motyw.Kolory
import com.example.silapka.siec.Statystyki
import com.example.silapka.siec.Trening
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Ekran główny (dashboard) wg makiety "Home dashboard" z README.
@Composable
fun EkranGlowny(viewModel: EkranGlownyViewModel, wyloguj: () -> Unit, otworzTrening: (Int) -> Unit) {
    val stan by viewModel.stan.collectAsStateWithLifecycle()
    var info by remember { mutableStateOf<String?>(null) }
    var pokazNowyTrening by remember { mutableStateOf(false) }

    // przy każdym wejściu na ekran (też po powrocie z treningu) pobieramy świeże dane
    LaunchedEffect(Unit) { viewModel.odswiez() }

    Box(Modifier.fillMaxSize().background(Kolory.Tlo)) {
    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .statusBarsPadding()          // odstęp od paska statusu
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            val u = stan.uzytkownik
            // imię do powitania: pierwsze słowo z imienia i nazwiska albo nazwa użytkownika
            val imie = u?.imieNazwisko?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() } ?: u?.nazwaUzytkownika ?: ""
            Naglowek(imie = imie, inicjaly = inicjaly(u?.imieNazwisko ?: u?.nazwaUzytkownika ?: "?"), wyloguj = wyloguj)
            Spacer(Modifier.height(20.dp))

            when {
                stan.ladowanie && stan.statystyki == null -> Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) {
                    CircularProgressIndicator(color = Kolory.Tekst)
                }
                stan.blad != null -> Karta {
                    Text(stan.blad!!, color = Kolory.Blad, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Spróbuj ponownie", color = Kolory.Tekst, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { viewModel.odswiez() })
                }
                else -> stan.statystyki?.let { s ->
                    // jest trening w trakcie -> karta z powrotem do niego
                    stan.aktywnyTrening?.let { a ->
                        KartaAktywnegoTreningu(a.nazwa) { otworzTrening(a.idTreningu) }
                        Spacer(Modifier.height(12.dp))
                    }
                    KartaSerii(s)
                    Spacer(Modifier.height(20.dp))
                    TwojTydzien(s)
                    Spacer(Modifier.height(20.dp))
                    KartaMasy(s)
                    Spacer(Modifier.height(12.dp))
                    KartaTygodnia(s)
                    Spacer(Modifier.height(12.dp))
                    OstatnieTreningi(stan.ostatnieTreningi)
                }
            }
            Spacer(Modifier.height(16.dp))
            info?.let { Text(it, color = Kolory.TekstSzary, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp)) }
        }
        // dolna nawigacja – reszta ekranów jeszcze nie istnieje, więc tylko pokazujemy info zamiast crasha
        DolnaNawigacja(naInny = { nazwa -> info = "Ekran \"$nazwa\" będzie w kolejnej wersji." })
    }
        // biały okrągły przycisk "+" nad dolną nawigacją -> ekran "Dodaj ćwiczenie"
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 76.dp)
                .size(56.dp)
                .background(Kolory.Tekst, CircleShape)
                .clickable {
                    // "+": jak trwa trening, wracamy do niego, a jak nie – pytamy o nowy
                    val aktywny = stan.aktywnyTrening
                    if (aktywny != null) otworzTrening(aktywny.idTreningu) else pokazNowyTrening = true
                },
            Alignment.Center
        ) {
            Text("+", color = Kolory.Tlo, fontSize = 30.sp)
        }
    }

    if (pokazNowyTrening) {
        DialogNowyTrening(
            zajety = stan.startujeTrening,
            zamknij = { pokazNowyTrening = false },
            start = { nazwa, rodzaj ->
                viewModel.rozpocznijTrening(nazwa, rodzaj) { id -> pokazNowyTrening = false; otworzTrening(id) }
            }
        )
    }
}

// okienko "Nowy trening": nazwa (domyślnie "Trening dd.MM") i rodzaj
@Composable
private fun DialogNowyTrening(zajety: Boolean, zamknij: () -> Unit, start: (String, String) -> Unit) {
    var nazwa by remember { mutableStateOf("Trening " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM"))) }
    var rodzaj by remember { mutableStateOf("SILA") }
    AlertDialog(
        onDismissRequest = zamknij,
        containerColor = Kolory.Karta,
        title = { Text("Nowy trening", color = Kolory.Tekst) },
        text = {
            Column {
                OutlinedTextField(
                    value = nazwa, onValueChange = { nazwa = it }, singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Kolory.Tekst, unfocusedBorderColor = Kolory.Ramka,
                        focusedContainerColor = Kolory.KartaJasniejsza, unfocusedContainerColor = Kolory.KartaJasniejsza,
                        cursorColor = Kolory.Tekst
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("SIŁA", rodzaj == "SILA", { rodzaj = "SILA" })
                    Chip("HIPERTROFIA", rodzaj == "HIPERTROFIA", { rodzaj = "HIPERTROFIA" })
                    Chip("KARDIO", rodzaj == "KARDIO", { rodzaj = "KARDIO" })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { start(nazwa.ifBlank { "Trening" }, rodzaj) }, enabled = !zajety) {
                Text("Start", color = Kolory.Tekst, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = zamknij) { Text("Anuluj", color = Kolory.TekstSzary) } }
    )
}

// karta "Trening w trakcie – wróć"
@Composable
private fun KartaAktywnegoTreningu(nazwa: String, wroc: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(Kolory.Tekst, RoundedCornerShape(16.dp))
            .clickable { wroc() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Trening w trakcie – wróć", color = Kolory.Tlo, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(nazwa, color = Color(0xFF444444), fontSize = 12.sp, maxLines = 1)
        }
        Text("→", color = Kolory.Tlo, fontSize = 22.sp)
    }
}

// liczymy inicjały do kółka z avatarem, np. "Alex Morgan" -> "AM"
private fun inicjaly(tekst: String): String =
    tekst.split(" ", "_").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

@Composable
private fun Naglowek(imie: String, inicjaly: String, wyloguj: () -> Unit) {
    val data = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.forLanguageTag("pl"))).uppercase()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).border(1.dp, Kolory.Ramka, CircleShape), Alignment.Center) {
            Text(inicjaly, color = Kolory.Tekst, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(data, color = Kolory.TekstSzary, fontSize = 11.sp, letterSpacing = 0.5.sp)
            Text("Działamy, $imie!", color = Kolory.Tekst, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("Wyloguj", color = Kolory.TekstSzary, fontSize = 12.sp, modifier = Modifier.clickable { wyloguj() }.padding(8.dp))
    }
}

@Composable
private fun Karta(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Kolory.Karta, RoundedCornerShape(16.dp))
            .border(1.dp, Kolory.Ramka, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) { content() }
}

// karta "Seria X dni" – kolejne dni z zakończonym treningiem
@Composable
private fun KartaSerii(s: Statystyki) = Karta {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).background(Kolory.KartaJasniejsza, RoundedCornerShape(10.dp)), Alignment.Center) {
            Text("🔥", fontSize = 20.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Seria ${s.aktualnaSeriaDni} ${if (s.aktualnaSeriaDni == 1) "dzień" else "dni"}",
                color = Kolory.Tekst, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Trenuj. Rośnij w siłę. Powtarzaj.", color = Kolory.TekstSzary, fontSize = 12.sp)
        }
        Text("rekord: ${s.najdluzszaSeriaDni}", color = Kolory.TekstSzary, fontSize = 11.sp)
    }
}

// pasek dni pon–niedz, dzień z treningiem ma kropkę, dzisiejszy jest w ramce
@Composable
private fun TwojTydzien(s: Statystyki) {
    val od = LocalDate.parse(s.tydzien.od)
    val doDnia = LocalDate.parse(s.tydzien.doDnia)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Twój tydzień", color = Kolory.Tekst, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text("${od.dayOfMonth}–${doDnia.dayOfMonth} ${doDnia.format(DateTimeFormatter.ofPattern("MMM", Locale.forLanguageTag("pl")))}",
            color = Kolory.TekstSzary, fontSize = 12.sp)
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        s.tydzien.dni.forEach { d ->
            val ramka = if (d.dzisiaj) Modifier.background(Kolory.KartaJasniejsza, RoundedCornerShape(10.dp))
                .border(1.dp, Kolory.Ramka, RoundedCornerShape(10.dp)) else Modifier
            Column(ramka.width(42.dp).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(d.skrot, color = Kolory.TekstSzary, fontSize = 11.sp)
                Text(LocalDate.parse(d.data).dayOfMonth.toString(), color = Kolory.Tekst, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Box(Modifier.size(if (d.trening) 12.dp else 4.dp).background(if (d.trening) Kolory.Tekst else Kolory.TekstSzary, CircleShape))
            }
        }
    }
}

// masa ciała: aktualna wartość + prosty wykres liniowy z pomiarów
@Composable
private fun KartaMasy(s: Statystyki) = Karta {
    Text("Masa ciała", color = Kolory.Tekst, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.Bottom) {
        Text(s.masa.aktualnaKg?.let { "%.1f".format(it).replace('.', ',') } ?: "–",
            color = Kolory.Tekst, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Text(" kg", color = Kolory.TekstSzary, fontSize = 16.sp, modifier = Modifier.padding(bottom = 6.dp).weight(1f))
        s.masa.zmianaWTymTygodniuKg?.let {
            Text("%+.1f kg w tym tyg.".format(it).replace('.', ','), color = Kolory.Tekst, fontSize = 11.sp,
                modifier = Modifier.background(Kolory.KartaJasniejsza, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp))
        }
    }
    val wartosci = s.masa.pomiary.takeLast(14).map { it.masaKg }
    if (wartosci.size >= 2) {
        Spacer(Modifier.height(12.dp))
        // rysujemy linię wykresu – skalujemy wartości do wysokości płótna
        Canvas(Modifier.fillMaxWidth().height(70.dp)) {
            val min = wartosci.min()
            val zakres = (wartosci.max() - min).takeIf { it > 0 } ?: 1.0
            val krok = size.width / (wartosci.size - 1)
            val punkty = wartosci.mapIndexed { i, v -> Offset(i * krok, (size.height * (1 - (v - min) / zakres)).toFloat()) }
            punkty.zipWithNext().forEach { (a, b) -> drawLine(Kolory.Tekst, a, b, strokeWidth = 4f, cap = StrokeCap.Round) }
        }
    } else {
        Spacer(Modifier.height(8.dp))
        Text("Dodaj kolejny pomiar, żeby zobaczyć wykres.", color = Kolory.TekstSzary, fontSize = 12.sp)
    }
}

// "Ten tydzień": objętość, liczba treningów i czas (tylko zakończone treningi)
@Composable
private fun KartaTygodnia(s: Statystyki) = Karta {
    Row {
        Text("Ten tydzień", color = Kolory.Tekst, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        s.tydzien.zmianaObjetosciProc?.let { Text("%+.0f%% objętości".format(it), color = Kolory.TekstSzary, fontSize = 11.sp) }
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth()) {
        Liczba("%,.0f".format(Locale.forLanguageTag("pl"), s.tydzien.objetoscKg), "Objętość · kg", Modifier.weight(1f))
        Liczba(s.tydzien.liczbaTreningow.toString(), "Treningi", Modifier.weight(1f))
        Liczba(czas(s.tydzien.czasSekundy), "Czas · godz.", Modifier.weight(1f))
    }
}

@Composable
private fun Liczba(wartosc: String, opis: String, modifier: Modifier) = Column(modifier) {
    Text(wartosc, color = Kolory.Tekst, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    Text(opis, color = Kolory.TekstSzary, fontSize = 11.sp)
}

// zamieniamy sekundy na "g:mm"
private fun czas(sekundy: Long): String = "%d:%02d".format(sekundy / 3600, (sekundy % 3600) / 60)

@Composable
private fun OstatnieTreningi(lista: List<Trening>) = Karta {
    Text("Ostatnie treningi", color = Kolory.Tekst, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    if (lista.isEmpty()) {
        Text("Brak zakończonych treningów – czas to zmienić 💪", color = Kolory.TekstSzary, fontSize = 12.sp)
    }
    lista.forEach { t ->
        // data w osobnym wierszu, żeby nie zawijała się w połowie karty
        Column(Modifier.padding(vertical = 6.dp)) {
            Text(t.nazwa, color = Kolory.Tekst, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${t.dataRozpoczecia.take(10)} · ${czas(t.czasSekundy)} · ${"%.0f".format(t.objetoscKg)} kg",
                color = Kolory.TekstSzary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun DolnaNawigacja(naInny: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Kolory.Karta)
            .navigationBarsPadding()      // odstęp od paska nawigacji systemu
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        listOf("Start", "Historia", "Kalendarz", "Profil").forEach { nazwa ->
            val aktywna = nazwa == "Start"
            Text(
                nazwa,
                color = if (aktywna) Kolory.Tekst else Kolory.TekstSzary,
                fontWeight = if (aktywna) FontWeight.Bold else FontWeight.Normal,
                fontSize = 13.sp,
                modifier = Modifier
                    .background(if (aktywna) Kolory.KartaJasniejsza else Kolory.Karta, RoundedCornerShape(50))
                    .clickable { if (!aktywna) naInny(nazwa) }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}
