package com.example.silapka.backend

import io.ktor.http.HttpStatusCode
import java.math.BigDecimal
import java.time.Duration
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.max
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update

// Treningi (sesje), ćwiczenia w treningu i serie – cały "trening na żywo".
class TreningRepo {

    // rozpoczęcie treningu (5.2, 5.3): z planu albo bez planu
    fun rozpocznij(idUzytkownika: Int, z: StartTreninguZadanie): TreningDto = transaction {
        // jeden użytkownik może mieć najwyżej jeden aktywny trening
        val maAktywny = TreningTabela.selectAll().where {
            (TreningTabela.idUzytkownika eq idUzytkownika) and (TreningTabela.status eq Status.W_TRAKCIE)
        }.any()
        blad(!maAktywny, HttpStatusCode.Conflict) { "Masz już trwający trening – zakończ go albo anuluj" }

        val teraz = Czas.naTekst(Czas.teraz())
        val idTreningu: Int
        if (z.idPlanu != null) {
            // tworzymy nowy trening na podstawie planu – plan musi być nasz i nie może być pusty
            val plan = PlanRepo.sprawdzWlasciciela(z.idPlanu, idUzytkownika)
            val elementy = ElementPlanuTabela.selectAll().where { ElementPlanuTabela.idPlanu eq z.idPlanu }
                .orderBy(ElementPlanuTabela.kolejnosc to SortOrder.ASC).toList()
            blad(elementy.isNotEmpty()) { "Plan jest pusty – dodaj co najmniej jedno ćwiczenie" }

            idTreningu = TreningTabela.insertAndGetId {
                it[TreningTabela.idUzytkownika] = idUzytkownika
                it[idPlanu] = z.idPlanu
                it[nazwa] = plan[PlanTabela.nazwa]      // nazwa i rodzaj kopiowane z planu
                it[rodzaj] = plan[PlanTabela.rodzaj]
                it[dataRozpoczecia] = teraz
                it[status] = Status.W_TRAKCIE
            }.value

            // kopiujemy ćwiczenia z planu w tej samej kolejności i przygotowujemy niepotwierdzone serie
            elementy.forEachIndexed { i, e ->
                val idCwt = CwiczenieWTreninguTabela.insertAndGetId {
                    it[CwiczenieWTreninguTabela.idTreningu] = idTreningu
                    it[idCwiczenia] = e[ElementPlanuTabela.idCwiczenia]
                    it[kolejnosc] = i + 1
                    it[przerwaSek] = e[ElementPlanuTabela.przerwaSek]
                }
                for (nr in 1..e[ElementPlanuTabela.liczbaSerii]) {
                    SeriaTabela.insert {
                        it[idCwiczeniaWTreningu] = idCwt
                        it[numerSerii] = nr
                        it[ciezarKg] = e[ElementPlanuTabela.obciazenieKg]
                        it[powtorzenia] = e[ElementPlanuTabela.powtorzeniaMin] // na start dolna granica zakresu
                        it[czyZakonczona] = false
                    }
                }
            }
        } else {
            // trening bez planu – nazwa i rodzaj podane ręcznie (np. kardio)
            val nazwa = z.nazwa?.trim().orEmpty()
            blad(nazwa.isNotEmpty() && nazwa.length <= 120) { "Podaj nazwę treningu" }
            blad(z.rodzaj in Rodzaj.dlaTreningu) { "Rodzaj treningu: SILA, HIPERTROFIA albo KARDIO" }
            idTreningu = TreningTabela.insertAndGetId {
                it[TreningTabela.idUzytkownika] = idUzytkownika
                it[idPlanu] = null
                it[TreningTabela.nazwa] = nazwa
                it[rodzaj] = z.rodzaj!!
                it[dataRozpoczecia] = teraz
                it[status] = Status.W_TRAKCIE
            }.value
        }
        szczegolyWTransakcji(idTreningu, idUzytkownika)
    }

    // ręczne dodanie ćwiczenia do trwającego treningu (siłowego)
    fun dodajCwiczenie(idTreningu: Int, idUzytkownika: Int, z: DodajCwiczenieZadanie): TreningDto = transaction {
        val t = trwajacy(idTreningu, idUzytkownika)
        blad(t[TreningTabela.rodzaj] != Rodzaj.KARDIO) { "Trening kardio nie ma ćwiczeń ani serii" }
        CwiczenieRepo.sprawdzDostep(z.idCwiczenia, idUzytkownika)
        blad(z.przerwaSek == null || z.przerwaSek >= 0) { "Przerwa nie może być ujemna" }
        val maks = CwiczenieWTreninguTabela.kolejnosc.max()
        val ostatnia = CwiczenieWTreninguTabela.select(maks)
            .where { CwiczenieWTreninguTabela.idTreningu eq idTreningu }.firstOrNull()?.get(maks) ?: 0
        CwiczenieWTreninguTabela.insert {
            it[CwiczenieWTreninguTabela.idTreningu] = idTreningu
            it[idCwiczenia] = z.idCwiczenia
            it[kolejnosc] = ostatnia + 1
            it[przerwaSek] = z.przerwaSek
        }
        szczegolyWTransakcji(idTreningu, idUzytkownika)
    }

    // nowa seria dla ćwiczenia w treningu – numer kolejny
    fun dodajSerie(idCwt: Int, idUzytkownika: Int, z: SeriaZadanie): TreningDto = transaction {
        val idTreningu = treningDlaCwiczenia(idCwt)
        trwajacy(idTreningu, idUzytkownika)
        sprawdzSerie(z)
        val maks = SeriaTabela.numerSerii.max()
        val ostatni = SeriaTabela.select(maks).where { SeriaTabela.idCwiczeniaWTreningu eq idCwt }.firstOrNull()?.get(maks) ?: 0
        SeriaTabela.insert {
            it[idCwiczeniaWTreningu] = idCwt
            it[numerSerii] = ostatni + 1
            it[ciezarKg] = z.ciezarKg?.let { kg -> BigDecimal.valueOf(kg) }
            it[powtorzenia] = z.powtorzenia
            it[czyZakonczona] = z.czyZakonczona
        }
        szczegolyWTransakcji(idTreningu, idUzytkownika)
    }

    // edycja ciężaru/powtórzeń i potwierdzenie serii
    fun zmienSerie(idSerii: Int, idUzytkownika: Int, z: SeriaZadanie): TreningDto = transaction {
        val seria = SeriaTabela.selectAll().where { SeriaTabela.id eq idSerii }.firstOrNull()
            ?: throw BladApi(HttpStatusCode.NotFound, "Nie znaleziono serii")
        val idTreningu = treningDlaCwiczenia(seria[SeriaTabela.idCwiczeniaWTreningu].value)
        trwajacy(idTreningu, idUzytkownika)
        sprawdzSerie(z)
        SeriaTabela.update({ SeriaTabela.id eq idSerii }) {
            it[ciezarKg] = z.ciezarKg?.let { kg -> BigDecimal.valueOf(kg) }
            it[powtorzenia] = z.powtorzenia
            it[czyZakonczona] = z.czyZakonczona
        }
        szczegolyWTransakcji(idTreningu, idUzytkownika)
    }

    // zakończenie treningu (5.2) – siłowy musi mieć min. 1 potwierdzoną serię, dystans tylko dla kardio
    fun zakoncz(idTreningu: Int, idUzytkownika: Int, z: ZakonczZadanie): TreningDto = transaction {
        val t = trwajacy(idTreningu, idUzytkownika)
        val kardio = t[TreningTabela.rodzaj] == Rodzaj.KARDIO
        if (kardio) {
            blad(z.dystansKm == null || z.dystansKm > 0) { "Dystans musi być dodatni" }
        } else {
            blad(z.dystansKm == null) { "Dystans podaje się tylko dla kardio" }
            val zatwierdzone = (SeriaTabela innerJoin CwiczenieWTreninguTabela).selectAll().where {
                (CwiczenieWTreninguTabela.idTreningu eq idTreningu) and (SeriaTabela.czyZakonczona eq true)
            }.count()
            blad(zatwierdzone > 0) { "Zatwierdź co najmniej jedną serię przed zakończeniem treningu" }
        }
        TreningTabela.update({ TreningTabela.id eq idTreningu }) {
            it[status] = Status.ZAKONCZONY
            it[dataZakonczenia] = Czas.naTekst(Czas.teraz())
            if (kardio) it[dystansKm] = z.dystansKm?.let { km -> BigDecimal.valueOf(km) }
        }
        szczegolyWTransakcji(idTreningu, idUzytkownika)
    }

    fun anuluj(idTreningu: Int, idUzytkownika: Int): TreningDto = transaction {
        trwajacy(idTreningu, idUzytkownika)
        TreningTabela.update({ TreningTabela.id eq idTreningu }) {
            it[status] = Status.ANULOWANY
            it[dataZakonczenia] = Czas.naTekst(Czas.teraz())
        }
        szczegolyWTransakcji(idTreningu, idUzytkownika)
    }

    // świadome usunięcie z historii – ćwiczenia i serie lecą kaskadowo
    fun usun(idTreningu: Int, idUzytkownika: Int) = transaction {
        wlasny(idTreningu, idUzytkownika)
        TreningTabela.deleteWhere { TreningTabela.id eq idTreningu }
    }

    fun lista(idUzytkownika: Int, status: String?): List<TreningDto> = transaction {
        TreningTabela.selectAll().where {
            if (status == null) TreningTabela.idUzytkownika eq idUzytkownika
            else (TreningTabela.idUzytkownika eq idUzytkownika) and (TreningTabela.status eq status)
        }.orderBy(TreningTabela.dataRozpoczecia to SortOrder.DESC)
            .map { szczegolyWTransakcji(it[TreningTabela.id].value, idUzytkownika) }
    }

    fun aktywny(idUzytkownika: Int): TreningDto? = transaction {
        TreningTabela.selectAll().where {
            (TreningTabela.idUzytkownika eq idUzytkownika) and (TreningTabela.status eq Status.W_TRAKCIE)
        }.firstOrNull()?.let { szczegolyWTransakcji(it[TreningTabela.id].value, idUzytkownika) }
    }

    fun szczegoly(idTreningu: Int, idUzytkownika: Int): TreningDto = transaction { szczegolyWTransakcji(idTreningu, idUzytkownika) }

    // ---- pomocnicze ----

    // seria zatwierdzona wymaga ciężaru ≥ 0 i powtórzeń > 0 (3.9)
    private fun sprawdzSerie(z: SeriaZadanie) {
        blad(z.ciezarKg == null || z.ciezarKg >= 0) { "Ciężar nie może być ujemny" }
        blad(z.powtorzenia == null || z.powtorzenia > 0) { "Powtórzenia muszą być większe od 0" }
        if (z.czyZakonczona) blad(z.ciezarKg != null && z.powtorzenia != null) { "Żeby zatwierdzić serię wpisz ciężar i powtórzenia" }
    }

    private fun treningDlaCwiczenia(idCwt: Int): Int =
        CwiczenieWTreninguTabela.selectAll().where { CwiczenieWTreninguTabela.id eq idCwt }.firstOrNull()
            ?.get(CwiczenieWTreninguTabela.idTreningu)?.value
            ?: throw BladApi(HttpStatusCode.NotFound, "Nie znaleziono ćwiczenia w treningu")

    private fun wlasny(idTreningu: Int, idUzytkownika: Int): ResultRow =
        TreningTabela.selectAll().where { (TreningTabela.id eq idTreningu) and (TreningTabela.idUzytkownika eq idUzytkownika) }
            .firstOrNull() ?: throw BladApi(HttpStatusCode.NotFound, "Nie znaleziono treningu")

    // edytować można tylko trening w trakcie
    private fun trwajacy(idTreningu: Int, idUzytkownika: Int): ResultRow {
        val t = wlasny(idTreningu, idUzytkownika)
        blad(t[TreningTabela.status] == Status.W_TRAKCIE, HttpStatusCode.Conflict) { "Trening nie jest już w trakcie" }
        return t
    }

    // składamy cały trening z ćwiczeniami i seriami + liczymy czas, objętość, tempo (rozdział 6)
    private fun szczegolyWTransakcji(idTreningu: Int, idUzytkownika: Int): TreningDto {
        val t = wlasny(idTreningu, idUzytkownika)
        val cwiczenia = (CwiczenieWTreninguTabela innerJoin CwiczenieTabela).selectAll()
            .where { CwiczenieWTreninguTabela.idTreningu eq idTreningu }
            .orderBy(CwiczenieWTreninguTabela.kolejnosc to SortOrder.ASC)
            .map { c ->
                val idCwt = c[CwiczenieWTreninguTabela.id].value
                val serie = SeriaTabela.selectAll().where { SeriaTabela.idCwiczeniaWTreningu eq idCwt }
                    .orderBy(SeriaTabela.numerSerii to SortOrder.ASC)
                    .map {
                        SeriaDto(it[SeriaTabela.id].value, it[SeriaTabela.numerSerii], it[SeriaTabela.ciezarKg]?.toDouble(),
                            it[SeriaTabela.powtorzenia], it[SeriaTabela.czyZakonczona])
                    }
                CwiczenieWTreninguDto(idCwt, c[CwiczenieWTreninguTabela.idCwiczenia].value, c[CwiczenieTabela.nazwa],
                    c[CwiczenieWTreninguTabela.kolejnosc], c[CwiczenieWTreninguTabela.przerwaSek], serie)
            }

        // liczymy objętość tylko z zatwierdzonych serii
        val zatwierdzone = cwiczenia.flatMap { it.serie }.filter { it.czyZakonczona }
        val objetosc = zatwierdzone.sumOf { (it.ciezarKg ?: 0.0) * (it.powtorzenia ?: 0) }

        // czas = koniec - start; w trakcie: teraz - start
        val start = Czas.zTekstu(t[TreningTabela.dataRozpoczecia])
        val koniec = t[TreningTabela.dataZakonczenia]?.let { Czas.zTekstu(it) } ?: Czas.teraz()
        val sekundy = Duration.between(start, koniec).seconds.coerceAtLeast(0)
        val dystans = t[TreningTabela.dystansKm]?.toDouble()
        val tempo = if (dystans != null && dystans > 0) (sekundy / 60.0) / dystans else null

        return TreningDto(
            idTreningu = idTreningu,
            idPlanu = t[TreningTabela.idPlanu]?.value,
            nazwa = t[TreningTabela.nazwa],
            rodzaj = t[TreningTabela.rodzaj],
            status = t[TreningTabela.status],
            dataRozpoczecia = t[TreningTabela.dataRozpoczecia],
            dataZakonczenia = t[TreningTabela.dataZakonczenia],
            dystansKm = dystans,
            czasSekundy = sekundy,
            objetoscKg = objetosc,
            liczbaSeriiZatwierdzonych = zatwierdzone.size,
            tempoMinNaKm = tempo,
            cwiczenia = cwiczenia
        )
    }
}
