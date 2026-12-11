package com.hogargo.kmp.household

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.hogargo.kmp.db.HogarGoDatabase
import com.hogargo.kmp.household.data.HogarError
import com.hogargo.kmp.household.data.HogarException
import com.hogargo.kmp.household.data.HouseholdRepository
import com.hogargo.kmp.household.data.MemberRole
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Rol y edad de los integrantes, y la migracion que agrega esas columnas. */
class MemberProfileTest {
    private lateinit var db: HogarGoDatabase
    private lateinit var repo: HouseholdRepository
    private var clock = 1_000L

    @BeforeTest
    fun setUp() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        HogarGoDatabase.Schema.create(driver)
        db = HogarGoDatabase(driver)
        repo = HouseholdRepository(db, currentYear = { 2026 }) { clock++ }
    }

    private fun expect(error: HogarError, block: () -> Unit) {
        assertEquals(error, assertFailsWith<HogarException> { block() }.error)
    }

    @Test
    fun createAndJoinSaveRoleAndAge() {
        val ana = repo.createHousehold("Ana", "Casa", "ana_rec", "HGR789", MemberRole.MOM, 40)
        assertEquals("mama", ana.role)
        assertEquals(1986L, ana.birthYear)
        assertEquals(40, repo.ageOf(ana))

        repo.joinHousehold("Leo", "leo_rec", "HGR789", MemberRole.CHILD, 9)
        val leo = repo.members(ana.householdId).first { it.name == "Leo" }
        assertEquals(MemberRole.CHILD, MemberRole.fromKey(leo.role))
        assertEquals(9, repo.ageOf(leo))
    }

    @Test
    fun roleAndAgeAreOptionalButAgeMustBeValid() {
        val ana = repo.createHousehold("Ana", "Casa", "ana_rec", "HGR789")
        assertEquals("", ana.role)
        assertEquals(null, repo.ageOf(ana))
        expect(HogarError.INVALID_AGE) { repo.joinHousehold("Leo", "leo_rec", "HGR789", MemberRole.CHILD, 0) }
        expect(HogarError.INVALID_AGE) { repo.createHousehold("Luz", "Otra", "luz_rec", "ABC234", MemberRole.MOM, 140) }
    }

    @Test
    fun selfAndAdminCanEditProfile() {
        val ana = repo.createHousehold("Ana", "Casa", "ana_rec", "HGR789", MemberRole.MOM, 40)
        repo.joinHousehold("Beto", "beto_rec", "HGR789")
        repo.joinHousehold("Leo", "leo_rec", "HGR789")
        val (beto, leo) = repo.members(ana.householdId).filter { !it.isAdmin }
        repo.acceptRequest(ana.id, beto.id)
        repo.acceptRequest(ana.id, leo.id)

        repo.updateProfile(beto.id, beto.id, MemberRole.DAD, 42)
        assertEquals("papa", repo.member(beto.id)!!.role)

        // El admin define los de su hijo; otro integrante no puede.
        repo.updateProfile(ana.id, leo.id, MemberRole.CHILD, 9)
        assertEquals(9, repo.ageOf(repo.member(leo.id)!!))
        expect(HogarError.NOT_ALLOWED) { repo.updateProfile(beto.id, leo.id, MemberRole.ROOMIE, 30) }
        expect(HogarError.INVALID_AGE) { repo.updateProfile(beto.id, beto.id, MemberRole.DAD, 0) }
    }

    @Test
    fun migrationAddsColumnsToExistingMembers() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        // Tabla Member tal como estaba en la version 1.
        driver.execute(
            null,
            """
            CREATE TABLE Member (
                id TEXT NOT NULL PRIMARY KEY, householdId TEXT NOT NULL, name TEXT NOT NULL,
                nameKey TEXT NOT NULL, isAdmin INTEGER NOT NULL DEFAULT 0, isApproved INTEGER NOT NULL DEFAULT 1,
                recoveryKey TEXT NOT NULL DEFAULT '', createdAt INTEGER NOT NULL
            )
            """.trimIndent(),
            0,
        )
        driver.execute(null, "INSERT INTO Member VALUES ('m1', 'h1', 'Ana', 'ana', 1, 1, '', 1)", 0)

        HogarGoDatabase.Schema.migrate(driver, 1, HogarGoDatabase.Schema.version)

        val ana = HogarGoDatabase(driver).householdQueries.memberById("m1").executeAsOne()
        assertEquals("", ana.role)
        assertEquals(0L, ana.birthYear)
        assertEquals(2L, HogarGoDatabase.Schema.version)
    }
}
