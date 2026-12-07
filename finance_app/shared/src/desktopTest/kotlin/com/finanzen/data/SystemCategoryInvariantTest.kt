package com.finanzen.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.finanzen.db.FinanzenDb
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Aportes, retiros y cobros de suscripción siempre llevan la categoría de sistema ("Inversiones" /
 * "Suscripciones"): de eso dependen Movimientos, Calendario, Tendencias y el cierre del mes.
 */
class SystemCategoryInvariantTest {
    private fun freshDb(): FinanzenDb {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        FinanzenDb.Schema.create(driver)
        return FinanzenDb(driver).also { seedIfEmpty(it) }
    }

    private fun leaf(db: FinanzenDb, child: String) = db.categoryQueries.selectByKind("EXPENSE").executeAsList().first { it.name == child }.id

    @Test
    fun losDatosDeEjemploUsanLasCategoriasDeSistema() {
        val db = freshDb()
        loadDemoData(db, LocalDate(2026, 12, 7))

        val investmentLeaf = leaf(db, "Inversión")
        val subscriptionLeaf = leaf(db, "Suscripción")
        val investments = db.investmentQueries.selectAll().executeAsList()
        val txs = db.transactionQueries.selectAll().executeAsList()

        assertTrue(investments.isNotEmpty())
        assertTrue(investments.all { it.categoryId == investmentLeaf }, "fondos con otra categoría")
        assertTrue(txs.filter { it.investmentId != null }.all { it.categoryId == investmentLeaf }, "aportes con otra categoría")
        assertTrue(db.subscriptionQueries.selectAll().executeAsList().all { it.categoryId == subscriptionLeaf })
        assertTrue(txs.filter { it.subscriptionId != null }.all { it.categoryId == subscriptionLeaf }, "cobros con otra categoría")
    }

    @Test
    fun alArrancarSeCorrigenFondosYAportesMalClasificados() {
        val db = freshDb()
        val account = db.accountQueries.selectAll().executeAsList().first()
        val food = db.categoryQueries.selectByKind("EXPENSE").executeAsList().first { it.name == "General" }.id
        val fund = InvestmentRepository(db).add("Fondo", 1_000, account.currency, account.id, food, false, null, null, null, 0)
        TransactionRepository(db).add(account.id, food, 1_000, account.currency, 0, "Aporte: Fondo", "EXPENSE", investmentId = fund)

        seedIfEmpty(db) // segundo arranque: la reparación ya había corrido en el primero

        val investmentLeaf = leaf(db, "Inversión")
        assertEquals(investmentLeaf, InvestmentRepository(db).byId(fund)!!.categoryId)
        assertEquals(investmentLeaf, db.transactionQueries.selectAll().executeAsList().single { it.investmentId == fund }.categoryId)
    }
}
