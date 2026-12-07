package com.finanzen.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.finanzen.db.FinanzenDb
import kotlin.test.Test
import kotlin.test.assertEquals

/** Las monedas pasan a nombre en español sin perder la tasa de cambio que guardó el usuario. */
class CurrencyNamesTest {
    private fun freshDb(): FinanzenDb {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        FinanzenDb.Schema.create(driver)
        return FinanzenDb(driver)
    }

    @Test
    fun renombraEnEspanolYConservaLaTasa() {
        val db = freshDb()
        db.currencyQueries.upsert("USD", "\$", 2, 4100.5, "US Dollar", ".", ",")

        renameCurrenciesToSpanishIfNeeded(db)

        val usd = db.currencyQueries.selectByCode("USD").executeAsOne()
        assertEquals("Dólar estadounidense", usd.name)
        assertEquals(4100.5, usd.rateToBase)
    }

    @Test
    fun correUnaSolaVez() {
        val db = freshDb()
        db.currencyQueries.upsert("EUR", "€", 2, 1.0, "Euro", ",", ".")
        renameCurrenciesToSpanishIfNeeded(db)
        db.currencyQueries.updateName("Mi euro", "EUR")

        renameCurrenciesToSpanishIfNeeded(db)

        assertEquals("Mi euro", db.currencyQueries.selectByCode("EUR").executeAsOne().name)
    }

    @Test
    fun todasLasMonedasTienenNombreEnEspanol() {
        val byCode = WORLD_CURRENCIES.associate { it.code to it.name }
        assertEquals("Peso colombiano", byCode["COP"])
        assertEquals("Euro", byCode["EUR"])
        WORLD_CURRENCIES.forEach { c ->
            assertEquals(false, c.name.contains("Dollar"), c.toString())
            assertEquals(c.name.first().uppercaseChar(), c.name.first(), c.toString())
        }
    }
}
