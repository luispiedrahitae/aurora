package com.finanzen.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.finanzen.db.FinanzenDb
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Bug (dic-2026): los gastos al azar de los datos de ejemplo caían también en las categorías de la
 * app. Un "gasto" en Inversiones sin fondo aparecía en Gastos por categoría, y uno en Suscripciones
 * sin suscripción ensuciaba su desglose.
 */
class DemoDataCategoriesTest {
    @Test
    fun losGastosDeEjemploNoUsanCategoriasDeLaApp() {
        val db = FinanzenDb(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FinanzenDb.Schema.create(it) })
        seedIfEmpty(db)
        seedDemoTransactions(db, LocalDate(2026, 12, 7))

        val cats = db.categoryQueries.selectAll().executeAsList().associateBy { it.id }
        fun parentName(categoryId: Long): String? {
            val leaf = cats[categoryId] ?: return null
            return (leaf.parentId?.let { cats[it] } ?: leaf).name
        }
        val loose = db.transactionQueries.selectAll().executeAsList().filter { tx ->
            when (parentName(tx.categoryId)) {
                "Inversiones" -> tx.investmentId == null
                "Suscripciones" -> tx.subscriptionId == null
                else -> false
            }
        }
        assertTrue(loose.isEmpty(), "Movimientos en categorías de la app sin su fondo o suscripción: ${loose.size}")
    }
}
