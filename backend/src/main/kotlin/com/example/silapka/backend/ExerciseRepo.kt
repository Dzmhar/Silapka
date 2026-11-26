package com.example.silapka.backend

import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.like
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.lowerCase
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction

/** Baza ćwiczeń: wbudowany seed + ćwiczenia niestandardowe użytkownika. */
class ExerciseRepo {

    fun list(muscleGroup: String?, q: String?): List<Exercise> = transaction {
        Exercises.selectAll()
            .filter { row ->
                val mg = muscleGroup?.lowercase()
                val matchesGroup = mg == null || row[Exercises.muscleGroup].lowercase() == mg
                val matchesQ = q.isNullOrBlank() ||
                    row[Exercises.name].lowercase().contains(q.lowercase()) ||
                    row[Exercises.muscleGroup].lowercase().contains(q.lowercase())
                matchesGroup && matchesQ
            }
            .map { it.toExercise() }
    }

    fun get(id: Long): Exercise? = transaction {
        Exercises.select { Exercises.id eq id }.firstOrNull()?.toExercise()
    }

    fun addCustom(req: ExerciseRequest, ownerEmail: String): Exercise {
        require(req.name.isNotBlank()) { "name required" }
        val id = transaction {
            Exercises.insert {
                it[name] = req.name
                it[muscleGroup] = req.muscleGroup
                it[equipment] = req.equipment
                it[isCustom] = true
                it[Exercises.ownerEmail] = ownerEmail
            } get Exercises.id
        }
        return get(id.value)!!
    }

    private fun ResultRow.toExercise() = Exercise(
        id = this[Exercises.id].value,
        name = this[Exercises.name],
        muscleGroup = this[Exercises.muscleGroup],
        equipment = this[Exercises.equipment],
        isCustom = this[Exercises.isCustom]
    )
}

/** Popularne ćwiczenia na start (MVP: "baza popularnych ćwiczeń z podziałem na partie i sprzęt"). */
object ExerciseSeed {
    private val seed = listOf(
        // klatka
        Triple("Wyciskanie leżąc", "klatka", "sztanga"),
        Triple("Wyciskanie hantli na skosie", "klatka", "hantle"),
        Triple("Rozpietki na maszynie", "klatka", "maszyna"),
        Triple("Pompki na poręczach", "klatka", "masa ciała"),
        // plecy
        Triple("Martwy ciąg", "plecy", "sztanga"),
        Triple("Wiosłowanie sztangą", "plecy", "sztanga"),
        Triple("Ściąganie drążka wyciągu górnego", "plecy", "maszyna"),
        Triple("Podciąganie na drążku", "plecy", "masa ciała"),
        // nogi
        Triple("Przysiad ze sztangą", "nogi", "sztanga"),
        Triple("Przysiad bułgarski", "nogi", "hantle"),
        Triple("Wypychanie na suwnicy", "nogi", "maszyna"),
        Triple("Uginanie nóg leżąc", "nogi", "maszyna"),
        Triple("Wspięcia na palce stojąc", "nogi", "maszyna"),
        // barki
        Triple("Wyciskanie żołądkowe (OHP)", "barki", "sztanga"),
        Triple("Wznosy hantli bokiem", "barki", "hantle"),
        Triple("Face pull na wyciągu", "barki", "wyciąg"),
        // ramiona
        Triple("Uginanie ramion ze sztangą", "ramiona", "sztanga"),
        Triple("Wyciskanie francuskie", "ramiona", "sztanga"),
        Triple("Uginanie hantla z koncentracją", "ramiona", "hantle"),
        // brzuch
        Triple("Plank", "brzuch", "masa ciała")
    )

    fun seedIfEmpty() = transaction {
        if (Exercises.selectAll().count() == 0L) {
            seed.forEach { (name, group, equipment) ->
                Exercises.insert {
                    it[Exercises.name] = name
                    it[muscleGroup] = group
                    it[Exercises.equipment] = equipment
                    it[isCustom] = false
                    it[ownerEmail] = null
                }
            }
        }
    }
}
