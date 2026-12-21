package dk.joachim.shopping.ui.screens

import dk.joachim.shopping.data.GroceryItem
import dk.joachim.shopping.data.forShop
import org.junit.Assert.assertEquals
import org.junit.Test

class GroceryShopFilterTest {
    private val shared = GroceryItem("1", "Milk", "1", supermarket = "a, b")
    private val checked = GroceryItem("2", "Eggs", "6", supermarket = "b", isChecked = true)
    private val items = listOf(shared, checked, GroceryItem("3", "Bread", "1"),
        GroceryItem("4", "Butter", "1", supermarket = "ab"))

    @Test
    fun matchesExactShopIdsIncludingSharedAndCheckedItems() {
        assertEquals(listOf(shared), items.forShop("a"))
        assertEquals(listOf(shared, checked), items.forShop("b"))
    }

    @Test
    fun clearingFilterRestoresUnassignedItemsToo() {
        assertEquals(items, items.forShop(null))
    }
}
