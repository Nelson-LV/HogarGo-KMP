package com.hogargo.kmp.tasks.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hogargo.kmp.household.ui.HogarGoColors
import com.hogargo.kmp.l10n.L10n
import com.hogargo.kmp.l10n.balanceHowBody
import com.hogargo.kmp.l10n.balanceHowTitle
import com.hogargo.kmp.l10n.balanceNoTasksYet
import com.hogargo.kmp.l10n.balanceScore
import com.hogargo.kmp.l10n.balanceShare
import com.hogargo.kmp.l10n.balanceSubtitle
import com.hogargo.kmp.l10n.balanceTitle
import com.hogargo.kmp.l10n.completeProfilesHint
import com.hogargo.kmp.l10n.label
import com.hogargo.kmp.l10n.memberRoleLine
import com.hogargo.kmp.l10n.message
import com.hogargo.kmp.tasks.assignment.BalanceStatus
import com.hogargo.kmp.tasks.assignment.HouseholdBalance
import com.hogargo.kmp.tasks.assignment.Ineligibility
import com.hogargo.kmp.tasks.assignment.MemberShare

/** Tarjeta plegable: cuánto lleva cada integrante frente a la parte que le toca por rol y edad. */
@Composable
fun BalanceCard(balance: HouseholdBalance) {
    if (balance.shares.isEmpty()) return
    var expanded by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(HogarGoColors.surface)
            .clickable { expanded = !expanded }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("⚖️", style = MaterialTheme.typography.titleLarge)
            Column(Modifier.weight(1f)) {
                Text(
                    L10n.balanceTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = HogarGoColors.primaryText,
                )
                Text(
                    if (balance.totalAssigned == 0) L10n.balanceNoTasksYet else L10n.balanceSubtitle(balance.totalAssigned),
                    style = MaterialTheme.typography.bodySmall,
                    color = HogarGoColors.secondaryText,
                )
            }
            Text(
                L10n.balanceScore(balance.score),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = scoreColor(balance.score),
            )
            Text(if (expanded) "▲" else "▼", color = HogarGoColors.secondaryText)
        }

        if (expanded) {
            // Con altura maxima para que la lista de tareas y el boton de nueva tarea sigan a la vista.
            Column(
                modifier = Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                balance.shares.forEach { ShareRow(it) }
                if (balance.shares.any { it.missingProfile }) {
                    Text(L10n.completeProfilesHint, style = MaterialTheme.typography.bodySmall, color = HogarGoColors.alertRed)
                }
                Text(
                    L10n.balanceHowTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = HogarGoColors.primaryText,
                )
                Text(L10n.balanceHowBody, style = MaterialTheme.typography.bodySmall, color = HogarGoColors.secondaryText)
            }
        }
    }
}

@Composable
private fun ShareRow(share: MemberShare) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    share.member.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = HogarGoColors.primaryText,
                )
                Text(
                    L10n.memberRoleLine(share.role, share.age),
                    style = MaterialTheme.typography.bodySmall,
                    color = HogarGoColors.secondaryText,
                )
            }
            if (share.weight > 0) {
                Text(
                    share.status.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = statusColor(share.status),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(statusColor(share.status).copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        if (share.weight == 0.0) {
            Text(
                Ineligibility.TooYoungForTasks.message,
                style = MaterialTheme.typography.bodySmall,
                color = HogarGoColors.secondaryText,
            )
        } else {
            ShareBar(actual = share.actualShare, ideal = share.idealShare, color = statusColor(share.status))
            Text(
                L10n.balanceShare(share.assigned, share.actualPercent, share.idealPercent),
                style = MaterialTheme.typography.bodySmall,
                color = HogarGoColors.secondaryText,
            )
        }
    }
}

/** Barra con la parte real; la marca vertical es la parte justa. */
@Composable
private fun ShareBar(actual: Double, ideal: Double, color: Color) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(HogarGoColors.surfaceContainerLow),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .width(maxWidth * actual.toFloat().coerceIn(0f, 1f))
                .background(color),
        )
        Box(
            Modifier
                .fillMaxHeight()
                .width(2.dp)
                .offset(x = (maxWidth * ideal.toFloat().coerceIn(0f, 1f)) - 1.dp)
                .background(HogarGoColors.primaryText),
        )
    }
}

private fun statusColor(status: BalanceStatus): Color = when (status) {
    BalanceStatus.BALANCED -> HogarGoColors.success
    BalanceStatus.OVERLOADED -> HogarGoColors.alertRed
    BalanceStatus.UNDERLOADED -> HogarGoColors.brandOrangeDeep
}

private fun scoreColor(score: Int): Color = when {
    score >= 80 -> HogarGoColors.success
    score >= 60 -> HogarGoColors.brandOrangeDeep
    else -> HogarGoColors.alertRed
}
