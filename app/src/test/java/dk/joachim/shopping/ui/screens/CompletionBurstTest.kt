package dk.joachim.shopping.ui.screens

import dk.joachim.shopping.data.GroceryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompletionBurstTest {
    private val item = GroceryItem("1", "Milk", "1")

    @Test
    fun onlyMatchingUncheckedItemsCelebrate() {
        assertTrue(item.completionEmojis().isEmpty())
        assertTrue(item.copy(name = "Milk ❤️😘", isChecked = true).completionEmojis().isEmpty())
        assertEquals(listOf("❤️"), item.copy(name = "Milk 💜💕").completionEmojis())
        assertEquals(listOf("💋"), item.copy(comment = "😘").completionEmojis())
        assertEquals(listOf("❤️", "💋"), item.copy(name = "❤️ Milk", comment = "💋").completionEmojis())
    }
}
