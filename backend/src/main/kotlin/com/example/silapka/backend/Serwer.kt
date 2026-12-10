package com.example.silapka.backend

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.exceptions.ExposedSQLException

// start serwera: najpierw baza, potem Ktor na porcie 8080 (dostępny w całej sieci lokalnej)
fun main() {
    BazaDanych.init()
    embeddedServer(Netty, port = 8080, host = "0.0.0.0", module = Application::modul).start(wait = true)
}

fun Application.modul() {
    install(ContentNegotiation) {
        json(Json {
            ignoreUnknownKeys = true
            prettyPrint = true
            encodeDefaults = true
        })
    }

    // zamieniamy wyjątki na czytelne odpowiedzi JSON {"blad": "..."}
    install(StatusPages) {
        exception<BladApi> { call, e -> call.respond(e.kod, OdpowiedzBledu(e.message)) }
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, OdpowiedzBledu("Niepoprawne dane w żądaniu"))
        }
        // baza odrzuciła zapis (CHECK / UNIQUE / FOREIGN KEY) – druga linia obrony po walidacji w kodzie
        exception<ExposedSQLException> { call, e ->
            call.respond(HttpStatusCode.Conflict, OdpowiedzBledu("Baza odrzuciła zapis: ${e.cause?.message ?: e.message}"))
        }
    }

    val uzytkownicy = UzytkownikRepo()
    val treningi = TreningRepo()
    routing {
        trasy(uzytkownicy, CwiczenieRepo(), PlanRepo(), treningi, Statystyki(treningi, uzytkownicy))
    }
}
