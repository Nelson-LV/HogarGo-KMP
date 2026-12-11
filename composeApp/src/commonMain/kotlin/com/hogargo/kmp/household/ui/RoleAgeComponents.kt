package com.hogargo.kmp.household.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hogargo.kmp.household.data.HogarError
import com.hogargo.kmp.household.data.MemberAge
import com.hogargo.kmp.household.data.MemberRole
import com.hogargo.kmp.l10n.L10n
import com.hogargo.kmp.l10n.ageLabel
import com.hogargo.kmp.l10n.agePlaceholder
import com.hogargo.kmp.l10n.editRoleTitle
import com.hogargo.kmp.l10n.roleHelp
import com.hogargo.kmp.l10n.roleLabel
import com.hogargo.kmp.l10n.roleOfMember

/** Edad escrita en el formulario: null si esta vacia o no es un numero. */
fun parseAge(text: String): Int? = text.trim().toIntOrNull()

/** Error en vivo de la edad (null si esta vacia o es valida). */
fun liveAgeError(text: String): String? {
    if (text.isBlank()) return null
    val age = parseAge(text)
    return if (age == null || !MemberAge.isValid(age)) HogarError.INVALID_AGE.message else null
}

/** true si hay rol y una edad valida. */
fun roleAndAgeReady(role: MemberRole?, ageText: String): Boolean =
    role != null && parseAge(ageText)?.let(MemberAge::isValid) == true

/** Rol (chips) y edad, usados al crear o unirse a un hogar y al editarlos desde el perfil. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoleAgeFields(
    role: MemberRole?,
    onRole: (MemberRole) -> Unit,
    ageText: String,
    onAge: (String) -> Unit,
    title: String = L10n.roleLabel,
    help: String? = L10n.roleHelp,
    error: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = HogarGoColors.primaryText)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MemberRole.entries.forEach { option ->
                FilterChip(
                    selected = option == role,
                    onClick = { onRole(option) },
                    label = { Text("${option.emoji} ${option.label}") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = HogarGoColors.brandOrangeContainer,
                        selectedLabelColor = HogarGoColors.accentText,
                    ),
                )
            }
        }
        if (help != null) Text(help, fontSize = 12.sp, color = HogarGoColors.secondaryText)
        HogarTextField(
            L10n.ageLabel,
            ageText,
            { input -> onAge(input.filter(Char::isDigit).take(3)) },
            L10n.agePlaceholder,
            kind = HogarFieldKind.NUMBER,
            error = liveAgeError(ageText) ?: error,
        )
    }
}

/** Dialogo para cambiar el rol y la edad de un integrante. [onSave] devuelve el error, o null si se guardo. */
@Composable
fun RoleAgeDialog(
    memberName: String,
    initialRole: MemberRole?,
    initialAge: Int?,
    onDismiss: () -> Unit,
    onSave: (MemberRole, Int) -> HogarError?,
) {
    var role by remember { mutableStateOf(initialRole) }
    var ageText by remember { mutableStateOf(initialAge?.toString().orEmpty()) }
    var error by remember { mutableStateOf<HogarError?>(null) }
    val canSave = roleAndAgeReady(role, ageText)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(L10n.editRoleTitle(memberName)) },
        text = {
            RoleAgeFields(
                role = role,
                onRole = { role = it; error = null },
                ageText = ageText,
                onAge = { ageText = it; error = null },
                title = L10n.roleOfMember,
                help = null,
                error = error?.message,
            )
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val chosen = role ?: return@TextButton
                    val age = parseAge(ageText) ?: return@TextButton
                    error = onSave(chosen, age)
                    if (error == null) onDismiss()
                },
            ) { Text(L10n.save, color = if (canSave) HogarGoColors.accentText else HogarGoColors.secondaryText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L10n.cancel) } },
    )
}
