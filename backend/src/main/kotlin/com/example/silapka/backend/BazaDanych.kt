package com.example.silapka.backend

import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.transaction
import org.slf4j.LoggerFactory

// Połączenie z SQLite + utworzenie schematu z pliku schemat.sql.
object BazaDanych {
    private val log = LoggerFactory.getLogger("BazaDanych")

    fun init(sciezka: String = System.getenv("SILAPKA_DB") ?: "silapka.db") {
        usunStaraBazeJesliTrzeba(sciezka)

        // każde połączenie dostaje PRAGMA foreign_keys = ON – bez tego SQLite ignoruje klucze obce!
        Database.connect(
            url = "jdbc:sqlite:$sciezka?foreign_keys=on",
            driver = "org.sqlite.JDBC",
            setupConnection = { polaczenie ->
                polaczenie.createStatement().use { it.execute("PRAGMA foreign_keys = ON") }
            }
        )
        // SQLite obsługuje sensownie tylko ten poziom izolacji
        TransactionManager.manager.defaultIsolationLevel = Connection.TRANSACTION_SERIALIZABLE

        // tworzymy tabele z pliku SQL (IF NOT EXISTS, więc można odpalać wiele razy)
        transaction {
            for (polecenie in wczytajPoleceniaSql()) exec(polecenie)
            val fk = exec("PRAGMA foreign_keys") { rs -> if (rs.next()) rs.getInt(1) else 0 }
            log.info("Baza: {} | foreign_keys = {}", sciezka, fk)
        }
        CwiczeniaStartowe.dodajJesliPusto()
    }

    // dzielimy plik na pojedyncze polecenia (najpierw wywalamy komentarze --)
    private fun wczytajPoleceniaSql(): List<String> {
        val tekst = BazaDanych::class.java.getResource("/schemat.sql")!!.readText()
        return tekst.lines()
            .map { it.substringBefore("--") }
            .joinToString("\n")
            .split(";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    // Stary model (tabela "users" z 5 listopada) nie jest zgodny z nowym –
    // jeśli znajdziemy taki plik, kasujemy go i baza tworzy się od nowa.
    private fun usunStaraBazeJesliTrzeba(sciezka: String) {
        val plik = File(sciezka)
        if (!plik.exists()) return
        val staryModel = DriverManager.getConnection("jdbc:sqlite:$sciezka").use { c ->
            c.metaData.getTables(null, null, "users", null).use { it.next() }
        }
        if (staryModel) {
            log.warn("Znaleziono bazę w starym modelu ({}), usuwam i tworzę od nowa", sciezka)
            plik.delete()
        }
    }
}

// Wbudowana biblioteka ćwiczeń (id_autora = NULL) – widoczna dla wszystkich użytkowników.
object CwiczeniaStartowe {
    // (nazwa, partia mięśniowa, sprzęt)
    private val lista = listOf(
        // Klatka
        Triple("Wyciskanie leżąc", "Klatka", "Sztanga"),
        Triple("Wyciskanie hantli na skosie", "Klatka", "Hantle"),
        Triple("Wyciskanie hantli leżąc", "Klatka", "Hantle"),
        Triple("Wyciskanie sztangi na skosie", "Klatka", "Sztanga"),
        Triple("Rozpiętki na maszynie", "Klatka", "Maszyna"),
        Triple("Rozpiętki z hantlami", "Klatka", "Hantle"),
        Triple("Pompki", "Klatka", "Masa ciała"),
        Triple("Pompki na poręczach", "Klatka", "Masa ciała"),
        // Plecy
        Triple("Martwy ciąg", "Plecy", "Sztanga"),
        Triple("Podciąganie na drążku", "Plecy", "Drążek"),
        Triple("Podciąganie nachwytem", "Plecy", "Drążek"),
        Triple("Wiosłowanie sztangą", "Plecy", "Sztanga"),
        Triple("Wiosłowanie hantlą", "Plecy", "Hantle"),
        Triple("Ściąganie drążka wyciągu górnego", "Plecy", "Wyciąg"),
        Triple("Wiosłowanie na wyciągu siedząc", "Plecy", "Wyciąg"),
        // Nogi
        Triple("Przysiad ze sztangą", "Nogi", "Sztanga"),
        Triple("Przysiad bułgarski", "Nogi", "Hantle"),
        Triple("Wypychanie na suwnicy", "Nogi", "Maszyna"),
        Triple("Uginanie nóg leżąc", "Nogi", "Maszyna"),
        Triple("Prostowanie nóg na maszynie", "Nogi", "Maszyna"),
        Triple("Wykroki z hantlami", "Nogi", "Hantle"),
        Triple("Martwy ciąg rumuński", "Nogi", "Sztanga"),
        Triple("Wspięcia na palce stojąc", "Nogi", "Maszyna"),
        // Barki
        Triple("Wyciskanie żołnierskie (OHP)", "Barki", "Sztanga"),
        Triple("Wyciskanie hantli nad głowę", "Barki", "Hantle"),
        Triple("Wznosy hantli bokiem", "Barki", "Hantle"),
        Triple("Face pull na wyciągu", "Barki", "Wyciąg"),
        Triple("Odwrotne rozpiętki", "Barki", "Hantle"),
        // Biceps
        Triple("Uginanie ramion ze sztangą", "Biceps", "Sztanga"),
        Triple("Uginanie ramion z hantlami", "Biceps", "Hantle"),
        Triple("Uginanie młotkowe", "Biceps", "Hantle"),
        Triple("Uginanie hantla z koncentracją", "Biceps", "Hantle"),
        // Triceps
        Triple("Wyciskanie francuskie", "Triceps", "Sztanga"),
        Triple("Prostowanie ramion na wyciągu", "Triceps", "Wyciąg"),
        Triple("Wyciskanie wąskim chwytem", "Triceps", "Sztanga"),
        Triple("Prostowanie ramion z hantlą za głową", "Triceps", "Hantle"),
        // Brzuch
        Triple("Plank", "Brzuch", "Masa ciała"),
        Triple("Allahy", "Brzuch", "Wyciąg"),
        Triple("Unoszenie nóg w zwisie", "Brzuch", "Drążek"),
        Triple("Spięcia brzucha", "Brzuch", "Masa ciała"),
        // Kardio
        Triple("Bieg na bieżni", "Kardio", "Bieżnia"),
        Triple("Rower stacjonarny", "Kardio", "Rower"),
        Triple("Wioślarz", "Kardio", "Ergometr"),
        Triple("Orbitrek", "Kardio", "Orbitrek"),
        Triple("Skakanka", "Kardio", "Skakanka")
    )

    // Wywoływane przy każdym starcie. Gdy nie ma ćwiczeń globalnych, dodaje całą bibliotekę.
    // Gdy już są (np. stara baza z 20 ćwiczeniami), uzupełnia brakujące po nazwie
    // i ujednolica partię/sprzęt – nic nie kasujemy, więc historia treningów zostaje.
    fun dodajJesliPusto() = transaction {
        val globalne = CwiczenieTabela.selectAll().where { CwiczenieTabela.idAutora.isNull() }
            .associate { it[CwiczenieTabela.nazwa] to it[CwiczenieTabela.id].value }
        for ((nazwa, partia, sprzet) in lista) {
            val id = globalne[nazwa]
            if (id == null) {
                CwiczenieTabela.insert {
                    it[idAutora] = null
                    it[CwiczenieTabela.nazwa] = nazwa
                    it[partiaMiesniowa] = partia
                    it[CwiczenieTabela.sprzet] = sprzet
                }
            } else {
                CwiczenieTabela.update({ CwiczenieTabela.id eq id }) {
                    it[partiaMiesniowa] = partia
                    it[CwiczenieTabela.sprzet] = sprzet
                }
            }
        }
    }
}
