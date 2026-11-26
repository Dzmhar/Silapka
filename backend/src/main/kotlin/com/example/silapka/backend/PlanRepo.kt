package com.example.silapka.backend

import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.innerJoin
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update

/** Plany treningowe (szablony) i ich elementy. */
class PlanRepo {

    fun listFor(email: String): List<PlanDto> = transaction {
        WorkoutPlans.select { WorkoutPlans.ownerEmail eq email }
            .orderBy(WorkoutPlans.name, SortOrder.ASC)
            .map { it.toPlanSummary() }
    }

    fun get(id: Long, email: String): PlanDto? = transaction {
        val plan = WorkoutPlans.select { (WorkoutPlans.id eq id) and (WorkoutPlans.ownerEmail eq email) }
            .firstOrNull() ?: return@transaction null
        plan.toPlan(itemsOf(id))
    }

    fun create(name: String, email: String): PlanDto {
        require(name.isNotBlank()) { "name required" }
        val id = transaction {
            WorkoutPlans.insert {
                it[ownerEmail] = email
                it[WorkoutPlans.name] = name
            } get WorkoutPlans.id
        }
        return PlanDto(id.value, email, name)
    }

    fun rename(id: Long, email: String, name: String): Boolean = transaction {
        WorkoutPlans.update({ (WorkoutPlans.id eq id) and (WorkoutPlans.ownerEmail eq email) }) {
            it[WorkoutPlans.name] = name
        }
    } > 0

    fun delete(id: Long, email: String): Boolean = transaction {
        val plan = WorkoutPlans.select { (WorkoutPlans.id eq id) and (WorkoutPlans.ownerEmail eq email) }.firstOrNull()
            ?: return@transaction false
        PlannedExercises.deleteWhere { PlannedExercises.planId eq id }
        WorkoutPlans.deleteWhere { WorkoutPlans.id eq id }
        true
    }

    fun addItem(planId: Long, email: String, req: PlanItemRequest): PlannedExerciseDto? = transaction {
        val plan = WorkoutPlans.select { (WorkoutPlans.id eq planId) and (WorkoutPlans.ownerEmail eq email) }.firstOrNull()
            ?: return@transaction null
        val position = (PlannedExercises.select { PlannedExercises.planId eq planId }.maxOfOrNull { it[PlannedExercises.position] } ?: -1) + 1
        val id = PlannedExercises.insert {
            it[PlannedExercises.planId] = planId
            it[exerciseId] = req.exerciseId
            it[sets] = req.sets
            it[repRange] = req.repRange
            it[suggestedWeightKg] = req.suggestedWeightKg
            it[restSeconds] = req.restSeconds
            it[PlannedExercises.position] = position
        } get PlannedExercises.id
        itemDto(id.value)
    }

    fun deleteItem(itemId: Long, email: String): Boolean = transaction {
        val item = PlannedExercises.innerJoin(WorkoutPlans,
            onColumn = { PlannedExercises.planId }, otherColumn = { WorkoutPlans.id })
            .select { (PlannedExercises.id eq itemId) and (WorkoutPlans.ownerEmail eq email) }
            .firstOrNull() ?: return@transaction false
        PlannedExercises.deleteWhere { PlannedExercises.id eq itemId }
        true
    }

    private fun itemsOf(planId: Long): List<PlannedExerciseDto> = transaction {
        PlannedExercises.innerJoin(Exercises,
            onColumn = { PlannedExercises.exerciseId }, otherColumn = { Exercises.id })
            .select { PlannedExercises.planId eq planId }
            .orderBy(PlannedExercises.position, SortOrder.ASC)
            .map { it.toItemDto() }
    }

    private fun itemDto(id: Long): PlannedExerciseDto? = transaction {
        PlannedExercises.innerJoin(Exercises,
            onColumn = { PlannedExercises.exerciseId }, otherColumn = { Exercises.id })
            .select { PlannedExercises.id eq id }.firstOrNull()?.toItemDto()
    }

    private fun ResultRow.toItemDto() = PlannedExerciseDto(
        id = this[PlannedExercises.id].value,
        exerciseId = this[PlannedExercises.exerciseId].value,
        exerciseName = this[Exercises.name],
        sets = this[PlannedExercises.sets],
        repRange = this[PlannedExercises.repRange],
        suggestedWeightKg = this[PlannedExercises.suggestedWeightKg],
        restSeconds = this[PlannedExercises.restSeconds],
        position = this[PlannedExercises.position]
    )

    private fun ResultRow.toPlanSummary() =
        PlanDto(this[WorkoutPlans.id].value, this[WorkoutPlans.ownerEmail], this[WorkoutPlans.name])

    private fun ResultRow.toPlan(items: List<PlannedExerciseDto>) =
        PlanDto(this[WorkoutPlans.id].value, this[WorkoutPlans.ownerEmail], this[WorkoutPlans.name], items)
}
