package com.example.silapka.backend

import io.ktor.http.HttpStatusCode
import java.math.BigDecimal
import java.util.UUID
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.lowerCase
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction

// Konto użytkownika, pomiary masy ciała i tokeny logowania.
class UzytkownikRepo {

    // rejestracja (5.1): konto + pierwszy pomiar masy w jednej transakcji
    fun zarejestruj(z: RejestracjaZadanie): LogowanieOdpowiedz = transaction {
        val email = z.email.trim().lowercase()
        val nazwa = z.nazwaUzytkownika.trim()

        // sprawdzamy czy dane z formularza mają sens
        blad(email.contains("@") && email.length <= 255) { "Niepoprawny e-mail" }
        blad(z.haslo.length >= 6) { "Hasło musi mieć co najmniej 6 znaków" }
        blad(nazwa.length in 3..50) { "Nazwa użytkownika musi mieć 3–50 znaków" }
        // sprawdzamy czy waga i wzrost są dodatnie
        blad(z.masaKg > 0 && z.masaKg < 1000) { "Masa ciała musi być dodatnia" }
        blad(z.wzrostCm in 1..300) { "Wzrost musi być dodatni" }

        // e-mail i nazwa użytkownika muszą być unikalne
        val zajete = UzytkownikTabela.selectAll().where {
            (UzytkownikTabela.email.lowerCase() eq email) or (UzytkownikTabela.nazwaUzytkownika.lowerCase() eq nazwa.lowercase())
        }.any()
        blad(!zajete, HttpStatusCode.Conflict) { "Taki e-mail lub nazwa użytkownika już istnieje" }

        val teraz = Czas.naTekst(Czas.teraz())
        val id = UzytkownikTabela.insertAndGetId {
            it[UzytkownikTabela.email] = email
            it[hashHasla] = Hasla.zahashuj(z.haslo)
            it[nazwaUzytkownika] = nazwa
            it[imieNazwisko] = z.imieNazwisko?.trim()?.ifBlank { null }
            it[wzrostCm] = z.wzrostCm
            it[dataRejestracji] = teraz
        }
        // pierwszy pomiar masy pochodzi z formularza rejestracji
        PomiarMasyTabela.insert {
            it[idUzytkownika] = id
            it[masaKg] = BigDecimal.valueOf(z.masaKg)
            it[dataPomiaru] = teraz
        }
        LogowanieOdpowiedz(nowyToken(id.value), profil(id.value))
    }

    // logowanie e-mailem albo nazwą użytkownika
    fun zaloguj(z: LogowanieZadanie): LogowanieOdpowiedz = transaction {
        val login = z.login.trim().lowercase()
        val wiersz = UzytkownikTabela.selectAll().where {
            (UzytkownikTabela.email.lowerCase() eq login) or (UzytkownikTabela.nazwaUzytkownika.lowerCase() eq login)
        }.firstOrNull()
        val ok = wiersz != null && Hasla.sprawdz(z.haslo, wiersz[UzytkownikTabela.hashHasla])
        blad(ok, HttpStatusCode.Unauthorized) { "Zły login lub hasło" }
        val id = wiersz!![UzytkownikTabela.id].value
        LogowanieOdpowiedz(nowyToken(id), profil(id))
    }

    fun profil(idUzytkownika: Int): UzytkownikDto = transaction {
        val w = UzytkownikTabela.selectAll().where { UzytkownikTabela.id eq idUzytkownika }.firstOrNull()
            ?: throw BladApi(HttpStatusCode.NotFound, "Brak użytkownika")
        UzytkownikDto(
            idUzytkownika = idUzytkownika,
            email = w[UzytkownikTabela.email],
            nazwaUzytkownika = w[UzytkownikTabela.nazwaUzytkownika],
            imieNazwisko = w[UzytkownikTabela.imieNazwisko],
            wzrostCm = w[UzytkownikTabela.wzrostCm],
            dataRejestracji = w[UzytkownikTabela.dataRejestracji],
            aktualnaMasaKg = pomiary(idUzytkownika).lastOrNull()?.masaKg
        )
    }

    // usunięcie konta – kaskady w bazie usuwają pomiary, plany, treningi itd. (5.5)
    fun usunKonto(idUzytkownika: Int) = transaction {
        UzytkownikTabela.deleteWhere { UzytkownikTabela.id eq idUzytkownika }
    }

    // ---- pomiary masy ciała ----

    // pomiary posortowane od najstarszego; przy tej samej dacie decyduje id (rozdział 6)
    fun pomiary(idUzytkownika: Int): List<PomiarDto> = transaction {
        PomiarMasyTabela.selectAll().where { PomiarMasyTabela.idUzytkownika eq idUzytkownika }
            .orderBy(PomiarMasyTabela.dataPomiaru to SortOrder.ASC, PomiarMasyTabela.id to SortOrder.ASC)
            .map { it.naPomiar() }
    }

    // kolejny pomiar jest dopisywany, a nie nadpisuje poprzedniego
    fun dodajPomiar(idUzytkownika: Int, masaKg: Double): PomiarDto = transaction {
        blad(masaKg > 0 && masaKg < 1000) { "Masa ciała musi być dodatnia" }
        val id = PomiarMasyTabela.insertAndGetId {
            it[PomiarMasyTabela.idUzytkownika] = idUzytkownika
            it[PomiarMasyTabela.masaKg] = BigDecimal.valueOf(masaKg)
            it[dataPomiaru] = Czas.naTekst(Czas.teraz())
        }
        PomiarMasyTabela.selectAll().where { PomiarMasyTabela.id eq id }.first().naPomiar()
    }

    private fun ResultRow.naPomiar() = PomiarDto(
        this[PomiarMasyTabela.id].value,
        this[PomiarMasyTabela.masaKg].toDouble(),
        this[PomiarMasyTabela.dataPomiaru]
    )

    // ---- tokeny (technicznie, poza modelem) ----

    private fun nowyToken(idUzytkownika: Int): String {
        val token = UUID.randomUUID().toString()
        TokenyTabela.insert {
            it[TokenyTabela.token] = token
            it[TokenyTabela.idUzytkownika] = idUzytkownika
            it[dataUtworzenia] = Czas.naTekst(Czas.teraz())
        }
        return token
    }

    fun uzytkownikDlaTokenu(token: String): Int? = transaction {
        TokenyTabela.selectAll().where { TokenyTabela.token eq token }.firstOrNull()?.get(TokenyTabela.idUzytkownika)?.value
    }

    fun wyloguj(token: String) = transaction {
        TokenyTabela.deleteWhere { TokenyTabela.token eq token }
    }
}
