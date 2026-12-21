package dk.joachim.shopping.ui.screens

import dk.joachim.shopping.data.CatalogItem
import dk.joachim.shopping.data.GroceryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GrocerySuggestionsTest {
    private val catalog = listOf(CatalogItem("1", "profile", "Milk"))
    private val milk = GroceryItem("2", "milk", "2 L")

    @Test
    fun catalogMatchShowsCurrentListQuantityOnlyOnce() {
        val result = grocerySuggestions(" mil ", catalog, listOf(milk)).single()
        assertEquals("Milk", result.name)
        assertEquals("2 L", result.quantity)
    }

    @Test
    fun listOnlyMatchShowsQuantity() {
        assertEquals("3", grocerySuggestions("mi", emptyList(), listOf(milk.copy(quantity = "3"))).single().quantity)
    }

    @Test
    fun checkedAndAbsentItemsHaveNoQuantity() {
        assertNull(grocerySuggestions("mi", catalog, listOf(milk.copy(isChecked = true))).single().quantity)
        assertNull(grocerySuggestions("mi", catalog, emptyList()).single().quantity)
    }
}
