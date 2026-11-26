package com.example.silapka.backend

import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json

fun main() {
    DatabaseFactory.init()
    embeddedServer(Netty, port = 8080, host = "0.0.0.0", module = Application::module).start(wait = true)
}

fun Application.module() {
    install(ContentNegotiation) {
        json(Json {
            ignoreUnknownKeys = true
            prettyPrint = true
            encodeDefaults = true
        })
    }
    val userRepo = UserRepository()
    val exerciseRepo = ExerciseRepo()
    val planRepo = PlanRepo()
    val sessionRepo = SessionRepo()
    routing {
        authRoutes(userRepo)
        exerciseRoutes(exerciseRepo, userRepo)
        planRoutes(planRepo, userRepo)
        sessionRoutes(sessionRepo, userRepo)
    }
}
