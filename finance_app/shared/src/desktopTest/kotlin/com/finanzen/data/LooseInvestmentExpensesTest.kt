package com.finanzen.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.finanzen.db.FinanzenDb
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Limpieza única (dic-2026, pedida por el usuario): borra los gastos de ejemplo que quedaron en
 * "Inversiones" sin fondo. No toca aportes reales (con fondo, o con nota "Aporte:" de un fondo borrado)
 * ni gastos de otras categorías.
 */
class LooseInvestmentExpensesTest {
    @Test
    fun borraSoloLosGastosSueltosDeInversiones() {
        val db = FinanzenDb(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FinanzenDb.Schema.create(it) })
        seedIfEmpty(db)
        val account = AccountRepository(db).add("Ahorros", "SAVINGS", "USD")
        val cats = db.categoryQueries.selectAll().executeAsList()
        val investParent = cats.single { it.name == "Inversiones" && it.parentId == null }
        val investLeaf = cats.first { it.parentId == investParent.id }
        val food = cats.first { it.kind == "EXPENSE" && it.parentId != null && it.name !in RESERVED_CATEGORY_NAMES && cats.first { p -> p.id == it.parentId }.name !in RESERVED_CATEGORY_NAMES }
        db.investmentQueries.insertFull("CDT", 1_000, "USD", account, investParent.id, 0, null, null, null, 20_000, "OPEN", null, null, null, null, null)
        val fund = db.investmentQueries.selectAll().executeAsList().single().id
        fun tx(cat: Long, note: String, investment: Long? = null) = db.transactionQueries.insert(account, cat, 3_700, "USD", 20_000, note, "EXPENSE", null, null, investment, null)

        tx(investLeaf.id, "") // suelto de ejemplo → se borra
        tx(investParent.id, "") // suelto en la categoría padre → se borra
        tx(investLeaf.id, "Aporte: CDT", fund) // aporte con fondo → queda
        tx(investLeaf.id, "Aporte: Fondo borrado") // aporte de un fondo borrado → queda
        tx(food.id, "") // gasto normal → queda

        // seedIfEmpty ya la corrió (instalación nueva, nada que limpiar): se simula una instalación vieja.
        db.settingQueries.delete("loose_investment_expenses_removed")
        removeLooseInvestmentExpensesIfNeeded(db)

        val left = db.transactionQueries.selectAll().executeAsList()
        assertEquals(listOf("", "Aporte: CDT", "Aporte: Fondo borrado"), left.map { it.note }.sorted())
        assertEquals(food.id, left.single { it.note.isEmpty() }.categoryId)

        // Una sola vez: un gasto suelto posterior ya no se toca.
        tx(investLeaf.id, "")
        removeLooseInvestmentExpensesIfNeeded(db)
        assertEquals(4, db.transactionQueries.selectAll().executeAsList().size)
    }
}
