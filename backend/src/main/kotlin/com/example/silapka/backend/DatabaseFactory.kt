package com.example.silapka.backend

import org.jetbrains.exposed.dao.id.LongIdTable
import org.jetbrains.exposed.sql.Column
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.transactions.transaction

// ===== Tabele (1:1 z modelem danych z docx) =====

object Users : LongIdTable("users") {
    val email: Column<String> = varchar("email", 255).uniqueIndex()
    val passwordHash = varchar("password_hash", 128)
    val weightKg = double("weight_kg").nullable()
    val heightCm = integer("height_cm").nullable()
    val createdAt = varchar("created_at", 40)
}

object Exercises : LongIdTable("exercises") {
    val name = varchar("name", 255)
    val muscleGroup = varchar("muscle_group", 64)
    val equipment = varchar("equipment", 64)
    val isCustom = bool("is_custom").default(false)
    val ownerEmail = varchar("owner_email", 255).nullable() // null = baza wbudowana
}

object Tokens : Table("tokens") {
    val token = varchar("token", 64)
    val email = varchar("email", 255)
    override val primaryKey = PrimaryKey(token)
}

object WorkoutPlans : LongIdTable("workout_plans") {
    val ownerEmail = varchar("owner_email", 255)
    val name = varchar("name", 255)
}

object PlannedExercises : LongIdTable("planned_exercises") {
    val planId = reference("plan_id", WorkoutPlans)
    val exerciseId = reference("exercise_id", Exercises)
    val sets = integer("sets")
    val repRange = varchar("rep_range", 32)
    val suggestedWeightKg = double("suggested_weight_kg").nullable()
    val restSeconds = integer("rest_seconds").nullable()
    val position = integer("position").default(0)
}

object WorkoutSessions : LongIdTable("workout_sessions") {
    val ownerEmail = varchar("owner_email", 255)
    val planId = long("plan_id").nullable()
    val startedAt = varchar("started_at", 40)
    val durationSeconds = integer("duration_seconds").nullable()
    val totalTonnageKg = double("total_tonnage_kg").default(0.0)
}

object CompletedSets : LongIdTable("completed_sets") {
    val sessionId = reference("session_id", WorkoutSessions)
    val exerciseId = reference("exercise_id", Exercises)
    val setNumber = integer("set_number")
    val weightKg = double("weight_kg")
    val reps = integer("reps")
    val completed = bool("completed").default(false)
}

object AiSuggestions : LongIdTable("ai_suggestions") {
    val ownerEmail = varchar("owner_email", 255)
    val sessionId = long("session_id").nullable()
    val content = text("content")
    val status = varchar("status", 32).default("Oczekująca")
}

/** Inicjalizuje SQLite (plik na dysku) i tworzy tabele. */
object DatabaseFactory {
    fun init() {
        val path = System.getenv("SILAPKA_DB") ?: "silapka.db"
        Database.connect("jdbc:sqlite:$path", driver = "org.sqlite.JDBC")
        transaction {
            SchemaUtils.create(
                Users, Exercises, Tokens, WorkoutPlans,
                PlannedExercises, WorkoutSessions, CompletedSets, AiSuggestions
            )
        }
        ExerciseSeed.seedIfEmpty()
    }
}
