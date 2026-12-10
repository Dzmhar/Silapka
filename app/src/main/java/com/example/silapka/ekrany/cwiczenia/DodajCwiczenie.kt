package com.example.silapka.ekrany.cwiczenia

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.silapka.motyw.Kolory

// Ekran "Dodaj ćwiczenie" – na razie prosty, tylko nazwa ćwiczenia.
@Composable
fun DodajCwiczenie(viewModel: DodajCwiczenieViewModel, wstecz: () -> Unit) {
    val stan by viewModel.stan.collectAsStateWithLifecycle()
    BackHandler { wstecz() }

    // przy każdym otwarciu ekranu zaczynamy z pustym formularzem
    LaunchedEffect(Unit) { viewModel.wyczysc() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Kolory.Tlo)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        // górny pasek: strzałka wstecz + tytuł
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("←", color = Kolory.Tekst, fontSize = 24.sp,
                modifier = Modifier.clickable { wstecz() }.padding(end = 16.dp))
            Text("Własne ćwiczenie", color = Kolory.Tekst, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(28.dp))

        Text("Nazwa ćwiczenia", color = Kolory.TekstSzary, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
        OutlinedTextField(
            value = stan.nazwa,
            onValueChange = viewModel::zmienNazwe,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            placeholder = { Text("np. Wyciskanie leżąc", color = Kolory.TekstSzary) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Kolory.Tekst,
                unfocusedBorderColor = Kolory.Ramka,
                focusedContainerColor = Kolory.Karta,
                unfocusedContainerColor = Kolory.Karta,
                cursorColor = Kolory.Tekst
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(20.dp))

        Button(
            onClick = viewModel::zapisz,
            enabled = !stan.zapisywanie,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = Kolory.Tekst, contentColor = Kolory.Tlo),
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            if (stan.zapisywanie) {
                CircularProgressIndicator(color = Kolory.Tlo, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            } else {
                Text("Zapisz", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            }
        }
        stan.komunikat?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = if (stan.dodano) Kolory.Tekst else Kolory.Blad, fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }

        Spacer(Modifier.weight(1f))
        Text(
            "Ekran w budowie – więcej opcji (partia mięśni, typ, plan) w kolejnej wersji.",
            color = Kolory.TekstSzary, fontSize = 12.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
        )
    }
}
