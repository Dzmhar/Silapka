package com.example.silapka.backend

import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.innerJoin
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.time.Instant

/** Sesje treningowe (Live Workout) + wykonane serie + tonaż. */
class SessionRepo {

    fun start(email: String, planId: Long?): SessionDto {
        val id = transaction {
            WorkoutSessions.insert {
                it[ownerEmail] = email
                it[WorkoutSessions.planId] = planId
                it[startedAt] = Instant.now().toString()
                it[durationSeconds] = null
                it[totalTonnageKg] = 0.0
            } get WorkoutSessions.id
        }
        return SessionDto(id.value, email, planId, Instant.now().toString(), null, 0.0)
    }

    /** Autouzupełnianie z MVP: ostatnia zakończona seria danego ćwiczenia u tego użytkownika. */
    fun lastSetFor(email: String, exerciseId: Long): CompletedSetDto? = transaction {
        val sessionIds = WorkoutSessions.select { WorkoutSessions.ownerEmail eq email }
            .map { it[WorkoutSessions.id].value }
        if (sessionIds.isEmpty()) return@transaction null
        CompletedSets.innerJoin(Exercises,
            onColumn = { CompletedSets.exerciseId }, otherColumn = { Exercises.id })
            .select { (CompletedSets.exerciseId eq exerciseId) and (CompletedSets.sessionId inList sessionIds) }
            .orderBy(CompletedSets.id, SortOrder.DESC)
            .limit(1).firstOrNull()?.toSetDto()
    }

    fun addSet(sessionId: Long, email: String, req: SetRequest): CompletedSetDto? = transaction {
        val session = WorkoutSessions.select { (WorkoutSessions.id eq sessionId) and (WorkoutSessions.ownerEmail eq email) }
            .firstOrNull() ?: return@transaction null
        val id = CompletedSets.insert {
            it[CompletedSets.sessionId] = sessionId
            it[exerciseId] = req.exerciseId
            it[setNumber] = req.setNumber
            it[weightKg] = req.weightKg
            it[reps] = req.reps
            it[completed] = req.completed
        } get CompletedSets.id
        setDto(id.value)
    }

    fun deleteSet(setId: Long, email: String): Boolean = transaction {
        val set = CompletedSets.innerJoin(WorkoutSessions,
            onColumn = { CompletedSets.sessionId }, otherColumn = { WorkoutSessions.id })
            .select { (CompletedSets.id eq setId) and (WorkoutSessions.ownerEmail eq email) }
            .firstOrNull() ?: return@transaction false
        CompletedSets.deleteWhere { CompletedSets.id eq setId }
        true
    }

    /** Zakończenie sesji: zapis czasu trwania i przeliczenie tonażu (kg × powt. z ukończonych serii). */
    fun finish(sessionId: Long, email: String, durationSeconds: Int): SessionDto? = transaction {
        val session = WorkoutSessions.select { (WorkoutSessions.id eq sessionId) and (WorkoutSessions.ownerEmail eq email) }
            .firstOrNull() ?: return@transaction null
        val tonnage = CompletedSets.select { (CompletedSets.sessionId eq sessionId) and (CompletedSets.completed eq true) }
            .sumOf { it[CompletedSets.weightKg] * it[CompletedSets.reps] }
        WorkoutSessions.update({ WorkoutSessions.id eq sessionId }) {
            it[WorkoutSessions.durationSeconds] = durationSeconds
            it[totalTonnageKg] = tonnage
        }
        get(sessionId, email)
    }

    fun listFor(email: String): List<SessionDto> = transaction {
        WorkoutSessions.select { WorkoutSessions.ownerEmail eq email }
            .orderBy(WorkoutSessions.startedAt, SortOrder.DESC)
            .map { row ->
                val id = row[WorkoutSessions.id].value
                row.toSessionDto(setsOf(id))
            }
    }

    fun get(id: Long, email: String): SessionDto? = transaction {
        WorkoutSessions.select { (WorkoutSessions.id eq id) and (WorkoutSessions.ownerEmail eq email) }
            .firstOrNull()?.toSessionDto(setsOf(id))
    }

    private fun setsOf(sessionId: Long): List<CompletedSetDto> = transaction {
        CompletedSets.innerJoin(Exercises,
            onColumn = { CompletedSets.exerciseId }, otherColumn = { Exercises.id })
            .select { CompletedSets.sessionId eq sessionId }
            .orderBy(CompletedSets.setNumber, SortOrder.ASC)
            .map { it.toSetDto() }
    }

    private fun setDto(id: Long): CompletedSetDto? = transaction {
        CompletedSets.innerJoin(Exercises,
            onColumn = { CompletedSets.exerciseId }, otherColumn = { Exercises.id })
            .select { CompletedSets.id eq id }.firstOrNull()?.toSetDto()
    }

    private fun ResultRow.toSetDto() = CompletedSetDto(
        id = this[CompletedSets.id].value,
        exerciseId = this[CompletedSets.exerciseId].value,
        exerciseName = this[Exercises.name],
        setNumber = this[CompletedSets.setNumber],
        weightKg = this[CompletedSets.weightKg],
        reps = this[CompletedSets.reps],
        completed = this[CompletedSets.completed]
    )

    private fun ResultRow.toSessionDto(sets: List<CompletedSetDto>) = SessionDto(
        id = this[WorkoutSessions.id].value,
        ownerEmail = this[WorkoutSessions.ownerEmail],
        planId = this[WorkoutSessions.planId],
        startedAt = this[WorkoutSessions.startedAt],
        durationSeconds = this[WorkoutSessions.durationSeconds],
        totalTonnageKg = this[WorkoutSessions.totalTonnageKg],
        sets = sets
    )
}
