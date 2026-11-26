package com.example.silapka.backend

import kotlinx.serialization.Serializable

// ===== Encje (model danych z Projekt_Modelu_Danych_Silapka.docx) =====

@Serializable
data class User(
    val id: Long,
    val email: String,
    val passwordHash: String,
    val weightKg: Double? = null,
    val heightCm: Int? = null,
    val createdAt: String
)

@Serializable
data class Exercise(
    val id: Long,
    val name: String,
    val muscleGroup: String,
    val equipment: String,
    val isCustom: Boolean
)

@Serializable
data class PlanDto(
    val id: Long,
    val ownerEmail: String,
    val name: String,
    val items: List<PlannedExerciseDto> = emptyList()
)

@Serializable
data class PlannedExerciseDto(
    val id: Long,
    val exerciseId: Long,
    val exerciseName: String,
    val sets: Int,
    val repRange: String,
    val suggestedWeightKg: Double? = null,
    val restSeconds: Int? = null,
    val position: Int
)

@Serializable
data class SessionDto(
    val id: Long,
    val ownerEmail: String,
    val planId: Long? = null,
    val startedAt: String,
    val durationSeconds: Int? = null,
    val totalTonnageKg: Double = 0.0,
    val sets: List<CompletedSetDto> = emptyList()
)

@Serializable
data class CompletedSetDto(
    val id: Long,
    val exerciseId: Long,
    val exerciseName: String,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val completed: Boolean
)

@Serializable
data class AiSuggestion(
    val id: Long,
    val ownerEmail: String,
    val sessionId: Long? = null,
    val content: String,
    val status: String = "Oczekująca"
)

// ===== DTO tras =====

@Serializable
data class RegisterRequest(val email: String, val password: String, val weightKg: Double? = null, val heightCm: Int? = null)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class LoginResponse(val token: String, val email: String)

@Serializable
data class ErrorResponse(val error: String)

@Serializable
data class ExerciseRequest(val name: String, val muscleGroup: String, val equipment: String)

@Serializable
data class PlanRequest(val name: String)

@Serializable
data class PlanItemRequest(
    val exerciseId: Long,
    val sets: Int,
    val repRange: String,
    val suggestedWeightKg: Double? = null,
    val restSeconds: Int? = null
)

@Serializable
data class SessionStartRequest(val planId: Long? = null)

@Serializable
data class SetRequest(
    val exerciseId: Long,
    val setNumber: Int = 1,
    val weightKg: Double,
    val reps: Int,
    val completed: Boolean = true
)

@Serializable
data class SessionFinishRequest(val durationSeconds: Int)
