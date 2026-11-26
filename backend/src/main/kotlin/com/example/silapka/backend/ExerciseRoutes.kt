package com.example.silapka.backend

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

/** GET /api/exercises?group=klatka&q=wyciskanie, GET /api/exercises/{id}, POST /api/exercises (niestandardowe). */
fun Route.exerciseRoutes(repo: ExerciseRepo, userRepo: UserRepository) {

    get("/api/exercises") {
        val group = call.request.queryParameters["group"]
        val q = call.request.queryParameters["q"]
        call.respond(repo.list(group, q))
    }

    get("/api/exercises/{id}") {
        val id = call.parameters["id"]?.toLongOrNull()
        val ex = id?.let { repo.get(it) }
        if (ex == null) call.respond(HttpStatusCode.NotFound, ErrorResponse("no exercise"))
        else call.respond(ex)
    }

    post("/api/exercises") {
        val email = call.authEmail(userRepo)
        if (email == null) {
            call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
            return@post
        }
        val req = call.receive<ExerciseRequest>()
        val created = runCatching { repo.addCustom(req, email) }
        created.fold(
            onSuccess = { call.respond(HttpStatusCode.Created, it) },
            onFailure = { call.respond(HttpStatusCode.BadRequest, ErrorResponse(it.message ?: "bad request")) }
        )
    }
}
