package com.finanzen.viewmodel

import kotlin.test.Test
import kotlin.test.assertEquals

class BudgetTotalsTest {
    private fun row(id: Long, limit: Long, spent: Long, parentId: Long? = null) = BudgetRow(categoryId = id, categoryName = "c$id", limitMinor = limit, spentMinor = spent, parentId = parentId)

    @Test
    fun subcategoriaDentroDeUnPadreConPresupuestoNoCuentaDoble() {
        // Bug (cacería nov-2026): Comida (límite 500, gastado 300, que incluye 120 de Restaurantes) +
        // Restaurantes (límite 200, gastado 120) daba gastado 420 de 700.
        val rows = listOf(row(1, 500, 300), row(2, 200, 120, parentId = 1))
        assertEquals(BudgetTotals(300, 500), BudgetsViewModel.budgetTotals(rows))
    }

    @Test
    fun subcategoriaSinPadrePresupuestadoSiCuenta() {
        val rows = listOf(row(1, 0, 300), row(2, 200, 120, parentId = 1), row(3, 400, 50))
        assertEquals(BudgetTotals(170, 600), BudgetsViewModel.budgetTotals(rows))
    }

    @Test
    fun sinPresupuestosEsCero() {
        assertEquals(BudgetTotals(0, 0), BudgetsViewModel.budgetTotals(listOf(row(1, 0, 999))))
    }
}
