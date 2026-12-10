package com.example.silapka.backend

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

// Wszystkie endpointy REST. Autoryzacja: nagłówek "Authorization: Bearer <token>".

private fun ApplicationCall.token(): String =
    request.headers["Authorization"].orEmpty().removePrefix("Bearer ").trim()

// sprawdzamy token i zwracamy id zalogowanego użytkownika (albo 401)
private fun ApplicationCall.zalogowany(repo: UzytkownikRepo): Int =
    repo.uzytkownikDlaTokenu(token()) ?: throw BladApi(HttpStatusCode.Unauthorized, "Brak sesji – zaloguj się")

private fun ApplicationCall.idZeSciezki(nazwa: String = "id"): Int =
    parameters[nazwa]?.toIntOrNull() ?: throw BladApi(HttpStatusCode.BadRequest, "Złe id w adresie")

fun Route.trasy(
    uzytkownicy: UzytkownikRepo,
    cwiczenia: CwiczenieRepo,
    plany: PlanRepo,
    treningi: TreningRepo,
    statystyki: Statystyki
) {
    route("/api") {
        // ---- konto ----
        post("/auth/rejestracja") {
            call.respond(HttpStatusCode.Created, uzytkownicy.zarejestruj(call.receive()))
        }
        post("/auth/logowanie") {
            call.respond(uzytkownicy.zaloguj(call.receive()))
        }
        post("/auth/wyloguj") {
            uzytkownicy.wyloguj(call.token())
            call.respond(HttpStatusCode.NoContent)
        }
        get("/uzytkownik") {
            call.respond(uzytkownicy.profil(call.zalogowany(uzytkownicy)))
        }
        delete("/uzytkownik") {
            uzytkownicy.usunKonto(call.zalogowany(uzytkownicy))
            call.respond(HttpStatusCode.NoContent)
        }

        // ---- pomiary masy ciała ----
        get("/pomiary") {
            call.respond(uzytkownicy.pomiary(call.zalogowany(uzytkownicy)))
        }
        post("/pomiary") {
            val id = call.zalogowany(uzytkownicy)
            call.respond(HttpStatusCode.Created, uzytkownicy.dodajPomiar(id, call.receive<PomiarZadanie>().masaKg))
        }

        // ---- ćwiczenia ----
        get("/cwiczenia") {
            call.respond(cwiczenia.widoczne(call.zalogowany(uzytkownicy)))
        }
        post("/cwiczenia") {
            val id = call.zalogowany(uzytkownicy)
            call.respond(HttpStatusCode.Created, cwiczenia.dodaj(id, call.receive()))
        }

        // ---- plany ----
        get("/plany") {
            call.respond(plany.lista(call.zalogowany(uzytkownicy)))
        }
        post("/plany") {
            val id = call.zalogowany(uzytkownicy)
            call.respond(HttpStatusCode.Created, plany.utworz(id, call.receive()))
        }
        get("/plany/{id}") {
            call.respond(plany.pobierz(call.idZeSciezki(), call.zalogowany(uzytkownicy)))
        }
        post("/plany/{id}/elementy") {
            val id = call.zalogowany(uzytkownicy)
            call.respond(HttpStatusCode.Created, plany.dodajElement(call.idZeSciezki(), id, call.receive()))
        }
        delete("/plany/{id}") {
            plany.usun(call.idZeSciezki(), call.zalogowany(uzytkownicy))
            call.respond(HttpStatusCode.NoContent)
        }

        // ---- treningi ----
        get("/treningi") {
            call.respond(treningi.lista(call.zalogowany(uzytkownicy), call.request.queryParameters["status"]))
        }
        get("/treningi/aktywny") {
            val t = treningi.aktywny(call.zalogowany(uzytkownicy))
            if (t == null) call.respond(HttpStatusCode.NoContent) else call.respond(t)
        }
        post("/treningi") {
            val id = call.zalogowany(uzytkownicy)
            call.respond(HttpStatusCode.Created, treningi.rozpocznij(id, call.receive()))
        }
        get("/treningi/{id}") {
            call.respond(treningi.szczegoly(call.idZeSciezki(), call.zalogowany(uzytkownicy)))
        }
        post("/treningi/{id}/cwiczenia") {
            val id = call.zalogowany(uzytkownicy)
            call.respond(HttpStatusCode.Created, treningi.dodajCwiczenie(call.idZeSciezki(), id, call.receive()))
        }
        post("/cwiczenia-w-treningu/{id}/serie") {
            val id = call.zalogowany(uzytkownicy)
            call.respond(HttpStatusCode.Created, treningi.dodajSerie(call.idZeSciezki(), id, call.receive()))
        }
        put("/serie/{id}") {
            val id = call.zalogowany(uzytkownicy)
            call.respond(treningi.zmienSerie(call.idZeSciezki(), id, call.receive()))
        }
        post("/treningi/{id}/zakoncz") {
            val id = call.zalogowany(uzytkownicy)
            val z = runCatching { call.receive<ZakonczZadanie>() }.getOrDefault(ZakonczZadanie())
            call.respond(treningi.zakoncz(call.idZeSciezki(), id, z))
        }
        post("/treningi/{id}/anuluj") {
            call.respond(treningi.anuluj(call.idZeSciezki(), call.zalogowany(uzytkownicy)))
        }
        delete("/treningi/{id}") {
            treningi.usun(call.idZeSciezki(), call.zalogowany(uzytkownicy))
            call.respond(HttpStatusCode.NoContent)
        }

        // ---- statystyki / dashboard ----
        get("/statystyki") {
            val id = call.zalogowany(uzytkownicy)
            call.respond(statystyki.policz(id, Czas.strefa(call.request.queryParameters["strefa"])))
        }
    }
}
