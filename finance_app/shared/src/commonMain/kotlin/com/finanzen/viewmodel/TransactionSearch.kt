package com.finanzen.viewmodel

import com.finanzen.db.Account
import com.finanzen.db.Category

/**
 * ¿El movimiento coincide con lo buscado? Busca en lo que la fila muestra: la nota, la subcategoría,
 * la categoría y la cuenta, sin distinguir mayúsculas ni tildes ("cafe" encuentra "Café"). Antes
 * solo miraba la nota, así que un gasto sin nota (la fila muestra su subcategoría) nunca aparecía.
 */
internal fun matchesSearch(query: String, note: String, category: Category?, parentCategory: Category?, accountName: String?): Boolean {
    val needle = foldForSearch(query.trim())
    if (needle.isEmpty()) return true
    return listOfNotNull(note, category?.name, parentCategory?.name, accountName).any { foldForSearch(it).contains(needle) }
}

/** Minúsculas y sin tildes ni diéresis, para comparar sin depender de cómo se escribió. */
internal fun foldForSearch(text: String): String = buildString(text.length) {
    text.lowercase().forEach { c -> append(ACCENT_FOLD[c] ?: c) }
}

private val ACCENT_FOLD = mapOf(
    'á' to 'a', 'à' to 'a', 'ä' to 'a', 'â' to 'a', 'ã' to 'a',
    'é' to 'e', 'è' to 'e', 'ë' to 'e', 'ê' to 'e',
    'í' to 'i', 'ì' to 'i', 'ï' to 'i', 'î' to 'i',
    'ó' to 'o', 'ò' to 'o', 'ö' to 'o', 'ô' to 'o', 'õ' to 'o',
    'ú' to 'u', 'ù' to 'u', 'ü' to 'u', 'û' to 'u',
    'ñ' to 'n', 'ç' to 'c',
)

/** Cuentas a las que se puede transferir desde [from]: otras cuentas de su misma moneda. */
internal fun transferDestinations(accounts: List<Account>, from: Account?): List<Account> = accounts.filter { it.id != from?.id && (from == null || it.currency == from.currency) }
