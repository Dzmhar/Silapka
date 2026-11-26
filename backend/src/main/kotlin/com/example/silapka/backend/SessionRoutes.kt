package com.example.silapka.backend

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post

/** Live Workout + historia: sesje, serie, autouzupełnianie, tonaż. */
fun Route.sessionRoutes(repo: SessionRepo, userRepo: UserRepository) {

    post("/api/sessions") {
        val email = call.authEmail(userRepo)
            ?: return@post call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        val req = runCatching { call.receive<SessionStartRequest>() }.getOrNull()
        call.respond(HttpStatusCode.Created, repo.start(email, req?.planId))
    }

    get("/api/sessions") {
        val email = call.authEmail(userRepo)
            ?: return@get call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        call.respond(repo.listFor(email))
    }

    // Autouzupełnianie z MVP: ostatnie kg/reps danego ćwiczenia.
    get("/api/sessions/last-set/{exerciseId}") {
        val email = call.authEmail(userRepo)
            ?: return@get call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        val id = call.parameters["exerciseId"]?.toLongOrNull()
        val last = id?.let { repo.lastSetFor(email, it) }
        if (last == null) call.respond(HttpStatusCode.NotFound, ErrorResponse("no previous set"))
        else call.respond(last)
    }

    get("/api/sessions/{id}") {
        val email = call.authEmail(userRepo)
            ?: return@get call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        val id = call.parameters["id"]?.toLongOrNull()
        val session = id?.let { repo.get(it, email) }
        if (session == null) call.respond(HttpStatusCode.NotFound, ErrorResponse("no session"))
        else call.respond(session)
    }

    post("/api/sessions/{id}/sets") {
        val email = call.authEmail(userRepo)
            ?: return@post call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        val id = call.parameters["id"]?.toLongOrNull()
        val req = call.receive<SetRequest>()
        val set = id?.let { repo.addSet(it, email, req) }
        if (set == null) call.respond(HttpStatusCode.NotFound, ErrorResponse("no session"))
        else call.respond(HttpStatusCode.Created, set)
    }

    delete("/api/sessions/sets/{setId}") {
        val email = call.authEmail(userRepo)
            ?: return@delete call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        val setId = call.parameters["setId"]?.toLongOrNull()
        val ok = setId != null && repo.deleteSet(setId, email)
        if (!ok) call.respond(HttpStatusCode.NotFound, ErrorResponse("no set"))
        else call.respond(mapOf("status" to "deleted"))
    }

    post("/api/sessions/{id}/finish") {
        val email = call.authEmail(userRepo)
            ?: return@post call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        val id = call.parameters["id"]?.toLongOrNull()
        val req = call.receive<SessionFinishRequest>()
        val session = id?.let { repo.finish(it, email, req.durationSeconds) }
        if (session == null) call.respond(HttpStatusCode.NotFound, ErrorResponse("no session"))
        else call.respond(session)
    }
}
