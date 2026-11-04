package com.example.silapka.backend

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Trasa logowania:
 *  POST /api/auth/register — create the account
 *  POST /api/auth/login    — return token
 *  GET  /api/auth/me       — whoami (Bearer token)
 */
fun Route.authRoutes(repo: UserRepository) {
    val tokens = ConcurrentHashMap<String, String>() // token -> email

    post("/api/auth/register") {
        val req = call.receive<RegisterRequest>()
        if (req.email.isBlank() || req.password.length < 6) {
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("email required, password >= 6 chars"))
            return@post
        }
        val created = runCatching { repo.register(req.email, req.password) }
        created.fold(
            onSuccess = { call.respond(HttpStatusCode.Created, LoginResponse(token = "", email = it.email)) },
            onFailure = { call.respond(HttpStatusCode.Conflict, ErrorResponse("user exists")) }
        )
    }

    post("/api/auth/login") {
        val req = call.receive<LoginRequest>()
        if (!repo.verify(req.email, req.password)) {
            call.respond(HttpStatusCode.Unauthorized, ErrorResponse("bad email or password"))
            return@post
        }
        val token = UUID.randomUUID().toString()
        tokens[token] = req.email.lowercase()
        call.respond(LoginResponse(token = token, email = req.email.lowercase()))
    }

    get("/api/auth/me") {
        val header = call.request.headers["Authorization"].orEmpty()
        val token = header.removePrefix("Bearer ").trim()
        val email = tokens[token]
        if (email == null) {
            call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        } else {
            call.respond(mapOf("email" to email))
        }
    }
}
