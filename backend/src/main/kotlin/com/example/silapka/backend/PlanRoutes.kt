package com.example.silapka.backend

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put

/** Plany: CRUD szablonów + elementy planu (kreator z MVP). */
fun Route.planRoutes(repo: PlanRepo, userRepo: UserRepository) {

    get("/api/plans") {
        val email = call.authEmail(userRepo)
            ?: return@get call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        call.respond(repo.listFor(email))
    }

    get("/api/plans/{id}") {
        val email = call.authEmail(userRepo)
            ?: return@get call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        val id = call.parameters["id"]?.toLongOrNull()
        val plan = id?.let { repo.get(it, email) }
        if (plan == null) call.respond(HttpStatusCode.NotFound, ErrorResponse("no plan"))
        else call.respond(plan)
    }

    post("/api/plans") {
        val email = call.authEmail(userRepo)
            ?: return@post call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        val req = call.receive<PlanRequest>()
        val created = runCatching { repo.create(req.name, email) }
        created.fold(
            onSuccess = { call.respond(HttpStatusCode.Created, it) },
            onFailure = { call.respond(HttpStatusCode.BadRequest, ErrorResponse(it.message ?: "bad request")) }
        )
    }

    put("/api/plans/{id}") {
        val email = call.authEmail(userRepo)
            ?: return@put call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        val id = call.parameters["id"]?.toLongOrNull()
        val req = call.receive<PlanRequest>()
        val ok = id != null && repo.rename(id, email, req.name)
        if (!ok) call.respond(HttpStatusCode.NotFound, ErrorResponse("no plan"))
        else call.respond(mapOf("status" to "renamed"))
    }

    delete("/api/plans/{id}") {
        val email = call.authEmail(userRepo)
            ?: return@delete call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        val id = call.parameters["id"]?.toLongOrNull()
        val ok = id != null && repo.delete(id, email)
        if (!ok) call.respond(HttpStatusCode.NotFound, ErrorResponse("no plan"))
        else call.respond(mapOf("status" to "deleted"))
    }

    post("/api/plans/{id}/items") {
        val email = call.authEmail(userRepo)
            ?: return@post call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        val id = call.parameters["id"]?.toLongOrNull()
        val req = call.receive<PlanItemRequest>()
        val item = id?.let { repo.addItem(it, email, req) }
        if (item == null) call.respond(HttpStatusCode.NotFound, ErrorResponse("no plan"))
        else call.respond(HttpStatusCode.Created, item)
    }

    delete("/api/plans/items/{itemId}") {
        val email = call.authEmail(userRepo)
            ?: return@delete call.respond(HttpStatusCode.Unauthorized, ErrorResponse("no session"))
        val itemId = call.parameters["itemId"]?.toLongOrNull()
        val ok = itemId != null && repo.deleteItem(itemId, email)
        if (!ok) call.respond(HttpStatusCode.NotFound, ErrorResponse("no item"))
        else call.respond(mapOf("status" to "deleted"))
    }
}
