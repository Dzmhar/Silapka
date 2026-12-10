package com.example.silapka.backend

import io.ktor.http.HttpStatusCode
import java.math.BigDecimal
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.max
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction

// Plany treningowe (szablony jednej jednostki) i ich elementy.
class PlanRepo {

    fun lista(idUzytkownika: Int): List<PlanDto> = transaction {
        PlanTabela.selectAll().where { PlanTabela.idUzytkownika eq idUzytkownika }
            .orderBy(PlanTabela.id to SortOrder.ASC)
            .map { pobierzWTransakcji(it[PlanTabela.id].value, idUzytkownika) }
    }

    fun pobierz(idPlanu: Int, idUzytkownika: Int): PlanDto = transaction { pobierzWTransakcji(idPlanu, idUzytkownika) }

    // tworzymy plan razem z elementami (wszystko albo nic – transakcja)
    fun utworz(idUzytkownika: Int, z: PlanZadanie): PlanDto = transaction {
        blad(z.nazwa.isNotBlank() && z.nazwa.length <= 120) { "Nazwa planu jest wymagana (max 120 znaków)" }
        blad(z.rodzaj in Rodzaj.dlaPlanu) { "Rodzaj planu: SILA albo HIPERTROFIA" }
        val id = PlanTabela.insertAndGetId {
            it[PlanTabela.idUzytkownika] = idUzytkownika
            it[nazwa] = z.nazwa.trim()
            it[rodzaj] = z.rodzaj
        }.value
        z.elementy.forEach { dodajElementWTransakcji(id, idUzytkownika, it) }
        pobierzWTransakcji(id, idUzytkownika)
    }

    fun dodajElement(idPlanu: Int, idUzytkownika: Int, z: ElementPlanuZadanie): PlanDto = transaction {
        sprawdzWlasciciela(idPlanu, idUzytkownika)
        dodajElementWTransakcji(idPlanu, idUzytkownika, z)
        pobierzWTransakcji(idPlanu, idUzytkownika)
    }

    // usunięcie planu: elementy znikają kaskadowo, a w treningach id_planu = NULL (ON DELETE SET NULL, 5.5)
    fun usun(idPlanu: Int, idUzytkownika: Int) = transaction {
        sprawdzWlasciciela(idPlanu, idUzytkownika)
        PlanTabela.deleteWhere { PlanTabela.id eq idPlanu }
    }

    // walidacja elementu planu wg ograniczeń z punktu 3.6
    private fun dodajElementWTransakcji(idPlanu: Int, idUzytkownika: Int, e: ElementPlanuZadanie) {
        CwiczenieRepo.sprawdzDostep(e.idCwiczenia, idUzytkownika)
        blad(e.liczbaSerii in 1..50) { "Liczba serii musi być większa od 0" }
        blad(e.powtorzeniaMin >= 1 && e.powtorzeniaMin <= e.powtorzeniaMax) { "Musi być 1 ≤ powtórzenia min ≤ powtórzenia max" }
        blad(e.obciazenieKg == null || e.obciazenieKg >= 0) { "Obciążenie nie może być ujemne" }
        blad(e.przerwaSek == null || e.przerwaSek >= 0) { "Przerwa nie może być ujemna" }

        // kolejność od 1; jak nie podano to wstawiamy na koniec
        val maks = ElementPlanuTabela.kolejnosc.max()
        val ostatnia = ElementPlanuTabela.select(maks).where { ElementPlanuTabela.idPlanu eq idPlanu }.firstOrNull()?.get(maks) ?: 0
        val kolejnosc = e.kolejnosc ?: (ostatnia + 1)
        blad(kolejnosc > 0) { "Kolejność liczymy od 1" }
        val zajeta = ElementPlanuTabela.selectAll().where {
            (ElementPlanuTabela.idPlanu eq idPlanu) and (ElementPlanuTabela.kolejnosc eq kolejnosc)
        }.any()
        blad(!zajeta, HttpStatusCode.Conflict) { "Pozycja $kolejnosc w planie jest już zajęta" }

        ElementPlanuTabela.insert {
            it[ElementPlanuTabela.idPlanu] = idPlanu
            it[idCwiczenia] = e.idCwiczenia
            it[ElementPlanuTabela.kolejnosc] = kolejnosc
            it[liczbaSerii] = e.liczbaSerii
            it[powtorzeniaMin] = e.powtorzeniaMin
            it[powtorzeniaMax] = e.powtorzeniaMax
            it[obciazenieKg] = e.obciazenieKg?.let { kg -> BigDecimal.valueOf(kg) }
            it[przerwaSek] = e.przerwaSek
        }
    }

    private fun pobierzWTransakcji(idPlanu: Int, idUzytkownika: Int): PlanDto {
        val p = sprawdzWlasciciela(idPlanu, idUzytkownika)
        val elementy = (ElementPlanuTabela innerJoin CwiczenieTabela).selectAll()
            .where { ElementPlanuTabela.idPlanu eq idPlanu }
            .orderBy(ElementPlanuTabela.kolejnosc to SortOrder.ASC)
            .map {
                ElementPlanuDto(
                    idElementu = it[ElementPlanuTabela.id].value,
                    idCwiczenia = it[ElementPlanuTabela.idCwiczenia].value,
                    nazwaCwiczenia = it[CwiczenieTabela.nazwa],
                    kolejnosc = it[ElementPlanuTabela.kolejnosc],
                    liczbaSerii = it[ElementPlanuTabela.liczbaSerii],
                    powtorzeniaMin = it[ElementPlanuTabela.powtorzeniaMin],
                    powtorzeniaMax = it[ElementPlanuTabela.powtorzeniaMax],
                    obciazenieKg = it[ElementPlanuTabela.obciazenieKg]?.toDouble(),
                    przerwaSek = it[ElementPlanuTabela.przerwaSek]
                )
            }
        return PlanDto(idPlanu, p[PlanTabela.nazwa], p[PlanTabela.rodzaj], elementy)
    }

    companion object {
        // plan musi należeć do zalogowanego użytkownika (inaczej udajemy że go nie ma)
        fun sprawdzWlasciciela(idPlanu: Int, idUzytkownika: Int) =
            PlanTabela.selectAll().where { (PlanTabela.id eq idPlanu) and (PlanTabela.idUzytkownika eq idUzytkownika) }
                .firstOrNull() ?: throw BladApi(HttpStatusCode.NotFound, "Nie znaleziono planu $idPlanu")
    }
}
