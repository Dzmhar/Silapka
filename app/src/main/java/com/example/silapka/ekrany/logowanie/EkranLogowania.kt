package com.example.silapka.ekrany.logowanie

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
            // pasek kroków jak na makiecie (tu: 1 z 1 albo krok rejestracji)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                repeat(3) { i ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(3.dp)
                            .background(if (i == 0) Kolory.Tekst else Kolory.Ramka, RoundedCornerShape(2.dp))
                    )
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

            Pole(if (stan.rejestracja) "E-mail" else "E-mail lub nazwa użytkownika", stan.email, viewModel::zmienEmail,
                klawiatura = KeyboardType.Email)
            if (stan.rejestracja) {
                Pole("Nazwa użytkownika", stan.nazwaUzytkownika, viewModel::zmienNazwe)
                Pole("Imię (opcjonalnie)", stan.imie, viewModel::zmienImie)
            }
            Pole(
                "Hasło", stan.haslo, viewModel::zmienHaslo,
                klawiatura = KeyboardType.Password,
                ukryte = !stan.pokazHaslo,
                dopisek = if (stan.pokazHaslo) "Ukryj" else "Pokaż",
                naDopisek = viewModel::przelaczHaslo
            )
            if (stan.rejestracja) {
                // masa i wzrost obok siebie, jak na makiecie
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.weight(1f)) { Pole("Masa ciała (kg)", stan.masaKg, viewModel::zmienMase, klawiatura = KeyboardType.Decimal) }
                    Box(Modifier.weight(1f)) { Pole("Wzrost (cm)", stan.wzrostCm, viewModel::zmienWzrost, klawiatura = KeyboardType.Number) }
                }
                Text("🔒  Twoje pomiary są prywatne.", color = Kolory.TekstSzary, fontSize = 12.sp)
            }
            stan.blad?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = Kolory.Blad, fontSize = 13.sp)
            }
            Spacer(Modifier.height(16.dp))
        }

        // biały przycisk-pigułka na dole ekranu
        Button(
            onClick = { viewModel.wyslij(poZalogowaniu) },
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
                Text(if (stan.rejestracja) "Zaczynamy  →" else "Zaloguj  →", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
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
