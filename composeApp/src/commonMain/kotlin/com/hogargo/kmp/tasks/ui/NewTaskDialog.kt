package com.hogargo.kmp.tasks.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hogargo.kmp.core.todayLocal
import com.hogargo.kmp.db.Member
import com.hogargo.kmp.household.ui.HogarGoColors
import com.hogargo.kmp.l10n.L10n
import com.hogargo.kmp.l10n.balanceShare
import com.hogargo.kmp.l10n.message
import com.hogargo.kmp.l10n.noEligibleMember
import com.hogargo.kmp.l10n.suggestedAssignee
import com.hogargo.kmp.tasks.assignment.HouseholdBalance
import com.hogargo.kmp.tasks.assignment.TaskAssignment
import com.hogargo.kmp.ui.common.HogarDateField

val CATEGORIES = listOf("Cocina", "Jardín", "Limpieza", "General")

@Composable
fun NewTaskDialog(
    balance: HouseholdBalance,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        category: String,
        assignedMemberId: String,
        assignedMemberName: String,
        assignedToOther: Boolean,
        coinReward: Int,
        dueDate: String,
        dueTime: String,
    ) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(CATEGORIES.first()) }
    // null = usar la sugerencia del reparto equilibrado
    var manualMember by remember { mutableStateOf<Member?>(null) }
    var assignToOther by remember { mutableStateOf(false) }
    var otherAssigneeName by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(todayLocal()) }
    var dueTime by remember { mutableStateOf("18:00") }
    var coinReward by remember { mutableStateOf(10) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var memberExpanded by remember { mutableStateOf(false) }

    val suggested = TaskAssignment.suggest(selectedCategory, balance)
    val manualShare = balance.shares.firstOrNull { it.member.id == manualMember?.id }
        ?.takeIf { TaskAssignment.ineligibility(selectedCategory, it) == null }
    val selectedShare = manualShare ?: suggested
    val selectedMember = selectedShare?.member
    val canSave = title.isNotBlank() && (assignToOther || selectedMember != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Proponer nueva tarea", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título de la tarea") },
                    placeholder = { Text("Ej: Lavar los platos") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Selector de categoría
                Column {
                    Text("Categoría", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = selectedCategory,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { categoryExpanded = true },
                        trailingIcon = {
                            Text("▼", modifier = Modifier.clickable { categoryExpanded = true })
                        },
                    )
                    DropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false },
                    ) {
                        CATEGORIES.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    selectedCategory = cat
                                    categoryExpanded = false
                                },
                            )
                        }
                    }
                }

                // Asignado a
                Column {
                    Text("Responsable", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = !assignToOther,
                            onClick = { assignToOther = false },
                            label = { Text("Integrante") },
                        )
                        FilterChip(
                            selected = assignToOther,
                            onClick = { assignToOther = true },
                            label = { Text("Otra persona") },
                        )
                    }

                    if (!assignToOther) {
                        Spacer(Modifier.height(4.dp))
                        OutlinedTextField(
                            value = selectedShare?.let { "${it.role?.emoji ?: "🧑"} ${it.member.name}" } ?: "Sin asignar",
                            onValueChange = {},
                            readOnly = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { memberExpanded = true },
                            trailingIcon = {
                                Text("▼", modifier = Modifier.clickable { memberExpanded = true })
                            },
                        )
                        DropdownMenu(
                            expanded = memberExpanded,
                            onDismissRequest = { memberExpanded = false },
                        ) {
                            balance.shares.forEach { share ->
                                val blocked = TaskAssignment.ineligibility(selectedCategory, share)
                                DropdownMenuItem(
                                    enabled = blocked == null,
                                    text = {
                                        Column {
                                            Text("${share.role?.emoji ?: "🧑"} ${share.member.name}")
                                            Text(
                                                blocked?.message
                                                    ?: L10n.balanceShare(share.assigned, share.actualPercent, share.idealPercent),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (blocked != null) HogarGoColors.alertRed else HogarGoColors.secondaryText,
                                            )
                                        }
                                    },
                                    onClick = {
                                        manualMember = share.member
                                        memberExpanded = false
                                    },
                                )
                            }
                        }
                        when {
                            selectedShare == null -> Text(
                                L10n.noEligibleMember,
                                style = MaterialTheme.typography.bodySmall,
                                color = HogarGoColors.alertRed,
                            )
                            selectedShare.member.id == suggested?.member?.id -> Text(
                                L10n.suggestedAssignee(selectedShare.member.name),
                                style = MaterialTheme.typography.bodySmall,
                                color = HogarGoColors.accentText,
                            )
                        }
                    } else {
                        Spacer(Modifier.height(4.dp))
                        OutlinedTextField(
                            value = otherAssigneeName,
                            onValueChange = { otherAssigneeName = it },
                            label = { Text("Nombre del responsable") },
                            placeholder = { Text("Ej: Visita / Primo") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                HogarDateField(L10n.tr("Fecha límite", "Due date"), dueDate) { dueDate = it }

                // Horario y recompensa
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = dueTime,
                        onValueChange = { dueTime = it },
                        label = { Text("Hora") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )

                    OutlinedTextField(
                        value = coinReward.toString(),
                        onValueChange = { input -> input.toIntOrNull()?.let { coinReward = it } },
                        label = { Text("Monedas 🪙") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (canSave) {
                        val assigneeId = if (assignToOther) "" else selectedMember?.id.orEmpty()
                        val assigneeName = if (assignToOther) otherAssigneeName.ifBlank { "Otra persona" } else selectedMember?.name.orEmpty()
                        onConfirm(
                            title.trim(),
                            selectedCategory,
                            assigneeId,
                            assigneeName,
                            assignToOther,
                            coinReward,
                            dueDate.toString(),
                            dueTime.ifBlank { "18:00" },
                        )
                    }
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = HogarGoColors.brandOrangeDeep, contentColor = Color.White),
            ) {
                Text("Guardar Tarea")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    )
}
