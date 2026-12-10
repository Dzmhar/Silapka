package com.example.silapka.backend

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

// Statystyki z rozdziału 6 – wszystko wyliczane z tabel, nic nie jest zapisywane osobno.
class Statystyki(private val treningi: TreningRepo, private val uzytkownicy: UzytkownikRepo) {

    private val skroty = listOf("Pon", "Wt", "Śr", "Czw", "Pt", "Sob", "Nd")

    fun policz(idUzytkownika: Int, strefa: ZoneId): StatystykiDto {
        // do statystyk bierzemy tylko zakończone treningi
        val zakonczone = treningi.lista(idUzytkownika, Status.ZAKONCZONY)
        fun dzien(t: TreningDto): LocalDate = Czas.zTekstu(t.dataRozpoczecia).atZone(strefa).toLocalDate()

        // bieżący tydzień pon.–niedz. w lokalnej strefie
        val dzis = LocalDate.now(strefa)
        val poniedzialek = dzis.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val niedziela = poniedzialek.plusDays(6)
        val wTymTygodniu = zakonczone.filter { dzien(it) in poniedzialek..niedziela }
        val poprzedni = zakonczone.filter { dzien(it) in poniedzialek.minusDays(7)..poniedzialek.minusDays(1) }

        val objetosc = wTymTygodniu.sumOf { it.objetoscKg }
        val objetoscPoprzednia = poprzedni.sumOf { it.objetoscKg }
        // zmiana % tylko gdy w poprzednim tygodniu była jakaś objętość
        val zmianaProc = if (objetoscPoprzednia > 0) (objetosc - objetoscPoprzednia) / objetoscPoprzednia * 100 else null

        val dniZTreningiem = zakonczone.map { dzien(it) }.toSet()
        val dni = (0..6).map { i ->
            val d = poniedzialek.plusDays(i.toLong())
            DzienTygodniaDto(d.toString(), skroty[i], d in dniZTreningiem, d == dzis)
        }

        // seria dni: kolejne dni z treningiem, aktualna musi kończyć się dziś albo wczoraj
        var aktualna = 0
        var d = if (dzis in dniZTreningiem) dzis else dzis.minusDays(1)
        while (d in dniZTreningiem) { aktualna++; d = d.minusDays(1) }
        var najdluzsza = 0
        var biezaca = 0
        var poprzedniDzien: LocalDate? = null
        for (x in dniZTreningiem.sorted()) {
            biezaca = if (poprzedniDzien != null && x == poprzedniDzien.plusDays(1)) biezaca + 1 else 1
            najdluzsza = maxOf(najdluzsza, biezaca)
            poprzedniDzien = x
        }

        // masa: ostatni pomiar to aktualna masa; zmiana = najnowszy - najstarszy w tym tygodniu
        val pomiary = uzytkownicy.pomiary(idUzytkownika)
        val pomiaryTygodnia = pomiary.filter { Czas.zTekstu(it.dataPomiaru).atZone(strefa).toLocalDate() in poniedzialek..niedziela }
        val zmianaMasy = if (pomiaryTygodnia.size >= 2) Math.round((pomiaryTygodnia.last().masaKg - pomiaryTygodnia.first().masaKg) * 100) / 100.0 else null

        // rekord: największy zatwierdzony ciężar w zakończonym treningu + data i powtórzenia z tej serii
        val rekordy = zakonczone
            .flatMap { t -> t.cwiczenia.flatMap { c -> c.serie.filter { it.czyZakonczona }.map { Triple(t, c, it) } } }
            .groupBy { it.second.idCwiczenia }
            .map { (_, wpisy) ->
                val (t, c, s) = wpisy.sortedWith(compareByDescending<Triple<TreningDto, CwiczenieWTreninguDto, SeriaDto>> { it.third.ciezarKg ?: 0.0 }
                    .thenByDescending { it.third.powtorzenia ?: 0 }
                    .thenBy { it.first.dataRozpoczecia }).first()
                RekordDto(c.idCwiczenia, c.nazwaCwiczenia, s.ciezarKg ?: 0.0, s.powtorzenia ?: 0, dzien(t).toString())
            }
            .sortedBy { it.nazwaCwiczenia }

        return StatystykiDto(
            tydzien = TydzienDto(poniedzialek.toString(), niedziela.toString(), objetosc, wTymTygodniu.size,
                wTymTygodniu.sumOf { it.czasSekundy }, zmianaProc, dni),
            aktualnaSeriaDni = aktualna,
            najdluzszaSeriaDni = najdluzsza,
            masa = MasaDto(pomiary.lastOrNull()?.masaKg, zmianaMasy, pomiary),
            rekordy = rekordy
        )
    }
}
