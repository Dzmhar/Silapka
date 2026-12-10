package com.example.silapka.backend

import org.jetbrains.exposed.dao.id.IntIdTable
import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.Table

// Tabele Exposed – odwzorowanie schematu z resources/schemat.sql (który jest 1:1 z dokumentem).
// Same tabele tworzy plik SQL, tutaj są tylko po to, żeby wygodnie pisać zapytania w Kotlinie.
// Daty są tekstem ISO w UTC (patrz Czas.kt).

// 3.1 Użytkownik
object UzytkownikTabela : IntIdTable("uzytkownik", "id_uzytkownika") {
    val email = varchar("email", 255).uniqueIndex()
    val hashHasla = varchar("hash_hasla", 255)
    val nazwaUzytkownika = varchar("nazwa_uzytkownika", 50).uniqueIndex()
    val imieNazwisko = varchar("imie_nazwisko", 100).nullable()
    val wzrostCm = integer("wzrost_cm")
    val dataRejestracji = varchar("data_rejestracji", 30)
}

// 3.2 Pomiar masy ciała
object PomiarMasyTabela : IntIdTable("pomiar_masy_ciala", "id_pomiaru") {
    val idUzytkownika = reference("id_uzytkownika", UzytkownikTabela, onDelete = ReferenceOption.CASCADE)
    val masaKg = decimal("masa_kg", 5, 2)
    val dataPomiaru = varchar("data_pomiaru", 30)
}

// 3.3 Ćwiczenie (id_autora = null -> ćwiczenie wbudowane)
object CwiczenieTabela : IntIdTable("cwiczenie", "id_cwiczenia") {
    val idAutora = optReference("id_autora", UzytkownikTabela, onDelete = ReferenceOption.CASCADE)
    val nazwa = varchar("nazwa", 120)
    val partiaMiesniowa = varchar("partia_miesniowa", 50)
    val sprzet = varchar("sprzet", 50)
}

// 3.4 Plan treningowy
object PlanTabela : IntIdTable("plan_treningowy", "id_planu") {
    val idUzytkownika = reference("id_uzytkownika", UzytkownikTabela, onDelete = ReferenceOption.CASCADE)
    val nazwa = varchar("nazwa", 120)
    val rodzaj = varchar("rodzaj", 20)
}

// 3.5 Element planu
object ElementPlanuTabela : IntIdTable("element_planu", "id_elementu") {
    val idPlanu = reference("id_planu", PlanTabela, onDelete = ReferenceOption.CASCADE)
    val idCwiczenia = reference("id_cwiczenia", CwiczenieTabela, onDelete = ReferenceOption.NO_ACTION)
    val kolejnosc = integer("kolejnosc")
    val liczbaSerii = integer("liczba_serii")
    val powtorzeniaMin = integer("powtorzenia_min")
    val powtorzeniaMax = integer("powtorzenia_max")
    val obciazenieKg = decimal("obciazenie_kg", 6, 2).nullable()
    val przerwaSek = integer("przerwa_sek").nullable()
}

// 3.7 Trening
object TreningTabela : IntIdTable("trening", "id_treningu") {
    val idUzytkownika = reference("id_uzytkownika", UzytkownikTabela, onDelete = ReferenceOption.CASCADE)
    val idPlanu = optReference("id_planu", PlanTabela, onDelete = ReferenceOption.SET_NULL)
    val nazwa = varchar("nazwa", 120)
    val rodzaj = varchar("rodzaj", 20)
    val dataRozpoczecia = varchar("data_rozpoczecia", 30)
    val dataZakonczenia = varchar("data_zakonczenia", 30).nullable()
    val status = varchar("status", 20)
    val dystansKm = decimal("dystans_km", 7, 3).nullable()
}

// 3.8 Ćwiczenie w treningu
object CwiczenieWTreninguTabela : IntIdTable("cwiczenie_w_treningu", "id_cwiczenia_w_treningu") {
    val idTreningu = reference("id_treningu", TreningTabela, onDelete = ReferenceOption.CASCADE)
    val idCwiczenia = reference("id_cwiczenia", CwiczenieTabela, onDelete = ReferenceOption.NO_ACTION)
    val kolejnosc = integer("kolejnosc")
    val przerwaSek = integer("przerwa_sek").nullable()
}

// 3.9 Seria treningowa
object SeriaTabela : IntIdTable("seria_treningowa", "id_serii") {
    val idCwiczeniaWTreningu = reference("id_cwiczenia_w_treningu", CwiczenieWTreninguTabela, onDelete = ReferenceOption.CASCADE)
    val numerSerii = integer("numer_serii")
    val ciezarKg = decimal("ciezar_kg", 6, 2).nullable()
    val powtorzenia = integer("powtorzenia").nullable()
    val czyZakonczona = bool("czy_zakonczona")
}

// Tabela techniczna, poza modelem z dokumentu – tylko do logowania tokenem
object TokenyTabela : Table("tokeny") {
    val token = varchar("token", 64)
    val idUzytkownika = reference("id_uzytkownika", UzytkownikTabela, onDelete = ReferenceOption.CASCADE)
    val dataUtworzenia = varchar("data_utworzenia", 30)
    override val primaryKey = PrimaryKey(token)
}

// Słowniki wartości (w bazie pilnują ich CHECK-i)
object Rodzaj {
    const val SILA = "SILA"
    const val HIPERTROFIA = "HIPERTROFIA"
    const val KARDIO = "KARDIO"
    val dlaPlanu = setOf(SILA, HIPERTROFIA)
    val dlaTreningu = setOf(SILA, HIPERTROFIA, KARDIO)
}

object Status {
    const val W_TRAKCIE = "W_TRAKCIE"
    const val ZAKONCZONY = "ZAKONCZONY"
    const val ANULOWANY = "ANULOWANY"
}
