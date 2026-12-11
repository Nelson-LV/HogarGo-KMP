package com.hogargo.kmp.l10n

import com.hogargo.kmp.household.data.MemberRole
import com.hogargo.kmp.tasks.assignment.BalanceStatus
import com.hogargo.kmp.tasks.assignment.Ineligibility
import com.hogargo.kmp.tasks.assignment.TaskAssignment

// Textos de roles, edad y equilibrio de tareas (ES/EN). En ingles el proyecto usa "home", nunca "household".

val L10n.roleLabel get() = tr("Tu rol en el hogar", "Your role at home")
val L10n.roleOfMember get() = tr("Rol en el hogar", "Role at home")
val L10n.roleHelp
    get() = tr(
        "Con tu rol y tu edad repartimos las tareas de forma justa.",
        "We use your role and age to share the chores fairly.",
    )
val L10n.ageLabel get() = tr("Edad", "Age")
val L10n.agePlaceholder get() = tr("Ej. 34", "E.g. 34")
fun L10n.ageYears(age: Int) = tr("$age años", "$age years old")
val L10n.roleAndAge get() = tr("Rol y edad", "Role and age")
val L10n.roleAndAgeMissing get() = tr("Sin rol ni edad · toca para definirlos", "No role or age · tap to set them")
val L10n.profileSaved get() = tr("Rol y edad guardados", "Role and age saved")
fun L10n.editRoleTitle(name: String) = tr("Rol y edad de $name", "$name's role and age")

fun L10n.memberRoleLine(role: MemberRole?, age: Int?): String = when {
    role != null && age != null -> "${role.emoji} ${role.label} · ${ageYears(age)}"
    role != null -> "${role.emoji} ${role.label}"
    age != null -> ageYears(age)
    else -> tr("Sin rol ni edad", "No role or age")
}

// Equilibrio
val L10n.balanceTitle get() = tr("Equilibrio del hogar", "Home balance")
fun L10n.balanceSubtitle(total: Int) = tr(
    "$total tarea(s) pendientes o de los últimos ${TaskAssignment.WINDOW_DAYS} días",
    "$total chore(s) pending or from the last ${TaskAssignment.WINDOW_DAYS} days",
)
fun L10n.balanceScore(score: Int) = tr("$score % equilibrado", "$score% balanced")
fun L10n.balanceShare(assigned: Int, actual: Int, ideal: Int) = tr(
    "$assigned tarea(s) · $actual % (le toca $ideal %)",
    "$assigned chore(s) · $actual% (fair share $ideal%)",
)
val L10n.balanceNoTasksYet get() = tr("Aún no hay tareas asignadas.", "No chores assigned yet.")
val L10n.balanceHowTitle get() = tr("¿Cómo se reparte?", "How is it shared?")
val L10n.balanceHowBody
    get() = tr(
        "Mamá, papá y roomies adultos reciben la misma parte. Los hijos reciben menos según su edad, y los abuelos una parte menor. Menores de ${TaskAssignment.MIN_AGE_FOR_TASKS} años no reciben tareas. Cocina pide 12 años, jardín 8 y limpieza 6.",
        "Mom, dad and adult roommates get the same share. Children get less depending on their age, and grandparents a smaller share. Kids under ${TaskAssignment.MIN_AGE_FOR_TASKS} get no chores. Cooking needs age 12, garden 8 and cleaning 6.",
    )
val L10n.completeProfilesHint
    get() = tr(
        "Algunos integrantes no tienen rol o edad: se cuentan como adultos. Defínelos en el Perfil.",
        "Some members have no role or age, so they count as adults. Set them in the Profile.",
    )

val BalanceStatus.label: String
    get() = when (this) {
        BalanceStatus.BALANCED -> L10n.tr("Equilibrado", "Balanced")
        BalanceStatus.OVERLOADED -> L10n.tr("Con más carga", "Overloaded")
        BalanceStatus.UNDERLOADED -> L10n.tr("Puede asumir más", "Can take more")
    }

// Nueva tarea
fun L10n.suggestedAssignee(name: String) = tr("✨ Le toca a $name para mantener el equilibrio", "✨ It's $name's turn to keep things balanced")
val L10n.noEligibleMember
    get() = tr(
        "Nadie del hogar tiene la edad para esta categoría. Asígnala a otra persona.",
        "Nobody at home is old enough for this category. Assign it to someone else.",
    )

val Ineligibility.message: String
    get() = when (this) {
        Ineligibility.TooYoungForTasks -> L10n.tr(
            "Menor de ${TaskAssignment.MIN_AGE_FOR_TASKS} años: no recibe tareas",
            "Under ${TaskAssignment.MIN_AGE_FOR_TASKS}: gets no chores",
        )
        is Ineligibility.TooYoungForCategory -> L10n.tr("Necesita $minAge años o más", "Needs to be $minAge or older")
        Ineligibility.TooHeavyForAge -> L10n.tr("No recomendado por su edad", "Not recommended for their age")
    }
