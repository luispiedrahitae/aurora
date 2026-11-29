package com.finanzen.viewmodel

import com.finanzen.db.Category
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TransactionSearchTest {
    private val comida = Category(1, null, "Comida", "", 0, "EXPENSE")
    private val restaurantes = Category(2, 1, "Restaurantes", "", 0, "EXPENSE")

    @Test
    fun encuentraPorSubcategoriaCategoriaYCuentaAunqueNoHayaNota() {
        // Bug (cacería nov-2026): solo se buscaba en la nota; un gasto sin nota (la fila muestra la
        // subcategoría) no aparecía al buscar "restaurantes".
        assertTrue(matchesSearch("restaurantes", "", restaurantes, comida, "Débito"))
        assertTrue(matchesSearch("COMIDA", "", restaurantes, comida, "Débito"))
        assertTrue(matchesSearch("debito", "", restaurantes, comida, "Débito"))
        assertFalse(matchesSearch("cine", "", restaurantes, comida, "Débito"))
    }

    @Test
    fun ignoraTildesYEspacios() {
        assertTrue(matchesSearch("cafe", "Café con Ana", null, null, null))
        assertTrue(matchesSearch("  pañal ", "Pañales", null, null, null))
        assertTrue(matchesSearch("", "lo que sea", null, null, null))
    }
}
