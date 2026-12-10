package com.example.silapka.ekrany.logowanie

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.silapka.motyw.Kolory

// Ekran logowania / rejestracji wzorowany na makiecie "Uzupełnij profil" z README.
@Composable
fun EkranLogowania(
    poZalogowaniu: (String) -> Unit,
    viewModel: LogowanieViewModel = viewModel()
) {
    val stan by viewModel.stan.collectAsStateWithLifecycle()

    // systemowy przycisk wstecz na krokach 2–3 cofa o jeden krok
    BackHandler(enabled = stan.rejestracja && stan.krok > 1) { viewModel.wstecz() }

    // safeDrawingPadding = odstęp od paska statusu, nawigacji i klawiatury (wcześniej tego brakowało)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Kolory.Tlo)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(Modifier.height(24.dp))
            if (!stan.rejestracja) {
                // logowanie: jedna biała linia na całą szerokość
                Box(Modifier.fillMaxWidth().height(3.dp).background(Kolory.Tekst, RoundedCornerShape(2.dp)))
            } else {
                // rejestracja: strzałka "←" (od kroku 2), 3 paski kroków i napis "Krok X z 3"
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    if (stan.krok > 1) {
                        Text("←", color = Kolory.Tekst, fontSize = 24.sp,
                            modifier = Modifier.clickable { viewModel.wstecz() }.padding(end = 12.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        repeat(3) { i ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .background(if (i < stan.krok) Kolory.Tekst else Kolory.Ramka, RoundedCornerShape(2.dp))
                            )
                        }
                    }
                    Text("Krok ${stan.krok} z 3", color = Kolory.TekstSzary, fontSize = 12.sp,
                        modifier = Modifier.padding(start = 12.dp))
                }
            }
            Spacer(Modifier.height(28.dp))
            Text(
                if (stan.rejestracja) "TWÓJ KOLEJNY KROK DO FORMY" else "WITAJ PONOWNIE",
                color = Kolory.TekstSzary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (stan.rejestracja) "Uzupełnij profil" else "Zaloguj się",
                color = Kolory.Tekst, fontSize = 30.sp, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text("Zacznij od siebie. Śledź każdy trening, ciężar i postęp.", color = Kolory.TekstSzary, fontSize = 14.sp)
            Spacer(Modifier.height(24.dp))

            if (!stan.rejestracja) {
                // ---- logowanie ----
                Pole("E-mail lub nazwa użytkownika", stan.email, viewModel::zmienEmail, klawiatura = KeyboardType.Email)
                PoleHasla(stan, viewModel)
            } else when (stan.krok) {
                // ---- rejestracja krok 1: e-mail i hasło ----
                1 -> {
                    Pole("E-mail", stan.email, viewModel::zmienEmail, klawiatura = KeyboardType.Email)
                    PoleHasla(stan, viewModel)
                }
                // ---- rejestracja krok 2: nazwa użytkownika i opcjonalne imię ----
                2 -> {
                    Pole("Nazwa użytkownika", stan.nazwaUzytkownika, viewModel::zmienNazwe)
                    Pole("Imię (opcjonalnie)", stan.imie, viewModel::zmienImie)
                }
                // ---- rejestracja krok 3: masa i wzrost obok siebie, jak na makiecie ----
                else -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.weight(1f)) { Pole("Masa ciała (kg)", stan.masaKg, viewModel::zmienMase, klawiatura = KeyboardType.Decimal) }
                        Box(Modifier.weight(1f)) { Pole("Wzrost (cm)", stan.wzrostCm, viewModel::zmienWzrost, klawiatura = KeyboardType.Number) }
                    }
                    Text("🔒  Twoje pomiary są prywatne.", color = Kolory.TekstSzary, fontSize = 12.sp)
                }
            }
            stan.blad?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = Kolory.Blad, fontSize = 13.sp)
            }
            Spacer(Modifier.height(16.dp))
        }

        // biały przycisk-pigułka na dole ekranu
        // rejestracja krok 1–2: "Dalej →" (waliduje tylko ten krok), krok 3 i logowanie: wysyłamy do serwera
        val nastepnyKrok = stan.rejestracja && stan.krok < 3
        Button(
            onClick = { if (nastepnyKrok) viewModel.dalej() else viewModel.wyslij(poZalogowaniu) },
            enabled = !stan.ladowanie,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = Kolory.Tekst, contentColor = Kolory.Tlo),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .imePadding()
        ) {
            if (stan.ladowanie) {
                CircularProgressIndicator(color = Kolory.Tlo, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            } else {
                val napis = when {
                    nastepnyKrok -> "Dalej  →"
                    stan.rejestracja -> "Zaczynamy  →"
                    else -> "Zaloguj  →"
                }
                Text(napis, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            }
        }
        Text(
            if (stan.rejestracja) "Masz już konto? Zaloguj się" else "Nie masz konta? Załóż je",
            color = Kolory.TekstSzary,
            fontSize = 13.sp,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clickable { viewModel.przelaczTryb() }
                .padding(vertical = 14.dp)
        )
    }
}

// pole hasła z przełącznikiem "Pokaż/Ukryj"
@Composable
private fun PoleHasla(stan: StanLogowania, viewModel: LogowanieViewModel) {
    Pole(
        "Hasło", stan.haslo, viewModel::zmienHaslo,
        klawiatura = KeyboardType.Password,
        ukryte = !stan.pokazHaslo,
        dopisek = if (stan.pokazHaslo) "Ukryj" else "Pokaż",
        naDopisek = viewModel::przelaczHaslo
    )
}

// jedno pole formularza: etykieta nad polem + zaokrąglona ramka jak w makiecie
@Composable
private fun Pole(
    etykieta: String,
    wartosc: String,
    naZmiane: (String) -> Unit,
    klawiatura: KeyboardType = KeyboardType.Text,
    ukryte: Boolean = false,
    dopisek: String? = null,
    naDopisek: () -> Unit = {}
) {
    Column(Modifier.padding(bottom = 14.dp)) {
        Text(etykieta, color = Kolory.TekstSzary, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
        OutlinedTextField(
            value = wartosc,
            onValueChange = naZmiane,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(keyboardType = klawiatura),
            visualTransformation = if (ukryte) PasswordVisualTransformation() else VisualTransformation.None,
            trailingIcon = dopisek?.let {
                { Text(it, color = Kolory.TekstSzary, fontSize = 12.sp, modifier = Modifier.clickable { naDopisek() }.padding(12.dp)) }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Kolory.Tekst,
                unfocusedBorderColor = Kolory.Ramka,
                focusedContainerColor = Kolory.Karta,
                unfocusedContainerColor = Kolory.Karta,
                cursorColor = Kolory.Tekst
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
