package com.example.silapka.backend

import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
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

// Wbudowana baza ćwiczeń (id_autora = NULL), dodawana przy pierwszym starcie.
object CwiczeniaStartowe {
    private val lista = listOf(
        Triple("Wyciskanie leżąc", "klatka", "sztanga"),
        Triple("Wyciskanie hantli na skosie", "klatka", "hantle"),
        Triple("Rozpiętki na maszynie", "klatka", "maszyna"),
        Triple("Pompki na poręczach", "klatka", "masa ciała"),
        Triple("Martwy ciąg", "plecy", "sztanga"),
        Triple("Wiosłowanie sztangą", "plecy", "sztanga"),
        Triple("Ściąganie drążka wyciągu górnego", "plecy", "maszyna"),
        Triple("Podciąganie na drążku", "plecy", "masa ciała"),
        Triple("Przysiad ze sztangą", "nogi", "sztanga"),
        Triple("Przysiad bułgarski", "nogi", "hantle"),
        Triple("Wypychanie na suwnicy", "nogi", "maszyna"),
        Triple("Uginanie nóg leżąc", "nogi", "maszyna"),
        Triple("Wspięcia na palce stojąc", "nogi", "maszyna"),
        Triple("Wyciskanie żołnierskie (OHP)", "barki", "sztanga"),
        Triple("Wznosy hantli bokiem", "barki", "hantle"),
        Triple("Face pull na wyciągu", "barki", "wyciąg"),
        Triple("Uginanie ramion ze sztangą", "ramiona", "sztanga"),
        Triple("Wyciskanie francuskie", "ramiona", "sztanga"),
        Triple("Uginanie hantla z koncentracją", "ramiona", "hantle"),
        Triple("Plank", "brzuch", "masa ciała")
    )

    fun dodajJesliPusto() = transaction {
        if (CwiczenieTabela.selectAll().empty()) {
            for ((nazwa, partia, sprzet) in lista) {
                CwiczenieTabela.insert {
                    it[idAutora] = null
                    it[CwiczenieTabela.nazwa] = nazwa
                    it[partiaMiesniowa] = partia
                    it[CwiczenieTabela.sprzet] = sprzet
                }
            }
        }
    }
}
