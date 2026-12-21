package dk.joachim.shopping.ui.screens

import dk.joachim.shopping.data.MenuPlan
import dk.joachim.shopping.data.Recipe
import org.junit.Assert.assertEquals
import org.junit.Test

class CookingOverviewTest {
    private val recipes = listOf("1", "2").map { Recipe(it, "profile", it, isPinned = true) }
    private val plans = listOf("1", "2").map { MenuPlan(it, "profile", it) }

    private fun keys(lastVisit: String?) = cookingOverview(recipes, plans, lastVisit).map { it.key }

    @Test
    fun planCanMoveAheadOfPinnedRecipes() {
        assertEquals(listOf("plan_2", "pinned_1", "pinned_2", "plan_1"), keys(planKey("2")))
    }

    @Test
    fun pinnedRecipeMovesAheadWithoutReorderingPlans() {
        assertEquals(listOf("pinned_2", "pinned_1", "plan_1", "plan_2"), keys(pinnedKey("2")))
    }

    @Test
    fun missingVisitKeepsDefaultOrder() {
        assertEquals(listOf("pinned_1", "pinned_2", "plan_1", "plan_2"), keys(null))
        assertEquals(keys(null), keys(planKey("deleted")))
    }
}
