package com.hogargo.kmp.tasks

import com.hogargo.kmp.db.Member
import com.hogargo.kmp.db.Task
import com.hogargo.kmp.household.data.MemberRole
import com.hogargo.kmp.tasks.assignment.BalanceStatus
import com.hogargo.kmp.tasks.assignment.Ineligibility
import com.hogargo.kmp.tasks.assignment.TaskAssignment
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TaskAssignmentTest {
    private val today = LocalDate(2026, 12, 11)
    private var order = 0L

    private fun member(name: String, role: MemberRole?, age: Int?, approved: Boolean = true) = Member(
        id = name,
        householdId = "h",
        name = name,
        nameKey = name.lowercase(),
        isAdmin = false,
        isApproved = approved,
        recoveryKey = "",
        createdAt = order++,
        role = role?.key.orEmpty(),
        birthYear = age?.let { (today.year - it).toLong() } ?: 0L,
    )

    private fun task(
        assignee: String,
        category: String = "General",
        due: String = "2026-12-10",
        completed: Boolean = false,
        other: Boolean = false,
    ) = Task(
        id = "t${order++}",
        householdId = "h",
        title = "Tarea",
        category = category,
        assignedMemberId = if (other) "" else assignee,
        assignedMemberName = assignee,
        assignedToOther = other,
        coinReward = 10,
        dueDate = due,
        dueTime = "18:00",
        isCompleted = completed,
        completedAt = null,
        createdAt = 0,
    )

    @Test
    fun parentsAndRoomiesWeighTheSame() {
        assertEquals(1.0, TaskAssignment.weight(MemberRole.MOM, 40))
        assertEquals(1.0, TaskAssignment.weight(MemberRole.DAD, 42))
        assertEquals(1.0, TaskAssignment.weight(MemberRole.ROOMIE, 24))
    }

    @Test
    fun childrenAndGrandparentsWeighLess() {
        assertEquals(0.0, TaskAssignment.weight(MemberRole.CHILD, 3))
        assertEquals(0.25, TaskAssignment.weight(MemberRole.CHILD, 6))
        assertEquals(0.5, TaskAssignment.weight(MemberRole.CHILD, 10))
        assertEquals(0.75, TaskAssignment.weight(MemberRole.CHILD, 16))
        assertEquals(1.0, TaskAssignment.weight(MemberRole.CHILD, 20))
        assertEquals(0.6, TaskAssignment.weight(MemberRole.GRANDPARENT, 68))
        assertEquals(0.4, TaskAssignment.weight(MemberRole.GRANDPARENT, 80))
    }

    @Test
    fun missingProfileCountsAsAdult() {
        assertEquals(1.0, TaskAssignment.weight(null, null))
        assertNull(TaskAssignment.ineligibility("Cocina", null, null))
    }

    @Test
    fun categoriesNeedAMinimumAge() {
        assertEquals(Ineligibility.TooYoungForTasks, TaskAssignment.ineligibility("General", MemberRole.CHILD, 3))
        assertEquals(Ineligibility.TooYoungForCategory(12), TaskAssignment.ineligibility("Cocina", MemberRole.CHILD, 9))
        assertNull(TaskAssignment.ineligibility("Jardín", MemberRole.CHILD, 9))
        assertEquals(Ineligibility.TooYoungForCategory(6), TaskAssignment.ineligibility("Limpieza", MemberRole.CHILD, 5))
        assertEquals(Ineligibility.TooHeavyForAge, TaskAssignment.ineligibility("Jardín", MemberRole.GRANDPARENT, 82))
        assertNull(TaskAssignment.ineligibility("Cocina", MemberRole.GRANDPARENT, 82))
    }

    @Test
    fun idealSharesFollowWeights() {
        // Mamá 1 + Papá 1 + Hijo de 10 (0.5) = 2.5 -> 40 %, 40 %, 20 %
        val members = listOf(
            member("Ana", MemberRole.MOM, 40),
            member("Beto", MemberRole.DAD, 42),
            member("Leo", MemberRole.CHILD, 10),
        )
        val balance = TaskAssignment.balance(members, emptyList(), today)
        assertEquals(listOf(40, 40, 20), balance.shares.map { it.idealPercent })
        assertEquals(100, balance.score)
        assertTrue(balance.shares.all { it.status == BalanceStatus.BALANCED })
    }

    @Test
    fun detectsWhoCarriesTooMuch() {
        val members = listOf(member("Ana", MemberRole.MOM, 40), member("Beto", MemberRole.DAD, 42))
        val tasks = List(3) { task("Ana") } + task("Beto")
        val balance = TaskAssignment.balance(members, tasks, today)
        val (ana, beto) = balance.shares
        assertEquals(75, ana.actualPercent)
        assertEquals(BalanceStatus.OVERLOADED, ana.status)
        assertEquals(BalanceStatus.UNDERLOADED, beto.status)
        assertEquals(75, balance.score)
    }

    @Test
    fun suggestsWhoIsFurthestBelowTheirShare() {
        val members = listOf(member("Ana", MemberRole.MOM, 40), member("Beto", MemberRole.DAD, 42))
        val balance = TaskAssignment.balance(members, listOf(task("Ana"), task("Ana")), today)
        assertEquals("Beto", TaskAssignment.suggest("General", balance)?.member?.name)
    }

    @Test
    fun suggestionSkipsWhoIsTooYoung() {
        val members = listOf(member("Ana", MemberRole.MOM, 40), member("Leo", MemberRole.CHILD, 9))
        val balance = TaskAssignment.balance(members, listOf(task("Ana"), task("Ana")), today)
        assertEquals("Leo", TaskAssignment.suggest("Jardín", balance)?.member?.name)
        assertEquals("Ana", TaskAssignment.suggest("Cocina", balance)?.member?.name)
    }

    @Test
    fun nobodyEligibleGivesNoSuggestion() {
        val balance = TaskAssignment.balance(listOf(member("Leo", MemberRole.CHILD, 7)), emptyList(), today)
        assertNull(TaskAssignment.suggest("Cocina", balance))
    }

    @Test
    fun onlyApprovedMembersAndRecentHouseholdTasksCount() {
        val members = listOf(member("Ana", MemberRole.MOM, 40), member("Sofi", MemberRole.ROOMIE, 25, approved = false))
        val tasks = listOf(
            task("Ana"),
            task("Ana", due = "2026-10-01", completed = true), // fuera de los 30 días
            task("Ana", due = "2026-10-01", completed = false), // pendiente: cuenta
            task("Visita", other = true), // otra persona: no cuenta
        )
        val balance = TaskAssignment.balance(members, tasks, today)
        assertEquals(listOf("Ana"), balance.shares.map { it.member.name })
        assertEquals(2, balance.totalAssigned)
    }
}
