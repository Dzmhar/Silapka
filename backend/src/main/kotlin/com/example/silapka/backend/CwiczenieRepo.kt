package com.example.silapka.backend

import io.ktor.http.HttpStatusCode
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction

// Słownik ćwiczeń: wbudowane (id_autora = NULL) + prywatne użytkownika.
class CwiczenieRepo {

    // użytkownik widzi tylko ćwiczenia wbudowane i swoje własne (5.1)
    fun widoczne(idUzytkownika: Int): List<CwiczenieDto> = transaction {
        CwiczenieTabela.selectAll()
            .where { CwiczenieTabela.idAutora.isNull() or (CwiczenieTabela.idAutora eq idUzytkownika) }
            .orderBy(CwiczenieTabela.partiaMiesniowa to SortOrder.ASC, CwiczenieTabela.nazwa to SortOrder.ASC)
            .map { it.naDto() }
    }

    fun dodaj(idUzytkownika: Int, z: CwiczenieZadanie): CwiczenieDto = transaction {
        // sprawdzamy czy pola nie są puste i mieszczą się w kolumnach
        blad(z.nazwa.isNotBlank() && z.nazwa.length <= 120) { "Nazwa ćwiczenia jest wymagana (max 120 znaków)" }
        blad(z.partiaMiesniowa.isNotBlank() && z.partiaMiesniowa.length <= 50) { "Partia mięśniowa jest wymagana" }
        blad(z.sprzet.isNotBlank() && z.sprzet.length <= 50) { "Sprzęt jest wymagany" }
        val id = CwiczenieTabela.insertAndGetId {
            it[idAutora] = idUzytkownika
            it[nazwa] = z.nazwa.trim()
            it[partiaMiesniowa] = z.partiaMiesniowa.trim()
            it[sprzet] = z.sprzet.trim()
        }
        CwiczenieDto(id.value, z.nazwa.trim(), z.partiaMiesniowa.trim(), z.sprzet.trim(), wlasne = true)
    }

    private fun ResultRow.naDto() = CwiczenieDto(
        this[CwiczenieTabela.id].value,
        this[CwiczenieTabela.nazwa],
        this[CwiczenieTabela.partiaMiesniowa],
        this[CwiczenieTabela.sprzet],
        wlasne = this[CwiczenieTabela.idAutora] != null
    )

    companion object {
        // ćwiczenie można użyć w planie/treningu tylko jeśli jest wbudowane albo należy do tej osoby (5.1)
        // (wywoływane wewnątrz transakcji)
        fun sprawdzDostep(idCwiczenia: Int, idUzytkownika: Int) {
            val ok = CwiczenieTabela.selectAll().where {
                (CwiczenieTabela.id eq idCwiczenia) and
                    (CwiczenieTabela.idAutora.isNull() or (CwiczenieTabela.idAutora eq idUzytkownika))
            }.any()
            blad(ok, HttpStatusCode.NotFound) { "Ćwiczenie $idCwiczenia nie istnieje albo nie masz do niego dostępu" }
        }
    }
}
