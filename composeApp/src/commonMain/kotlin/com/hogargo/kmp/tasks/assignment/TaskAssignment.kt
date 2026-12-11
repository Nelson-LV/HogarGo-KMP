package com.hogargo.kmp.tasks.assignment

import com.hogargo.kmp.db.Member
import com.hogargo.kmp.db.Task
import com.hogargo.kmp.household.data.MemberAge
import com.hogargo.kmp.household.data.MemberRole
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlin.math.abs
import kotlin.math.roundToInt

/** Por qué una persona no debería recibir una tarea de cierta categoría. */
sealed interface Ineligibility {
    /** Menor de [TaskAssignment.MIN_AGE_FOR_TASKS] años: no recibe tareas. */
    data object TooYoungForTasks : Ineligibility

    /** No tiene la edad mínima de la categoría. */
    data class TooYoungForCategory(val minAge: Int) : Ineligibility

    /** Abuelos de [TaskAssignment.GRANDPARENT_NO_GARDEN_AGE] años o más: sin trabajo de jardín. */
    data object TooHeavyForAge : Ineligibility
}

enum class BalanceStatus { BALANCED, OVERLOADED, UNDERLOADED }

/**
 * Lo que le toca a cada integrante.
 * - [weight]: capacidad según rol y edad (1.0 = adulto).
 * - [idealShare]: parte justa del total (weight / suma de weights), de 0 a 1.
 * - [actualShare]: parte real de las tareas asignadas, de 0 a 1.
 */
data class MemberShare(
    val member: Member,
    val role: MemberRole?,
    val age: Int?,
    val weight: Double,
    val assigned: Int,
    val idealShare: Double,
    val actualShare: Double,
    val status: BalanceStatus,
) {
    val idealPercent: Int get() = (idealShare * 100).roundToInt()
    val actualPercent: Int get() = (actualShare * 100).roundToInt()
    val missingProfile: Boolean get() = role == null || age == null
}

/** [score]: índice de equilibrio de 0 a 100 (100 = cada quien tiene exactamente su parte justa). */
data class HouseholdBalance(
    val shares: List<MemberShare>,
    val totalAssigned: Int,
    val score: Int,
) {
    companion object {
        val EMPTY = HouseholdBalance(emptyList(), 0, 100)
    }
}

/**
 * Reparto equilibrado de tareas según el rol y la edad de cada integrante.
 *
 * Mamá, papá y roomies adultos pesan lo mismo: el reparto no depende de quién es mamá o papá.
 * Hijos y abuelos reciben una parte menor según la edad, y algunas categorías piden una edad mínima.
 */
object TaskAssignment {
    /** Solo cuentan las tareas pendientes y las de los últimos días (el pasado lejano no pesa). */
    const val WINDOW_DAYS = 30

    /** Diferencia (en puntos porcentuales) a partir de la cual alguien tiene de más o de menos. */
    const val TOLERANCE_POINTS = 10

    const val MIN_AGE_FOR_TASKS = 4
    const val GRANDPARENT_NO_GARDEN_AGE = 80

    /** Edad mínima por categoría (las categorías se guardan en español). */
    private val minAgeByCategory = mapOf(
        "General" to MIN_AGE_FOR_TASKS,
        "Limpieza" to 6,
        "Jardín" to 8,
        "Cocina" to 12,
    )

    fun minAge(category: String): Int = minAgeByCategory[category] ?: MIN_AGE_FOR_TASKS

    /** Capacidad de 0 a 1. Sin rol o sin edad se asume adulto, para no castigar a quien no ha llenado su perfil. */
    fun weight(role: MemberRole?, age: Int?): Double {
        if (age != null && age < MIN_AGE_FOR_TASKS) return 0.0
        return when (role) {
            MemberRole.GRANDPARENT -> if (age != null && age >= 75) 0.4 else 0.6
            MemberRole.CHILD -> when {
                age == null -> 0.75
                age < 8 -> 0.25
                age < 12 -> 0.5
                age < 18 -> 0.75
                else -> 1.0
            }
            MemberRole.MOM, MemberRole.DAD, MemberRole.ROOMIE, null -> when {
                age == null -> 1.0
                age < 8 -> 0.25
                age < 12 -> 0.5
                age < 16 -> 0.75
                else -> 1.0
            }
        }
    }

    /** null = puede hacer tareas de esta categoría. Sin edad no se restringe. */
    fun ineligibility(category: String, role: MemberRole?, age: Int?): Ineligibility? {
        if (age == null) return null
        if (age < MIN_AGE_FOR_TASKS) return Ineligibility.TooYoungForTasks
        val min = minAge(category)
        if (age < min) return Ineligibility.TooYoungForCategory(min)
        if (role == MemberRole.GRANDPARENT && age >= GRANDPARENT_NO_GARDEN_AGE && category == "Jardín") {
            return Ineligibility.TooHeavyForAge
        }
        return null
    }

    fun ineligibility(category: String, share: MemberShare): Ineligibility? =
        ineligibility(category, share.role, share.age)

    /** Tareas que cuentan para el equilibrio: de integrantes (no "otra persona"), pendientes o recientes. */
    fun countsForBalance(task: Task, today: LocalDate): Boolean {
        if (task.assignedToOther || task.assignedMemberId.isEmpty()) return false
        if (!task.isCompleted) return true
        val due = runCatching { LocalDate.parse(task.dueDate) }.getOrNull() ?: return true
        return due >= today.minus(DatePeriod(days = WINDOW_DAYS))
    }

    fun balance(members: List<Member>, tasks: List<Task>, today: LocalDate): HouseholdBalance {
        val approved = members.filter { it.isApproved }
        if (approved.isEmpty()) return HouseholdBalance.EMPTY

        val ids = approved.map { it.id }.toSet()
        val counts = tasks
            .filter { it.assignedMemberId in ids && countsForBalance(it, today) }
            .groupingBy { it.assignedMemberId }
            .eachCount()
        val total = counts.values.sum()

        val profiles = approved.map { member ->
            val role = MemberRole.fromKey(member.role)
            val age = MemberAge.fromBirthYear(member.birthYear, today.year)
            Triple(member, role, age)
        }
        val weights = profiles.map { (_, role, age) -> weight(role, age) }
        val weightSum = weights.sum()

        val shares = profiles.mapIndexed { i, (member, role, age) ->
            val assigned = counts[member.id] ?: 0
            val ideal = if (weightSum > 0) weights[i] / weightSum else 0.0
            val actual = if (total > 0) assigned.toDouble() / total else 0.0
            val diffPoints = (actual - ideal) * 100
            val status = when {
                total == 0 -> BalanceStatus.BALANCED
                diffPoints > TOLERANCE_POINTS -> BalanceStatus.OVERLOADED
                diffPoints < -TOLERANCE_POINTS -> BalanceStatus.UNDERLOADED
                else -> BalanceStatus.BALANCED
            }
            MemberShare(member, role, age, weights[i], assigned, ideal, actual, status)
        }

        val score = if (total == 0) 100 else {
            val distance = shares.sumOf { abs(it.actualShare - it.idealShare) } / 2
            (100 - distance * 100).roundToInt().coerceIn(0, 100)
        }
        return HouseholdBalance(shares, total, score)
    }

    /**
     * A quién le toca la siguiente tarea de [category]: entre quienes pueden hacerla,
     * quien queda más por debajo de su parte justa al recibirla.
     * Empates: menos tareas, luego quien lleva más tiempo en el hogar.
     */
    fun suggest(category: String, balance: HouseholdBalance): MemberShare? =
        balance.shares
            .filter { it.weight > 0 && ineligibility(category, it) == null }
            .minWithOrNull(
                compareBy<MemberShare> { (it.assigned + 1) / it.weight }
                    .thenBy { it.assigned }
                    .thenBy { it.member.createdAt },
            )
}
