package com.hogargo.kmp.household.data

import com.hogargo.kmp.l10n.L10n

/**
 * Rol de la persona dentro del hogar. Se guarda en Member.role con su [key]
 * ('' = sin definir, para integrantes creados antes de existir los roles).
 */
enum class MemberRole(val key: String, val emoji: String) {
    MOM("mama", "👩"),
    DAD("papa", "👨"),
    GRANDPARENT("abuelo", "👵"),
    ROOMIE("roomie", "🧑"),
    CHILD("hijo", "🧒");

    val label: String
        get() = when (this) {
            MOM -> L10n.tr("Mamá", "Mom")
            DAD -> L10n.tr("Papá", "Dad")
            GRANDPARENT -> L10n.tr("Abuelo/a", "Grandparent")
            ROOMIE -> L10n.tr("Roomie", "Roommate")
            CHILD -> L10n.tr("Hijo/a", "Child")
        }

    companion object {
        fun fromKey(key: String): MemberRole? = entries.firstOrNull { it.key == key }
    }
}

/** Edad: se pide en años y se guarda como año de nacimiento (Member.birthYear, 0 = sin definir). */
object MemberAge {
    const val MIN = 1
    const val MAX = 110

    fun isValid(age: Int): Boolean = age in MIN..MAX

    fun toBirthYear(age: Int, currentYear: Int): Long = (currentYear - age).toLong()

    /** null si no se ha definido. */
    fun fromBirthYear(birthYear: Long, currentYear: Int): Int? =
        if (birthYear <= 0L) null else (currentYear - birthYear.toInt()).coerceAtLeast(0)
}
