package com.example.silapka.backend

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.log
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.delete
import io.ktor.server.routing.put
import io.ktor.server.routing.route

/** Kontekst uwierzytelnienia: email z Bearer tokenu (null = brak sesji). */
fun ApplicationCall.authEmail(userRepo: UserRepository): String? =
    userRepo.emailForToken(this.request.headers["Authorization"].orEmpty().removePrefix("Bearer ").trim())

fun Route.authRoutes(userRepo: UserRepository) {

    post("/api/auth/register") {
        val req = call.receive<RegisterRequest>()
        if (req.email.isBlank() || req.password.length < 6) {
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("email required, password >= 6 chars"))
            return@post
        }
        val created = runCatching { userRepo.register(req) }
        created.fold(
            onSuccess = { call.respond(HttpStatusCode.Created, LoginResponse(token = "", email = it.email)) },
            onFailure = { call.respond(HttpStatusCode.Conflict, ErrorResponse("user exists")) }
        )
    }

    post("/api/auth/login") {
        val req = call.receive<LoginRequest>()
        if (!userRepo.verify(req.email, req.password)) {
            call.respond(HttpStatusCode.Unauthorized, ErrorResponse("bad email or password"))
            return@post
        }
        val token = java.util.UUID.randomUUID().toString()
        userRepo.saveToken(token, req.email)
        call.respond(LoginResponse(token = token, email = req.email.lowercase()))
    }

    get("/api/auth/me") {
        val email = call.authEmail(userRepo)
        if (email == null) {
            call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        } else {
            val u = userRepo.findByEmail(email)!!
            call.respond(mapOf(
                "email" to u.email,
                "weightKg" to (u.weightKg?.toString() ?: "-"),
                "heightCm" to (u.heightCm?.toString() ?: "-")
            ))
        }
    }

    put("/api/auth/profile") {
        val email = call.authEmail(userRepo)
        if (email == null) {
            call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
            return@put
        }
        val req = call.receive<RegisterRequest>()
        userRepo.updateProfile(email, req.weightKg, req.heightCm)
        call.respond(mapOf("email" to email))
    }
}
