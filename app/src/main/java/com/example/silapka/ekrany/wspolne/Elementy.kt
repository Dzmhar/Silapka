package com.example.silapka.ekrany.wspolne

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.silapka.motyw.Kolory

// Mały "chip" do filtrów i wyboru rodzaju treningu – biały gdy zaznaczony, ciemny gdy nie
@Composable
fun Chip(tekst: String, zaznaczony: Boolean, naKlik: () -> Unit, modifier: Modifier = Modifier) {
    val ksztalt = RoundedCornerShape(50)
    Text(
        tekst,
        color = if (zaznaczony) Kolory.Tlo else Kolory.Tekst,
        fontSize = 13.sp,
        fontWeight = if (zaznaczony) FontWeight.SemiBold else FontWeight.Normal,
        modifier = modifier
            .background(if (zaznaczony) Kolory.Tekst else Kolory.Karta, ksztalt)
            .border(1.dp, if (zaznaczony) Kolory.Tekst else Kolory.Ramka, ksztalt)
            .clickable { naKlik() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}
