package dk.joachim.shopping.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dk.joachim.shopping.data.CatalogItem
import dk.joachim.shopping.data.CompletedStep
import dk.joachim.shopping.data.GroceryList
import dk.joachim.shopping.data.Ingredient
import dk.joachim.shopping.data.IngredientSection
import dk.joachim.shopping.data.InstructionSection
import dk.joachim.shopping.data.MenuPlan
import dk.joachim.shopping.data.Recipe
import dk.joachim.shopping.data.ShoppingRepository
import dk.joachim.shopping.data.UserCategory
import dk.joachim.shopping.data.capitalizeIngredientFirstLetter
import java.util.UUID
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PendingRemoveRecipeFromPlan(
    val planId: String,
    val planName: String,
    val recipeId: String,
    val recipeName: String,
)

private data class RecipeViewerFrame(
    val recipeId: String,
    val menuPlanId: String?,
)

data class CookingUiState(
    val menuPlans: List<MenuPlan> = emptyList(),
    val recipes: List<Recipe> = emptyList(),
    val isLoading: Boolean = true,
    val searchQuery: String = "",
    val showAddPlanDialog: Boolean = false,
    val newPlanName: String = "",
    val newPlanDescription: String = "",
    val pendingDeletePlan: MenuPlan? = null,
    val editingPlan: MenuPlan? = null,
    val editPlanName: String = "",
    val editPlanDescription: String = "",
    val editPlanServings: Int = 0,
    val editPlanRecipeIds: List<String> = emptyList(),
    val showAddRecipeDialog: Boolean = false,
    val newRecipeName: String = "",
    val newRecipeDescription: String = "",
    val newRecipeCourseType: String = "",
    val pendingDeleteRecipe: Recipe? = null,
    val pendingRemoveRecipeFromPlan: PendingRemoveRecipeFromPlan? = null,
    val expandedPlanId: String? = null,
    val lastCookingVisit: String? = null,
    val viewingRecipe: Recipe? = null,
    val viewingMenuPlanId: String? = null,
    val completedSteps: List<CompletedStep> = emptyList(),
    val editingRecipe: Recipe? = null,
    val showImportRecipeDialog: Boolean = false,
    val importRecipeName: String = "",
    val importRecipeCourseType: String = "",
    val importRecipeIngredients: String = "",
    val importRecipeInstructions: String = "",
    /** Resolved target for “add to grocery list” from last-used id, or first list. */
    val targetGroceryListName: String? = null,
    val canAddIngredientsToGroceryList: Boolean = false,
    /** All grocery lists, for the picker shown when long-pressing a recipe ingredient. */
    val groceryLists: List<GroceryList> = emptyList(),
    /** List preselected in that picker — the last used one, or the first list. */
    val defaultGroceryListId: String? = null,
    /** When non-null, recipe search list only shows this [Recipe.courseType] (case-insensitive). */
    val recipeCourseTypeFilter: String? = null,
    /** True while the recipe search field on the menu-plans screen has focus. */
    val recipeSearchFieldFocused: Boolean = false,
) {
    val filteredRecipes: List<Recipe>
        get() = if (searchQuery.isBlank()) recipes
        else recipes.filter { it.name.contains(searchQuery, ignoreCase = true) }

    fun recipesForPlan(plan: MenuPlan): List<Recipe> =
        plan.recipeIds.mapNotNull { id -> recipes.find { it.id == id } }

    val pinnedRecipes: List<Recipe>
        get() = recipes
            .filter { it.isPinned }
            .sortedWith(
                compareByDescending<Recipe> { it.pinnedAt ?: 0L }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name },
            )

    val editPlanRecipes: List<Recipe>
        get() = editPlanRecipeIds.mapNotNull { id -> recipes.find { it.id == id } }

    fun recipesNotInPlan(plan: MenuPlan): List<Recipe> =
        recipes.filter { it.id !in plan.recipeIds }
}

@Suppress("TooManyFunctions")
class CookingViewModel : ViewModel() {

    private val repository = ShoppingRepository

    private data class ExtraState(
        val isLoading: Boolean = true,
        val searchQuery: String = "",
        val showAddPlanDialog: Boolean = false,
        val newPlanName: String = "",
        val newPlanDescription: String = "",
        val pendingDeletePlan: MenuPlan? = null,
        val editingPlan: MenuPlan? = null,
        val editPlanName: String = "",
        val editPlanDescription: String = "",
        val editPlanServings: Int = 0,
        val editPlanRecipeIds: List<String> = emptyList(),
        val showAddRecipeDialog: Boolean = false,
        val newRecipeName: String = "",
        val newRecipeDescription: String = "",
        val newRecipeCourseType: String = "",
        val pendingDeleteRecipe: Recipe? = null,
        val pendingRemoveRecipeFromPlan: PendingRemoveRecipeFromPlan? = null,
        val expandedPlanId: String? = null,
        val lastCookingVisit: String? = null,
        val viewingRecipe: Recipe? = null,
        val viewingMenuPlanId: String? = null,
        val editingRecipe: Recipe? = null,
        /** Used when saving: if a photo was removed during edit, server image must be cleared explicitly. */
        val hadRecipePhotoWhenEditorOpened: Boolean = false,
        val showImportRecipeDialog: Boolean = false,
        val importRecipeName: String = "",
        val importRecipeCourseType: String = "",
        val importRecipeIngredients: String = "",
        val importRecipeInstructions: String = "",
        val recipeCourseTypeFilter: String? = null,
        val recipeSearchFieldFocused: Boolean = false,
        val recipeViewerBackStack: List<RecipeViewerFrame> = emptyList(),
    )

    private val _extra = MutableStateFlow(
        ExtraState(
            lastCookingVisit = repository.getLastCookingVisit()
                ?: repository.getLastExpandedMenuPlanId()?.let(::planKey),
        )
    )

    private fun recordVisit(key: String) {
        repository.saveLastCookingVisit(key)
        _extra.update { it.copy(lastCookingVisit = key) }
    }

    private val _clearRecipeSearchFocus = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val clearRecipeSearchFocus = _clearRecipeSearchFocus.asSharedFlow()
    private val _userCategories = MutableStateFlow<List<UserCategory>>(emptyList())

    // Nested combine(3)+combine(3)+lastListId+standaloneProgress: last list id must be a flow so UI updates when the user opens another list (prefs alone does not emit).
    val uiState = combine(
        combine(
            repository.menuPlans,
            repository.recipes,
            repository.lists,
        ) { plans, recipes, lists ->
            Triple(plans, recipes, lists)
        },
        combine(
            repository.catalogItems,
            _userCategories,
            _extra,
        ) { catalogItems, userCategories, extra ->
            Triple(catalogItems, userCategories, extra)
        },
        repository.lastListId,
        repository.standaloneRecipeProgress,
    ) { core, meta, lastListId, standaloneProgress ->
        val plans = core.first
        val recipes = core.second
        val lists = core.third
        val extra = meta.third
        val recipeId = extra.viewingRecipe?.id
        val completed = if (extra.viewingMenuPlanId != null) {
            if (recipeId != null) plans.firstOrNull { it.id == extra.viewingMenuPlanId }?.recipeProgress?.get(recipeId).orEmpty()
            else emptyList()
        } else {
            recipeId?.let { standaloneProgress[it] }.orEmpty()
        }
        val targetList = lists.firstOrNull { it.id == lastListId } ?: lists.firstOrNull()
        CookingUiState(
            menuPlans = plans,
            recipes = recipes,
            isLoading = extra.isLoading,
            searchQuery = extra.searchQuery,
            showAddPlanDialog = extra.showAddPlanDialog,
            newPlanName = extra.newPlanName,
            newPlanDescription = extra.newPlanDescription,
            pendingDeletePlan = extra.pendingDeletePlan,
            editingPlan = extra.editingPlan,
            editPlanName = extra.editPlanName,
            editPlanDescription = extra.editPlanDescription,
            editPlanServings = extra.editPlanServings,
            editPlanRecipeIds = extra.editPlanRecipeIds,
            showAddRecipeDialog = extra.showAddRecipeDialog,
            newRecipeName = extra.newRecipeName,
            newRecipeDescription = extra.newRecipeDescription,
            newRecipeCourseType = extra.newRecipeCourseType,
            pendingDeleteRecipe = extra.pendingDeleteRecipe,
            pendingRemoveRecipeFromPlan = extra.pendingRemoveRecipeFromPlan,
            expandedPlanId = extra.expandedPlanId,
            lastCookingVisit = extra.lastCookingVisit,
            viewingRecipe = extra.viewingRecipe?.let { viewing ->
                recipes.firstOrNull { it.id == viewing.id } ?: viewing
            },
            viewingMenuPlanId = extra.viewingMenuPlanId,
            completedSteps = completed,
            editingRecipe = extra.editingRecipe,
            showImportRecipeDialog = extra.showImportRecipeDialog,
            importRecipeName = extra.importRecipeName,
            importRecipeCourseType = extra.importRecipeCourseType,
            importRecipeIngredients = extra.importRecipeIngredients,
            importRecipeInstructions = extra.importRecipeInstructions,
            targetGroceryListName = targetList?.name,
            canAddIngredientsToGroceryList = targetList != null,
            groceryLists = lists,
            defaultGroceryListId = targetList?.id,
            recipeCourseTypeFilter = extra.recipeCourseTypeFilter,
            recipeSearchFieldFocused = extra.recipeSearchFieldFocused,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CookingUiState())

    init {
        viewModelScope.launch {
            repository.syncRecipes()
            repository.syncMenuPlans()
            val savedExpandedId = repository.getLastExpandedMenuPlanId()
            if (savedExpandedId != null && repository.menuPlans.value.any { it.id == savedExpandedId }) {
                _extra.update { it.copy(expandedPlanId = savedExpandedId) }
            }
            _extra.update { it.copy(isLoading = false) }
        }
        viewModelScope.launch {
            _userCategories.value = repository.loadCategories()
        }
        viewModelScope.launch {
            repository.loadCatalogItems()
        }
    }

    /** Fetches latest menu plans (including recipe progress) from the server — call when opening the Cooking tab. */
    fun syncMenuPlansFromServer() {
        viewModelScope.launch { repository.syncMenuPlans() }
    }

    /** Fetches latest recipes from the server — call when opening the Cooking tab. */
    fun syncRecipesFromServer() {
        viewModelScope.launch { repository.syncRecipes() }
    }

    /**
     * Adds one ingredient line to the last-used grocery list (or first list if the id is stale).
     * Category comes from the catalog when the name matches; otherwise the “Andet” category.
     */
    fun addMergedIngredientToGroceryList(ingredientName: String, quantity: String, unit: String) {
        val lists = repository.lists.value
        val lastId = repository.getLastListId()
        val targetList = lists.firstOrNull { it.id == lastId } ?: lists.firstOrNull() ?: return
        addIngredientToGroceryList(targetList.id, ingredientName, quantity, unit)
    }

    /**
     * Adds one ingredient line to the grocery list the user picked, and remembers that list so
     * the picker defaults to it next time.
     */
    fun addIngredientToGroceryList(
        listId: String,
        ingredientName: String,
        quantity: String,
        unit: String,
    ) {
        val trimmedName = ingredientName.trim()
        if (trimmedName.isBlank()) return
        if (repository.lists.value.none { it.id == listId }) return
        val qty =
            listOf(quantity, unit).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "1" }
        val categoryId = categoryIdForGroceryAdd(
            trimmedName,
            repository.catalogItems.value,
            _userCategories.value
        )
        repository.addOrMergeItem(listId, trimmedName, qty, categoryId)
        repository.saveLastListId(listId)
    }

    private fun categoryIdForGroceryAdd(
        name: String,
        catalogItems: List<CatalogItem>,
        userCategories: List<UserCategory>,
    ): String {
        val fromCatalog = catalogItems.firstOrNull { it.name.equals(name, ignoreCase = true) }
        if (fromCatalog != null && fromCatalog.category.isNotBlank()) return fromCatalog.category
        val andet = userCategories.firstOrNull { it.name.contains("Andet", ignoreCase = true) }
        return andet?.id ?: ""
    }

    // ── Search ────────────────────────────────────────────────────────────────

    fun updateSearchQuery(query: String) = _extra.update { it.copy(searchQuery = query) }

    fun updateRecipeSearchFieldFocused(focused: Boolean) =
        _extra.update { it.copy(recipeSearchFieldFocused = focused) }

    fun dismissRecipeSearch() {
        _extra.update {
            it.copy(
                searchQuery = "",
                recipeCourseTypeFilter = null,
                recipeSearchFieldFocused = false,
            )
        }
        _clearRecipeSearchFocus.tryEmit(Unit)
    }

    fun updateRecipeCourseTypeFilter(courseType: String?) =
        _extra.update {
            val normalized = courseType?.trim()?.takeIf { it.isNotEmpty() }
            it.copy(recipeCourseTypeFilter = normalized)
        }

    // ── Menu plan dialogs ─────────────────────────────────────────────────────

    fun showAddPlanDialog() = _extra.update { it.copy(showAddPlanDialog = true) }
    fun dismissAddPlanDialog() = _extra.update {
        it.copy(
            showAddPlanDialog = false,
            newPlanName = "",
            newPlanDescription = ""
        )
    }

    fun updateNewPlanName(name: String) = _extra.update { it.copy(newPlanName = name) }
    fun updateNewPlanDescription(desc: String) =
        _extra.update { it.copy(newPlanDescription = desc) }

    fun addMenuPlan() {
        val name = _extra.value.newPlanName.trim()
        if (name.isBlank()) return
        repository.addMenuPlan(name, _extra.value.newPlanDescription.trim())
        _extra.update {
            it.copy(
                showAddPlanDialog = false,
                newPlanName = "",
                newPlanDescription = ""
            )
        }
    }

    fun requestDeletePlan(plan: MenuPlan) =
        _extra.update { it.copy(pendingDeletePlan = plan, editingPlan = null) }

    fun dismissDeletePlanDialog() = _extra.update { it.copy(pendingDeletePlan = null) }
    fun confirmDeletePlan() {
        val plan = _extra.value.pendingDeletePlan ?: return
        _extra.update {
            it.copy(
                pendingDeletePlan = null,
                expandedPlanId = if (it.expandedPlanId == plan.id) null else it.expandedPlanId,
            )
        }
        if (repository.getLastExpandedMenuPlanId() == plan.id) {
            repository.saveLastExpandedMenuPlanId(null)
        }
        repository.deleteMenuPlan(plan.id)
    }

    fun requestEditPlan(plan: MenuPlan) = _extra.update {
        it.copy(
            editingPlan = plan,
            editPlanName = plan.name,
            editPlanDescription = plan.description,
            editPlanServings = plan.servings,
            editPlanRecipeIds = plan.recipeIds,
        )
    }

    fun dismissEditPlanDialog() = _extra.update {
        it.copy(
            editingPlan = null,
            editPlanName = "",
            editPlanDescription = "",
            editPlanServings = 0,
            editPlanRecipeIds = emptyList()
        )
    }

    fun updateEditPlanName(name: String) = _extra.update { it.copy(editPlanName = name) }
    fun updateEditPlanDescription(desc: String) =
        _extra.update { it.copy(editPlanDescription = desc) }

    fun updateEditPlanServings(servings: Int) =
        _extra.update { it.copy(editPlanServings = servings) }

    fun updateMenuPlanRecipeServings(planId: String, recipeId: String, servings: Int?) =
        repository.updateMenuPlanRecipeServings(planId, recipeId, servings)

    fun saveEditPlan() {
        val plan = _extra.value.editingPlan ?: return
        val name = _extra.value.editPlanName.trim()
        if (name.isBlank()) return
        repository.updateMenuPlan(
            plan.id, name, _extra.value.editPlanDescription.trim(),
            _extra.value.editPlanServings, _extra.value.editPlanRecipeIds,
        )
        _extra.update {
            it.copy(
                editingPlan = null,
                editPlanName = "",
                editPlanDescription = "",
                editPlanServings = 0,
                editPlanRecipeIds = emptyList()
            )
        }
    }

    fun reorderEditPlanRecipes(from: Int, to: Int) {
        _extra.update { state ->
            val ids = state.editPlanRecipeIds.toMutableList()
            val item = ids.removeAt(from)
            ids.add(to, item)
            state.copy(editPlanRecipeIds = ids)
        }
    }

    // ── Recipe dialogs ────────────────────────────────────────────────────────

    fun showAddRecipeDialog() = _extra.update { it.copy(showAddRecipeDialog = true) }
    fun dismissAddRecipeDialog() = _extra.update {
        it.copy(
            showAddRecipeDialog = false,
            newRecipeName = "",
            newRecipeDescription = "",
            newRecipeCourseType = "",
        )
    }

    fun updateNewRecipeName(name: String) = _extra.update { it.copy(newRecipeName = name) }
    fun updateNewRecipeDescription(desc: String) =
        _extra.update { it.copy(newRecipeDescription = desc) }

    fun updateNewRecipeCourseType(courseType: String) =
        _extra.update { it.copy(newRecipeCourseType = courseType) }

    fun addRecipe() {
        val name = _extra.value.newRecipeName.trim()
        val courseType = _extra.value.newRecipeCourseType.trim()
        if (name.isBlank() || courseType.isBlank()) return
        val recipe = Recipe(
            id = UUID.randomUUID().toString(),
            profileId = repository.getOrCreateProfileId(),
            name = name,
            description = _extra.value.newRecipeDescription.trim(),
            courseType = courseType,
        )
        repository.addRecipe(recipe)
        _extra.update {
            it.copy(
                showAddRecipeDialog = false,
                newRecipeName = "",
                newRecipeDescription = "",
                newRecipeCourseType = "",
                editingRecipe = recipe,
                hadRecipePhotoWhenEditorOpened = false,
            )
        }
    }

    fun requestDeleteRecipe(recipe: Recipe) =
        _extra.update { it.copy(pendingDeleteRecipe = recipe) }

    fun dismissDeleteRecipeDialog() = _extra.update { it.copy(pendingDeleteRecipe = null) }
    fun confirmDeleteRecipe() {
        val recipe = _extra.value.pendingDeleteRecipe ?: return
        val wasViewing = _extra.value.viewingRecipe?.id == recipe.id
        val wasEditing = _extra.value.editingRecipe?.id == recipe.id
        _extra.update {
            it.copy(
                pendingDeleteRecipe = null,
                viewingRecipe = if (wasViewing) null else it.viewingRecipe,
                viewingMenuPlanId = if (wasViewing) null else it.viewingMenuPlanId,
                recipeViewerBackStack = if (wasViewing) emptyList() else it.recipeViewerBackStack,
                editingRecipe = if (wasEditing) null else it.editingRecipe,
            )
        }
        repository.deleteRecipe(recipe.id)
    }

    // ── Import recipe dialog ──────────────────────────────────────────────────

    fun showImportRecipeDialog() = _extra.update { it.copy(showImportRecipeDialog = true) }

    fun dismissImportRecipeDialog() = _extra.update {
        it.copy(
            showImportRecipeDialog = false,
            importRecipeName = "",
            importRecipeCourseType = "",
            importRecipeIngredients = "",
            importRecipeInstructions = "",
        )
    }

    fun updateImportRecipeName(name: String) = _extra.update { it.copy(importRecipeName = name) }
    fun updateImportRecipeCourseType(courseType: String) =
        _extra.update { it.copy(importRecipeCourseType = courseType) }

    fun updateImportRecipeIngredients(text: String) =
        _extra.update { it.copy(importRecipeIngredients = text) }

    fun updateImportRecipeInstructions(text: String) =
        _extra.update { it.copy(importRecipeInstructions = text) }

    fun importRecipe() {
        val extra = _extra.value
        val name = extra.importRecipeName.trim()
        val courseType = extra.importRecipeCourseType.trim()
        if (name.isBlank() || courseType.isBlank()) return

        val ingredientSections = parseIngredients(extra.importRecipeIngredients)
        val instructionSections = parseInstructions(extra.importRecipeInstructions)

        val recipe = Recipe(
            id = UUID.randomUUID().toString(),
            profileId = repository.getOrCreateProfileId(),
            name = name,
            courseType = courseType,
            ingredientSections = ingredientSections,
            instructionSections = instructionSections,
        )
        repository.addRecipe(recipe)
        _extra.update {
            it.copy(
                showImportRecipeDialog = false,
                importRecipeName = "",
                importRecipeCourseType = "",
                importRecipeIngredients = "",
                importRecipeInstructions = "",
                editingRecipe = recipe,
                hadRecipePhotoWhenEditorOpened = false,
            )
        }
    }

    // ── Recipe viewing ─────────────────────────────────────────────────────────

    fun openRecipeViewer(recipe: Recipe, menuPlanId: String? = null) {
        when {
            menuPlanId != null -> recordVisit(planKey(menuPlanId))
            recipe.isPinned -> recordVisit(pinnedKey(recipe.id))
        }
        _extra.update {
            it.copy(
                viewingRecipe = recipe,
                viewingMenuPlanId = menuPlanId,
                recipeViewerBackStack = emptyList(),
            )
        }
        if (menuPlanId != null) {
            viewModelScope.launch {
                repository.syncRecipes()
                repository.syncMenuPlans()
                repository.pruneInvalidRecipeProgress(menuPlanId, recipe.id)
                if (_extra.value.viewingRecipe?.id == recipe.id &&
                    _extra.value.viewingMenuPlanId == menuPlanId
                ) {
                    repository.recipes.value
                        .firstOrNull { it.id == recipe.id }
                        ?.let { latest -> _extra.update { it.copy(viewingRecipe = latest) } }
                }
            }
        }
    }

    fun dismissRecipeViewer() {
        val fromMenuPlan = _extra.value.viewingMenuPlanId != null
        _extra.update {
            it.copy(
                viewingRecipe = null,
                viewingMenuPlanId = null,
                recipeViewerBackStack = emptyList(),
            )
        }
        if (fromMenuPlan) {
            viewModelScope.launch { repository.syncMenuPlans() }
        }
    }

    fun openLinkedRecipe(recipeId: String) {
        val cur = _extra.value.viewingRecipe ?: return
        val planId = _extra.value.viewingMenuPlanId
        val linked = repository.findRecipeById(recipeId) ?: return
        if (recipeId == cur.id) return
        _extra.update {
            it.copy(
                recipeViewerBackStack = it.recipeViewerBackStack + RecipeViewerFrame(cur.id, planId),
                viewingRecipe = linked,
                viewingMenuPlanId = planId,
            )
        }
        if (planId != null) {
            viewModelScope.launch {
                repository.syncRecipes()
                repository.syncMenuPlans()
                repository.pruneInvalidRecipeProgress(planId, linked.id)
                if (_extra.value.viewingRecipe?.id == linked.id &&
                    _extra.value.viewingMenuPlanId == planId
                ) {
                    repository.findRecipeById(linked.id)?.let { latest ->
                        _extra.update { it.copy(viewingRecipe = latest) }
                    }
                }
            }
        }
    }

    fun popRecipeViewer() {
        var stack = _extra.value.recipeViewerBackStack
        while (stack.isNotEmpty()) {
            val frame = stack.last()
            val prev = repository.findRecipeById(frame.recipeId)
            stack = stack.dropLast(1)
            if (prev != null) {
                _extra.update {
                    it.copy(
                        recipeViewerBackStack = stack,
                        viewingRecipe = prev,
                        viewingMenuPlanId = frame.menuPlanId,
                    )
                }
                val planId = frame.menuPlanId
                if (planId != null) {
                    viewModelScope.launch {
                        repository.syncRecipes()
                        repository.syncMenuPlans()
                        if (_extra.value.viewingRecipe?.id == prev.id &&
                            _extra.value.viewingMenuPlanId == planId
                        ) {
                            repository.findRecipeById(prev.id)?.let { latest ->
                                _extra.update { it.copy(viewingRecipe = latest) }
                            }
                        }
                    }
                }
                return
            }
        }
        dismissRecipeViewer()
    }

    fun onRecipeViewerBack() {
        if (_extra.value.recipeViewerBackStack.isNotEmpty()) popRecipeViewer()
        else dismissRecipeViewer()
    }

    /** Timer notification: several recipes → show Madlavning menu-plan overview (not a single recipe). */
    fun showMenuPlansOverviewFromTimerNotification() {
        _extra.update {
            it.copy(
                viewingRecipe = null,
                viewingMenuPlanId = null,
                recipeViewerBackStack = emptyList(),
                editingRecipe = null,
                hadRecipePhotoWhenEditorOpened = false,
            )
        }
        viewModelScope.launch { repository.syncMenuPlans() }
    }

    fun toggleStepCompletion(sectionIndex: Int, stepIndex: Int) {
        val recipeId = _extra.value.viewingRecipe?.id ?: return
        val planId = _extra.value.viewingMenuPlanId
        if (planId != null) {
            repository.toggleStepCompletion(planId, recipeId, sectionIndex, stepIndex)
        } else {
            repository.toggleStandaloneStepCompletion(recipeId, sectionIndex, stepIndex)
        }
    }

    fun resetRecipeSteps() {
        val viewer = _extra.value
        val recipeId = viewer.viewingRecipe?.id ?: return
        val planId = viewer.viewingMenuPlanId
        if (planId != null) {
            repository.clearMenuPlanRecipeProgress(planId, recipeId)
        } else {
            repository.clearStandaloneRecipeProgress(recipeId)
        }
    }

    fun startEditingFromViewer() {
        val recipe = _extra.value.viewingRecipe ?: return
        _extra.update {
            it.copy(
                viewingRecipe = null,
                recipeViewerBackStack = emptyList(),
                editingRecipe = recipe,
                hadRecipePhotoWhenEditorOpened = repository.hadRecipeImageWhenOpeningEditor(recipe),
            )
        }
    }

    // ── Recipe editing ────────────────────────────────────────────────────────

    fun openRecipeEditor(recipe: Recipe) = _extra.update {
        it.copy(
            editingRecipe = recipe,
            hadRecipePhotoWhenEditorOpened = repository.hadRecipeImageWhenOpeningEditor(recipe),
        )
    }

    fun dismissRecipeEditor() {
        val extra = _extra.value
        _extra.update {
            it.copy(
                editingRecipe = null,
                viewingRecipe = extra.editingRecipe,
                hadRecipePhotoWhenEditorOpened = false,
            )
        }
    }

    fun updateEditingRecipe(recipe: Recipe) = _extra.update { it.copy(editingRecipe = recipe) }

    fun saveEditingRecipe() {
        val extraBefore = _extra.value
        val recipe = extraBefore.editingRecipe ?: return
        val trimmed = recipe.copy(
            name = recipe.name.trim(),
            description = recipe.description.trim(),
            courseType = recipe.courseType.trim(),
            durability = recipe.durability.trim(),
            nutritionFacts = recipe.nutritionFacts.trim(),
            tips = recipe.tips,
            ingredientSections = recipe.ingredientSections.map { s ->
                s.copy(
                    title = s.title.trim(),
                    ingredients = s.ingredients.map { i ->
                        i.copy(
                            name = i.name.trim().capitalizeIngredientFirstLetter(),
                            quantity = i.quantity.trim(),
                            unit = i.unit.trim()
                        )
                    }
                )
            },
            instructionSections = recipe.instructionSections.map { s ->
                s.copy(title = s.title.trim(), steps = s.steps.map { it.trim() })
            },
        )
        if (trimmed.name.isBlank() || trimmed.courseType.isBlank()) return
        val validIds = repository.recipes.value.map { it.id }.toSet()
        val linked = trimmed.linkedRecipeIds
            .filter { it != trimmed.id && it in validIds }
            .distinct()
        val toSave = trimmed.copy(linkedRecipeIds = linked)
        val clearRecipeImageOnServer = extraBefore.hadRecipePhotoWhenEditorOpened &&
            toSave.imageUrl.isNullOrBlank() &&
            !repository.hasLocalRecipePhoto(toSave.id)
        viewModelScope.launch {
            val merged = repository.updateRecipe(toSave, clearRecipeImageOnServer = clearRecipeImageOnServer)
            _extra.update {
                it.copy(
                    editingRecipe = null,
                    viewingRecipe = merged,
                    hadRecipePhotoWhenEditorOpened = false,
                )
            }
        }
    }

    fun addIngredientSection() {
        val recipe = _extra.value.editingRecipe ?: return
        _extra.update {
            it.copy(
                editingRecipe = recipe.copy(
                    ingredientSections = recipe.ingredientSections + IngredientSection()
                )
            )
        }
    }

    fun removeIngredientSection(index: Int) {
        val recipe = _extra.value.editingRecipe ?: return
        _extra.update {
            it.copy(
                editingRecipe = recipe.copy(
                ingredientSections = recipe.ingredientSections.filterIndexed { i, _ -> i != index }
            ))
        }
    }

    fun updateIngredientSectionTitle(sectionIndex: Int, title: String) {
        val recipe = _extra.value.editingRecipe ?: return
        _extra.update {
            it.copy(
                editingRecipe = recipe.copy(
                ingredientSections = recipe.ingredientSections.mapIndexed { i, s ->
                    if (i == sectionIndex) s.copy(title = title) else s
                }
            ))
        }
    }

    fun addIngredient(sectionIndex: Int) {
        val recipe = _extra.value.editingRecipe ?: return
        _extra.update {
            it.copy(
                editingRecipe = recipe.copy(
                ingredientSections = recipe.ingredientSections.mapIndexed { i, s ->
                    if (i == sectionIndex) s.copy(ingredients = s.ingredients + Ingredient()) else s
                }
            ))
        }
    }

    fun removeIngredient(sectionIndex: Int, ingredientIndex: Int) {
        val recipe = _extra.value.editingRecipe ?: return
        _extra.update {
            it.copy(
                editingRecipe = recipe.copy(
                ingredientSections = recipe.ingredientSections.mapIndexed { i, s ->
                    if (i == sectionIndex) s.copy(
                        ingredients = s.ingredients.filterIndexed { j, _ -> j != ingredientIndex }
                    ) else s
                }
            ))
        }
    }

    fun updateIngredient(sectionIndex: Int, ingredientIndex: Int, ingredient: Ingredient) {
        val recipe = _extra.value.editingRecipe ?: return
        _extra.update {
            it.copy(
                editingRecipe = recipe.copy(
                ingredientSections = recipe.ingredientSections.mapIndexed { i, s ->
                    if (i == sectionIndex) s.copy(
                        ingredients = s.ingredients.mapIndexed { j, ing ->
                            if (j == ingredientIndex) ingredient else ing
                        }
                    ) else s
                }
            ))
        }
    }

    fun reorderIngredients(newSections: List<dk.joachim.shopping.data.IngredientSection>) {
        val recipe = _extra.value.editingRecipe ?: return
        _extra.update {
            it.copy(editingRecipe = recipe.copy(ingredientSections = newSections))
        }
    }

    fun reorderInstructions(newSections: List<dk.joachim.shopping.data.InstructionSection>) {
        val recipe = _extra.value.editingRecipe ?: return
        _extra.update {
            it.copy(editingRecipe = recipe.copy(instructionSections = newSections))
        }
    }

    fun addInstructionSection() {
        val recipe = _extra.value.editingRecipe ?: return
        _extra.update {
            it.copy(
                editingRecipe = recipe.copy(
                    instructionSections = recipe.instructionSections + InstructionSection()
                )
            )
        }
    }

    fun removeInstructionSection(index: Int) {
        val recipe = _extra.value.editingRecipe ?: return
        _extra.update {
            it.copy(
                editingRecipe = recipe.copy(
                instructionSections = recipe.instructionSections.filterIndexed { i, _ -> i != index }
            ))
        }
    }

    fun updateInstructionSectionTitle(sectionIndex: Int, title: String) {
        val recipe = _extra.value.editingRecipe ?: return
        _extra.update {
            it.copy(
                editingRecipe = recipe.copy(
                instructionSections = recipe.instructionSections.mapIndexed { i, s ->
                    if (i == sectionIndex) s.copy(title = title) else s
                }
            ))
        }
    }

    fun addInstructionStep(sectionIndex: Int) {
        val recipe = _extra.value.editingRecipe ?: return
        _extra.update {
            it.copy(
                editingRecipe = recipe.copy(
                instructionSections = recipe.instructionSections.mapIndexed { i, s ->
                    if (i == sectionIndex) s.copy(steps = s.steps + "") else s
                }
            ))
        }
    }

    fun removeInstructionStep(sectionIndex: Int, stepIndex: Int) {
        val recipe = _extra.value.editingRecipe ?: return
        _extra.update {
            it.copy(
                editingRecipe = recipe.copy(
                instructionSections = recipe.instructionSections.mapIndexed { i, s ->
                    if (i == sectionIndex) s.copy(
                        steps = s.steps.filterIndexed { j, _ -> j != stepIndex }
                    ) else s
                }
            ))
        }
    }

    fun updateInstructionStep(sectionIndex: Int, stepIndex: Int, text: String) {
        val recipe = _extra.value.editingRecipe ?: return
        _extra.update {
            it.copy(
                editingRecipe = recipe.copy(
                instructionSections = recipe.instructionSections.mapIndexed { i, s ->
                    if (i == sectionIndex) s.copy(
                        steps = s.steps.mapIndexed { j, step -> if (j == stepIndex) text else step }
                    ) else s
                }
            ))
        }
    }

    // ── Plan ↔ Recipe linking ─────────────────────────────────────────────────

    fun addRecipeToMenuPlan(planId: String, recipeId: String) =
        repository.addRecipeToMenuPlan(planId, recipeId)

    fun setMenuPlanPinned(planId: String, pinned: Boolean) =
        repository.setMenuPlanPinned(planId, pinned)

    fun setRecipePinned(recipeId: String, pinned: Boolean) =
        repository.setRecipePinned(recipeId, pinned)

    fun createMenuPlanAndAddRecipe(planName: String, recipeId: String) {
        val planId = repository.addMenuPlan(planName.trim())
        repository.addRecipeToMenuPlan(planId, recipeId)
        _extra.update {
            it.copy(
                viewingRecipe = null,
                viewingMenuPlanId = null,
                recipeViewerBackStack = emptyList(),
                expandedPlanId = planId,
                searchQuery = "",
                recipeCourseTypeFilter = null,
                recipeSearchFieldFocused = false,
            )
        }
        _clearRecipeSearchFocus.tryEmit(Unit)
        recordVisit(planKey(planId))
        repository.saveLastExpandedMenuPlanId(planId)
    }

    fun requestRemoveRecipeFromMenuPlan(planId: String, recipeId: String) {
        val plan = repository.menuPlans.value.firstOrNull { it.id == planId } ?: return
        val recipe = repository.recipes.value.firstOrNull { it.id == recipeId } ?: return
        _extra.update {
            it.copy(
                pendingRemoveRecipeFromPlan = PendingRemoveRecipeFromPlan(
                    planId = planId,
                    planName = plan.name,
                    recipeId = recipeId,
                    recipeName = recipe.name,
                ),
            )
        }
    }

    fun dismissRemoveRecipeFromMenuPlanDialog() =
        _extra.update { it.copy(pendingRemoveRecipeFromPlan = null) }

    fun confirmRemoveRecipeFromMenuPlan() {
        val pending = _extra.value.pendingRemoveRecipeFromPlan ?: return
        _extra.update { it.copy(pendingRemoveRecipeFromPlan = null) }
        repository.removeRecipeFromMenuPlan(pending.planId, pending.recipeId)
    }

    fun updateMenuPlan(planId: String, name: String, servings: Int) =
        repository.updateMenuPlan(planId, name, servings = servings)

    fun togglePlanExpanded(planId: String) {
        if (_extra.value.expandedPlanId != planId) recordVisit(planKey(planId))
        _extra.update {
            val next = if (it.expandedPlanId == planId) null else planId
            repository.saveLastExpandedMenuPlanId(next)
            it.copy(expandedPlanId = next)
        }
    }
}

private val knownUnits = listOf(
    "dl", "ml", "cl", "l", "g", "kg",
    "tsk", "spsk", "stk",
    "fed", "bundt", "dåse", "dåser",
    "pk", "pakke", "pakker", "pose", "poser",
    "glas", "skive", "skiver", "knivspids", "nip",
    "tb", "tbsp", "tsp", "cup", "cups", "oz", "lb", "lbs",
)

private val quantityRegex = Regex("""^([\d.,/]+\s*[½⅓¼⅔¾]?|[½⅓¼⅔¾])""")
private val unitRegex = Regex(
    "^(${knownUnits.joinToString("|")})\\.?\\b\\s*",
    RegexOption.IGNORE_CASE,
)

private fun parseIngredientLine(line: String): Ingredient? {
    val trimmed = line.trim()
    if (trimmed.isBlank()) return null

    val qtyMatch = quantityRegex.find(trimmed)
    val quantity = qtyMatch?.value?.trim().orEmpty()
    val afterQty =
        if (qtyMatch != null) trimmed.substring(qtyMatch.range.last + 1).trim() else trimmed

    val unitMatch = unitRegex.find(afterQty)
    val unit = unitMatch?.groupValues?.get(1)?.trim().orEmpty()
    val name =
        if (unitMatch != null) afterQty.substring(unitMatch.range.last + 1).trim() else afterQty

    if (name.isBlank() && quantity.isBlank()) return null
    return Ingredient(name = name.capitalizeIngredientFirstLetter(), quantity = quantity, unit = unit)
}

private fun parseIngredients(text: String): List<IngredientSection> {
    val sections = mutableListOf<IngredientSection>()
    var currentTitle = ""
    var currentIngredients = mutableListOf<Ingredient>()
    for (line in text.lines()) {
        val trimmed = line.trim()
        if (trimmed.startsWith("#")) {
            if (currentIngredients.isNotEmpty()) {
                sections.add(IngredientSection(title = currentTitle, ingredients = currentIngredients.toList()))
            }
            currentTitle = trimmed.removePrefix("#").trim()
            currentIngredients = mutableListOf()
        } else {
            parseIngredientLine(trimmed)?.let { currentIngredients.add(it) }
        }
    }
    if (currentIngredients.isNotEmpty()) {
        sections.add(IngredientSection(title = currentTitle, ingredients = currentIngredients.toList()))
    }
    return sections
}

private fun parseInstructions(text: String): List<InstructionSection> {
    val sections = mutableListOf<InstructionSection>()
    var currentTitle = ""
    var currentSteps = mutableListOf<String>()
    for (line in text.lines()) {
        val trimmed = line.trim()
        if (trimmed.startsWith("#")) {
            if (currentSteps.isNotEmpty()) {
                sections.add(InstructionSection(title = currentTitle, steps = currentSteps.toList()))
            }
            currentTitle = trimmed.removePrefix("#").trim()
            currentSteps = mutableListOf()
        } else if (trimmed.isNotBlank()) {
            currentSteps.add(trimmed)
        }
    }
    if (currentSteps.isNotEmpty()) {
        sections.add(InstructionSection(title = currentTitle, steps = currentSteps.toList()))
    }
    return sections
}


internal fun planKey(id: String) = "plan_$id"
internal fun pinnedKey(id: String) = "pinned_$id"
