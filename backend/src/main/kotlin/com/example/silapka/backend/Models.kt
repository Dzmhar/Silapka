package com.example.silapka.backend

import kotlinx.serialization.Serializable

@Serializable
data class User(
    val id: Long,
    val email: String,
    val passwordHash: String,
    val createdAt: String
)

@Serializable
data class RegisterRequest(val email: String, val password: String)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class LoginResponse(val token: String, val email: String)

@Serializable
data class ErrorResponse(val error: String)
