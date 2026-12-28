package dk.joachim.shopping.ui.screens

import dk.joachim.shopping.ui.theme.SeasonalBackground
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import dk.joachim.shopping.ui.theme.LocalThemeSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.toColorInt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dk.joachim.shopping.R
import dk.joachim.shopping.data.CatalogItem
import dk.joachim.shopping.data.GroceryItem
import dk.joachim.shopping.data.forShop
import dk.joachim.shopping.data.Shop
import dk.joachim.shopping.data.UserCategory
import dk.joachim.shopping.data.WEEKDAYS
import dk.joachim.shopping.data.dateToWeekdayAbbr
import dk.joachim.shopping.data.isFutureWeekday
import dk.joachim.shopping.data.weekdayNameToNextDate
import dk.joachim.shopping.data.toShopIds
import dk.joachim.shopping.data.toShopSelection
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Item is in the Andet bucket: real “Andet” category or unknown category id (shown as Andet). */
private fun itemIsInAndetBucketForEditing(item: GroceryItem, userCategories: List<UserCategory>): Boolean {
    if (userCategories.isEmpty()) return false
    val resolved = userCategories.firstOrNull { it.id == item.category }
    return when {
        resolved != null -> resolved.name.contains("Andet", ignoreCase = true)
        else -> item.category.isNotBlank()
    }
}

private fun String.toColor(): Color = try {
    Color(this.toColorInt())
} catch (_: Exception) {
    Color.Gray
}

@Suppress("FunctionNaming")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroceryListScreen(
    viewModel: GroceryListViewModel = viewModel(),
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val list = uiState.list
    val items = list?.items ?: emptyList()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val context = LocalContext.current
    var showCalculator by rememberSaveable { mutableStateOf(false) }
    BackHandler { onNavigateBack() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refresh(showSpinner = false)
    }

    val bursts = remember(list?.id) { mutableStateListOf<BurstEvent>() }
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = list?.name ?: "",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Tilbage",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    if (list != null) {
                        IconButton(onClick = { showCalculator = true }) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = stringResource(R.string.calculator_open)
                            )
                        }
                        IconButton(onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("mobilepay://"))
                                )
                            }
                        }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_vipps_smile),
                                contentDescription = "Åbn MobilePay",
                                tint = if (LocalThemeSpec.current.useDarkPalette(isSystemInDarkTheme())) Color.White else Color.Black,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        var overflowExpanded by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { overflowExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Mere"
                                )
                            }
                            DropdownMenu(
                                expanded = overflowExpanded,
                                onDismissRequest = { overflowExpanded = false }
                            ) {
                                listOf(
                                    "eTilbudsavis" to "https://etilbudsavis.dk/soeg",
                                    "Rema 1000" to "https://rema1000.dk/avis",
                                    "365 Discount" to "https://365discount.coop.dk/365avis/",
                                    "Netto" to "https://netto.dk/netto-avisen",
                                    "Føtex" to "https://www.foetex.dk/foetex-avis/",
                                    "Bilka" to "https://www.bilka.dk/bilkaavisen/",
                                ).forEach { (label, url) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            overflowExpanded = false
                                            try {
                                                val intent =
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                        .addCategory(Intent.CATEGORY_BROWSABLE)
                                                context.startActivity(intent)
                                            } catch (_: ActivityNotFoundException) {
                                                Toast.makeText(
                                                    context,
                                                    "$label er ikke installeret",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                )
            )
        }, floatingActionButton = {
            FloatingActionButton(
                onClick = viewModel::showAddItemDialog,
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_item))
            }
        }
    ) { paddingValues ->
        SeasonalBackground(paddingValues, hasFab = true)
        val shopIds = remember(items) { items.flatMap { it.supermarket.toShopIds() }.distinct() }
        var selectedShop by rememberSaveable(list?.id) { mutableStateOf<String?>(null) }
        val shopId = selectedShop?.takeIf { it in shopIds }
        LaunchedEffect(shopIds, selectedShop) {
            if (shopId == null) selectedShop = null
        }
        val visibleItems = remember(items, shopId) { items.forShop(shopId) }
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier.fillMaxSize().padding(paddingValues),
        ) {
            if (items.isEmpty()) {
                EmptyState(
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                GroceryItemList(
                    items = visibleItems,
                    existingItems = items,
                    shopId = shopId,
                    shopIds = shopIds,
                    onShopSelected = { selectedShop = it },
                    userCategories = uiState.userCategories,
                    catalogItems = uiState.catalogItems,
                    shops = uiState.shops,
                    itemAddedCount = uiState.itemAddedCount,
                    initialSyncDone = uiState.initialSyncDone,
                    onToggle = { item ->
                        viewModel.toggleItem(item.id)
                        val emojis = item.completionEmojis()
                        if (emojis.isNotEmpty()) bursts.add(BurstEvent(emojis))
                    },
                    onDelete = viewModel::deleteItem,
                    onRemoveAllChecked = { viewModel.deleteCheckedItems(shopId) },
                    onUpdateName = viewModel::updateItemName,
                    onUpdateWeekday = viewModel::updateItemWeekday,
                    onUpdatePrice = viewModel::updateItemPrice,
                    onUpdateSupermarket = viewModel::updateItemSupermarket,
                    onAdjustQuantity = viewModel::adjustItemQuantity,
                    onSetQuantity = viewModel::setItemQuantity,
                    onUpdateComment = viewModel::updateItemComment,
                    onUpdateCategory = viewModel::updateItemCategory,
                    contentPadding = PaddingValues(0.dp),
                )
            }
        }
    }

    bursts.forEach { burst ->
        key(burst) {
            CompletionBurst(burst.emojis) { bursts.remove(burst) }
        }
    }

    if (showCalculator) {
        var calculator by rememberSaveable { mutableStateOf(CalculatorState()) }
        CalculatorDialog(
            calculator = calculator,
            onCalculatorChange = { calculator = it },
            onDismiss = { showCalculator = false }
        )
    }

    if (uiState.showAddItemDialog) {
        AddGroceryItemDialog(
            name = uiState.newItemName,
            quantity = uiState.newItemQuantity,
            category = uiState.newItemCategory,
            weekday = uiState.newItemWeekday,
            price = uiState.newItemPrice,
            supermarket = uiState.newItemSupermarket,
            userCategories = uiState.userCategories,
            shops = uiState.shops,
            existingItems = items,
            catalogItems = uiState.catalogItems,
            itemAddedCount = uiState.itemAddedCount,
            onNameChange = viewModel::updateNewItemName,
            onQuantityChange = viewModel::updateNewItemQuantity,
            onCategoryChange = viewModel::updateNewItemCategory,
            onWeekdayChange = viewModel::updateNewItemWeekday,
            onPriceChange = viewModel::updateNewItemPrice,
            onSupermarketChange = viewModel::updateNewItemSupermarket,
            onFillFromSuggestion = viewModel::fillFromSuggestion,
            onFillFromCatalogSuggestion = viewModel::fillFromCatalogSuggestion,
            onConfirm = viewModel::addItem,
            onDismiss = viewModel::dismissAddItemDialog
        )
    }

}

@Composable
private fun GroceryShopFilter(
    shopIds: List<String>,
    shops: List<Shop>,
    selectedId: String?,
    onOpen: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val allShops = stringResource(R.string.all_shops)
    val names = shops.associate { it.id to it.name }
    Box(Modifier.padding(horizontal = 8.dp)) {
        TextButton(onClick = {
            onOpen()
            expanded = true
        }) {
            Icon(Icons.Default.Store, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(selectedId?.let { names[it] ?: it } ?: allShops)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val options = listOf(null) + shopIds.sortedBy { names[it] ?: it }
            options.forEach { id ->
                DropdownMenuItem(
                    text = {
                        Text(
                            id?.let { names[it] ?: it } ?: allShops,
                            fontWeight = if (id == selectedId) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(id)
                    },
                )
            }
        }
    }
}

@Composable
private fun GroceryItemList(
    shopIds: List<String>,
    onShopSelected: (String?) -> Unit,
    existingItems: List<GroceryItem>,
    shopId: String?,
    catalogItems: List<CatalogItem>,
    items: List<GroceryItem>,
    userCategories: List<UserCategory>,
    shops: List<Shop>,
    itemAddedCount: Int,
    initialSyncDone: Boolean,
    onToggle: (GroceryItem) -> Unit,
    onDelete: (String) -> Unit,
    onRemoveAllChecked: () -> Unit,
    onUpdateName: (String, String) -> Unit,
    onUpdateWeekday: (String, String?) -> Unit,
    onUpdatePrice: (String, String?) -> Unit,
    onUpdateSupermarket: (String, String?) -> Unit,
    onAdjustQuantity: (String, Int) -> Unit,
    onSetQuantity: (String, String) -> Unit,
    onUpdateComment: (String, String?) -> Unit,
    onUpdateCategory: (String, String) -> Unit,
    contentPadding: PaddingValues
) {
    val unchecked = items.filter { !it.isChecked }
    val checked = items.filter { it.isChecked }.sortedByDescending { it.checkedAt }

    val futureItems = unchecked.filter { it.weekday != null && isFutureWeekday(it.weekday) }
    val currentItems = unchecked.filter { it.weekday == null || !isFutureWeekday(it.weekday) }

    // Build an order map: categoryId → position. Unknown IDs sort to the end.
    val categoryOrder = userCategories.mapIndexed { i, c -> c.id to i }.toMap()
    val categoryMap = userCategories.associateBy { it.id }
    val grouped: Map<String, List<GroceryItem>> = currentItems
        .sortedWith(
            compareBy(
                { categoryOrder[it.category] ?: Int.MAX_VALUE },
                { it.name }
            ))
        .groupBy { it.category }

    var checkedSectionExpanded by rememberSaveable { mutableStateOf(false) }
    var futureItemsExpanded by rememberSaveable { mutableStateOf(false) }
    var scrollToFutureItemId by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    var handledInitialSync by rememberSaveable { mutableStateOf(false) }
    var filterIntroduced by rememberSaveable { mutableStateOf(false) }
    var handledItemAddedCount by rememberSaveable { mutableIntStateOf(0) }
    var previousShopId by remember { mutableStateOf(shopId) }
    LaunchedEffect(shopId) {
        if (previousShopId != shopId) listState.scrollToItem(0)
        previousShopId = shopId
    }
    LaunchedEffect(initialSyncDone) {
        if (initialSyncDone && !handledInitialSync && !filterIntroduced) {
            handledInitialSync = true
            listState.scrollToItem(0)
        }
    }
    LaunchedEffect(itemAddedCount) {
        val itemWasAdded = itemAddedCount > handledItemAddedCount
        handledItemAddedCount = itemAddedCount
        if (itemWasAdded) listState.animateScrollToItem(0)
    }

    val showShopFilter = shopIds.isNotEmpty()
    LaunchedEffect(showShopFilter) {
        if (showShopFilter && !filterIntroduced) {
            delay(800)
            val shouldScroll = !filterIntroduced && !listState.canScrollBackward && !listState.isScrollInProgress
            filterIntroduced = true
            if (shouldScroll) listState.animateScrollToItem(1)
        }
    }
    // Leave just enough room for the first content row to reach the top on short lists.
    val minimumBottomPadding by remember(listState) {
        derivedStateOf {
            val layout = listState.layoutInfo
            val rows = layout.visibleItemsInfo
            val first = rows.firstOrNull { it.index == 1 }
            val last = rows.lastOrNull()
            if (first != null && last != null && last.index == layout.totalItemsCount - 1) {
                val contentHeight = last.offset + last.size - first.offset
                (layout.viewportEndOffset - contentHeight).coerceAtLeast(0)
            } else 0
        }
    }
    val bottomPadding = contentPadding.calculateBottomPadding() + 80.dp
    LaunchedEffect(scrollToFutureItemId, futureItems, showShopFilter) {
        val targetId = scrollToFutureItemId ?: return@LaunchedEffect
        val targetIndexInFuture = futureItems.indexOfFirst { it.id == targetId }
        if (targetIndexInFuture < 0) return@LaunchedEffect
        futureItemsExpanded = true
        val filterRows = if (showShopFilter) 1 else 0
        val futureHeaderIndex = filterRows + grouped.entries.sumOf { 2 + it.value.size }
        val targetIndex = futureHeaderIndex + 1 + targetIndexInFuture
        snapshotFlow { listState.layoutInfo.totalItemsCount }
            .first { it > targetIndex }
        listState.animateScrollToItem(targetIndex)
        scrollToFutureItemId = null
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = if (showShopFilter) {
                maxOf(bottomPadding, with(LocalDensity.current) { minimumBottomPadding.toDp() })
            } else bottomPadding
        ),
    ) {
        if (showShopFilter) {
            item(key = "shop_filter") {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    GroceryShopFilter(
                        shopIds, shops, shopId,
                        onOpen = { filterIntroduced = true },
                        onSelect = onShopSelected,
                    )
                }
            }
        }

        // ── Active items grouped by category ──────────────────────────────
        grouped.forEach { (categoryId, categoryItems) ->
            val userCategory = categoryMap[categoryId]
            item(key = "header_$categoryId") {
                CategoryHeader(
                    name = userCategory?.name
                        ?: if (categoryId.isBlank()) "Uden kategori" else "Andet",
                )
            }
            itemsIndexed(categoryItems, key = { _, it -> it.id }) { index, item ->
                GroceryItemCard(
                    catalogItems = catalogItems,
                    existingItems = existingItems,
                    item = item,
                    userCategories = userCategories,
                    shops = shops,
                    isFirst = index == 0,
                    isLast = index == categoryItems.lastIndex,
                    onToggle = { onToggle(item) },
                    onDelete = { onDelete(item.id) },
                    onUpdateName = { onUpdateName(item.id, it) },
                    onUpdateWeekday = { weekday ->
                        onUpdateWeekday(item.id, weekday)
                        if (weekday != null && isFutureWeekday(weekday)) {
                            scrollToFutureItemId = item.id
                        }
                    },
                    onUpdatePrice = { onUpdatePrice(item.id, it) },
                    onUpdateSupermarket = { onUpdateSupermarket(item.id, it) },
                    onAdjustQuantity = { onAdjustQuantity(item.id, it) },
                    onSetQuantity = { onSetQuantity(item.id, it) },
                    onUpdateComment = { onUpdateComment(item.id, it) },
                    onUpdateCategory = { catId -> onUpdateCategory(item.id, catId) },
                )
            }
            item(key = "spacer_$categoryId") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        // ── Future items section ──────────────────────────────────────────
        if (futureItems.isNotEmpty()) {
            item(key = "future_header") {
                FutureSectionHeader(
                    count = futureItems.size,
                    expanded = futureItemsExpanded,
                    onToggleExpanded = { futureItemsExpanded = !futureItemsExpanded }
                )
            }
            if (futureItemsExpanded) {
                itemsIndexed(futureItems, key = { _, it -> it.id }) { index, item ->
                    GroceryItemCard(
                        catalogItems = catalogItems,
                        existingItems = existingItems,
                        item = item,
                        userCategories = userCategories,
                        shops = shops,
                        isFirst = index == 0,
                        isLast = index == futureItems.lastIndex,
                        onToggle = { onToggle(item) },
                        onDelete = { onDelete(item.id) },
                        onUpdateName = { onUpdateName(item.id, it) },
                        onUpdateWeekday = { onUpdateWeekday(item.id, it) },
                        onUpdatePrice = { onUpdatePrice(item.id, it) },
                        onUpdateSupermarket = { onUpdateSupermarket(item.id, it) },
                        onAdjustQuantity = { onAdjustQuantity(item.id, it) },
                        onSetQuantity = { onSetQuantity(item.id, it) },
                        onUpdateComment = { onUpdateComment(item.id, it) },
                        onUpdateCategory = { catId -> onUpdateCategory(item.id, catId) },
                        isFuture = true,
                    )
                }
            }
        }

        // ── Checked / completed section ───────────────────────────────────
        if (checked.isNotEmpty()) {
            item(key = "checked_header") {
                CompletedSectionHeader(
                    count = checked.size,
                    expanded = checkedSectionExpanded,
                    onToggleExpanded = { checkedSectionExpanded = !checkedSectionExpanded },
                    onRemoveAll = onRemoveAllChecked
                )
            }
            if (checkedSectionExpanded) {
                itemsIndexed(checked, key = { _, it -> it.id }) { index, item ->
                    GroceryItemCard(
                        catalogItems = catalogItems,
                        existingItems = existingItems,
                        item = item,
                        userCategories = userCategories,
                        shops = shops,
                        isFirst = index == 0,
                        isLast = index == checked.lastIndex,
                        onToggle = { onToggle(item) },
                        onDelete = { onDelete(item.id) },
                        onUpdateName = { onUpdateName(item.id, it) },
                        onUpdateWeekday = { weekday ->
                            onUpdateWeekday(item.id, weekday)
                            if (weekday != null && isFutureWeekday(weekday)) {
                                scrollToFutureItemId = item.id
                            }
                        },
                        onUpdatePrice = { onUpdatePrice(item.id, it) },
                        onUpdateSupermarket = { onUpdateSupermarket(item.id, it) },
                        onAdjustQuantity = { onAdjustQuantity(item.id, it) },
                        onSetQuantity = { onSetQuantity(item.id, it) },
                        onUpdateComment = { onUpdateComment(item.id, it) },
                        onUpdateCategory = { catId -> onUpdateCategory(item.id, catId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CompletedSectionHeader(
    count: Int,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onRemoveAll: () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 0f else -90f,
        label = "completed_chevron"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outlineVariant
        )
        TextButton(
            onClick = onToggleExpanded,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = "Afkrydset ($count)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(chevronRotation)
            )
        }
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outlineVariant
        )
        if (expanded) {
            TextButton(
                onClick = onRemoveAll,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Fjern alle",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun FutureSectionHeader(
    count: Int,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 0f else -90f,
        label = "future_chevron"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outlineVariant
        )
        TextButton(
            onClick = onToggleExpanded,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = if (expanded) "Skjul kommende varer" else "Du har $count kommende varer",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Skjul" else "Vis",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(chevronRotation)
            )
        }
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
private fun CategoryHeader(name: String) {
    Text(
        text = name,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun GroceryItemCard(
    catalogItems: List<CatalogItem>,
    existingItems: List<GroceryItem>,
    item: GroceryItem,
    userCategories: List<UserCategory>,
    shops: List<Shop>,
    isFirst: Boolean,
    isLast: Boolean,
    isFuture: Boolean = false,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onUpdateName: (String) -> Unit,
    onUpdateWeekday: (String?) -> Unit,
    onUpdatePrice: (String?) -> Unit,
    onUpdateSupermarket: (String?) -> Unit,
    onAdjustQuantity: (Int) -> Unit,
    onSetQuantity: (String) -> Unit,
    onUpdateComment: (String?) -> Unit,
    onUpdateCategory: (String) -> Unit,
) {
    var showDetailsDialog by remember { mutableStateOf(false) }
    var showQuantityControls by rememberSaveable(item.id) { mutableStateOf(false) }
    var interactionTick by remember { mutableStateOf(0) }

    LaunchedEffect(interactionTick) {
        if (showQuantityControls) {
            delay(2_000)
            showQuantityControls = false
        }
    }

    val backgroundColor by animateColorAsState(
        targetValue = if (item.isChecked)
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        else
            MaterialTheme.colorScheme.surface,
        label = "card_bg"
    )

    val haptic = LocalHapticFeedback.current
    val contentAlpha = if (item.isChecked) 0.4f else 1f

    val cornerRadius = 12.dp
    val shape = RoundedCornerShape(
        topStart = if (isFirst) cornerRadius else 0.dp,
        topEnd = if (isFirst) cornerRadius else 0.dp,
        bottomStart = if (isLast) cornerRadius else 0.dp,
        bottomEnd = if (isLast) cornerRadius else 0.dp,
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        elevation = CardDefaults.cardElevation(defaultElevation = if (item.isChecked) 0.dp else 0.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {
                        if (!item.isChecked) {
                            showQuantityControls = !showQuantityControls
                            if (showQuantityControls) interactionTick++
                        }
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggle()
                    }
                )
                .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = item.isChecked, onCheckedChange = { onToggle() })

            Column(modifier = Modifier.weight(1f)) {
                val textColor = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
                val textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.name,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (item.isChecked) FontWeight.Normal else FontWeight.Medium,
                        textDecoration = textDecoration,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.quantity != "1") {
                        GroceryQuantityBadge(item.quantity, contentAlpha, textDecoration)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    item.supermarket.toShopIds().forEach { shopId ->
                        val shop = shops.firstOrNull { it.id == shopId }
                        val bgColor = shop?.backgroundColor?.toColor()
                        val fgColor = (shop?.foregroundColor?.toColor() ?: Color.White)
                        DetailPill(
                            icon = {},
                            label = shop?.name ?: "Special",
                            alpha = contentAlpha,
                            backgroundColor = bgColor?.copy(alpha = contentAlpha * 0.9f),
                            contentColor = fgColor.copy(alpha = contentAlpha),
                        )
                    }
                    item.weekday?.let { day ->
                        if (isFuture) {
                            DetailPill(
                                icon = {
                                    Icon(
                                        Icons.Default.CalendarToday,
                                        null,
                                        modifier = Modifier.size(10.dp)
                                    )
                                },
                                label = dateToWeekdayAbbr(day),
                                alpha = contentAlpha,
                                backgroundColor = backgroundColor,
                                textStyle = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    item.price?.let { price ->
                        DetailPill(
                            icon = { },
                            label = "$price kr.",
                            alpha = contentAlpha,
                            backgroundColor = backgroundColor,
                            textStyle = MaterialTheme.typography.labelMedium,
                        )
                    }
                    item.comment?.let { comment ->
                        DetailPill(
                            icon = {
                                Icon(
                                    Icons.Default.Notes,
                                    null,
                                    modifier = Modifier.size(10.dp)
                                )
                            },
                            label = comment,
                            alpha = contentAlpha,
                            backgroundColor = backgroundColor,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            if (!item.isChecked) {
                AnimatedVisibility(visible = showQuantityControls) {
                    Row {
                        IconButton(
                            onClick = { onAdjustQuantity(-1); interactionTick++ },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Decrease quantity",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { onAdjustQuantity(1); interactionTick++ },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Increase quantity",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            } else {
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete ${item.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (!item.isChecked) {
                IconButton(
                    onClick = { showDetailsDialog = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Detaljer",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        if (!isLast) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }

    if (showDetailsDialog) {
        ItemDetailsDialog(
            catalogItems = catalogItems,
            existingItems = existingItems,
            item = item,
            userCategories = userCategories,
            shops = shops,
            onUpdateName = onUpdateName,
            onAdjustQuantity = onAdjustQuantity,
            onSetQuantity = onSetQuantity,
            onUpdateWeekday = onUpdateWeekday,
            onUpdatePrice = onUpdatePrice,
            onUpdateSupermarket = onUpdateSupermarket,
            onUpdateComment = onUpdateComment,
            onUpdateCategory = onUpdateCategory,
            onDismiss = { showDetailsDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShopSelectorField(
    value: String?,
    shops: List<Shop>,
    onValueChange: (String?) -> Unit,
) {
    var showSelector by rememberSaveable { mutableStateOf(false) }
    var pendingIds by rememberSaveable { mutableStateOf(value.toShopIds()) }
    val selectedIds = value.toShopIds()

    ExposedDropdownMenuBox(
        expanded = showSelector,
        onExpandedChange = {
            pendingIds = selectedIds
            showSelector = it
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedIds.joinToString(", ") { id ->
                shops.firstOrNull { it.id == id }?.name ?: id
            },
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.shops)) },
            leadingIcon = { Icon(Icons.Default.Store, contentDescription = null) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showSelector) },
            modifier = Modifier.fillMaxWidth().menuAnchor(),
            textStyle = MaterialTheme.typography.bodyMedium,
        )
    }

    if (showSelector) {
        AlertDialog(
            onDismissRequest = { showSelector = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.shops), modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        onValueChange(pendingIds.toShopSelection())
                        showSelector = false
                    }) {
                        Text(stringResource(R.string.done))
                    }
                }
            },
            text = {
                Column {
                    TextButton(
                        onClick = { pendingIds = emptyList() },
                        enabled = pendingIds.isNotEmpty(),
                    ) {
                        Text(stringResource(R.string.clear_shops))
                    }
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        itemsIndexed(shops, key = { _, shop -> shop.id }) { _, shop ->
                            val selected = shop.id in pendingIds
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    onValueChange((pendingIds + shop.id).toShopSelection())
                                    showSelector = false
                                },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Checkbox(
                                    checked = selected,
                                    onCheckedChange = { checked ->
                                        pendingIds = if (checked) pendingIds + shop.id
                                        else pendingIds - shop.id
                                    },
                                )
                                Box(
                                    modifier = Modifier.size(12.dp).clip(CircleShape)
                                        .background(shop.backgroundColor.toColor())
                                )
                                Text(shop.name, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = {},
        )
    }
}

internal data class GrocerySuggestion(
    val catalog: CatalogItem?,
    val listItem: GroceryItem?,
) {
    val name = catalog?.name ?: requireNotNull(listItem).name
    val categoryId = catalog?.category ?: listItem?.category
    val quantity = listItem?.takeUnless { it.isChecked }?.quantity?.ifBlank { "1" }
}

internal fun grocerySuggestions(
    query: String,
    catalog: List<CatalogItem>,
    items: List<GroceryItem>,
): List<GrocerySuggestion> {
    val term = query.trim()
    if (term.isEmpty()) return emptyList()
    val matches = items.filter { it.name.contains(term, ignoreCase = true) }
        .sortedBy { it.isChecked }
        .distinctBy { it.name.trim().lowercase() }
    val byName = matches.associateBy { it.name.trim().lowercase() }
    val catalogMatches = catalog.asSequence()
        .filter { it.name.contains(term, ignoreCase = true) }
        .map { GrocerySuggestion(it, byName[it.name.trim().lowercase()]) }
    return (catalogMatches + matches.asSequence().map { GrocerySuggestion(null, it) })
        .distinctBy { it.name.trim().lowercase() }
        .take(6).toList()
}

@Composable
private fun GroceryQuantityBadge(
    quantity: String,
    contentAlpha: Float = 1f,
    textDecoration: TextDecoration = TextDecoration.None,
) {
    Box(
        modifier = Modifier
            .widthIn(min = 24.dp, max = 96.dp)
            .heightIn(min = 24.dp)
            .background(
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f * contentAlpha),
                shape = RoundedCornerShape(6.dp),
            )
            .padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = quantity,
            style = MaterialTheme.typography.labelMedium,
            textDecoration = textDecoration,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun GrocerySuggestionRow(
    suggestion: GrocerySuggestion,
    categories: List<UserCategory>,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = suggestion.name,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    suggestion.quantity?.let { GroceryQuantityBadge(it) }
                }
                categories.firstOrNull { it.id == suggestion.categoryId }?.let {
                    Text(it.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        onClick = onClick,
    )
}

private fun Modifier.clearNameOnLongPress(enabled: Boolean, onClear: () -> Unit): Modifier = composed {
    if (!enabled) return@composed this
    val clear by rememberUpdatedState(onClear)
    val haptic = LocalHapticFeedback.current
    semantics {
        onLongClick(label = "Ryd navn") {
            clear()
            true
        }
    }.pointerInput(Unit) {
        awaitEachGesture {
            // Observe before text selection, leaving taps and scrolling to the field.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val cancelled = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull() ?: break
                    if (!change.pressed || change.id != down.id ||
                        (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                    ) break
                }
                true
            }
            if (cancelled == null) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                clear()
            }
        }
    }
}

private fun Modifier.dismissOnDoubleTap(onDismiss: () -> Unit): Modifier = composed {
    val focusManager = LocalFocusManager.current
    val dismiss by rememberUpdatedState(onDismiss)
    pointerInput(focusManager) {
        detectTapGestures(
            onTap = { focusManager.clearFocus() },
            onDoubleTap = { dismiss() },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemDetailsDialog(
    catalogItems: List<CatalogItem>,
    existingItems: List<GroceryItem>,
    item: GroceryItem,
    userCategories: List<UserCategory>,
    shops: List<Shop>,
    onUpdateName: (String) -> Unit,
    onAdjustQuantity: (Int) -> Unit,
    onSetQuantity: (String) -> Unit,
    onUpdateWeekday: (String?) -> Unit,
    onUpdatePrice: (String?) -> Unit,
    onUpdateSupermarket: (String?) -> Unit,
    onUpdateComment: (String?) -> Unit,
    onUpdateCategory: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var nameText by remember { mutableStateOf(item.name) }
    var quantityText by remember { mutableStateOf(item.quantity) }
    var priceText by remember { mutableStateOf(item.price ?: "") }
    var commentText by remember { mutableStateOf(item.comment ?: "") }
    var pendingWeekday by remember { mutableStateOf(item.weekday) }
    var pendingSupermarket by remember { mutableStateOf(item.supermarket) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var pendingCategoryId by remember(item.id, item.category) { mutableStateOf(item.category) }

    fun commit() {
        if (nameText.isNotBlank()) onUpdateName(nameText)
        onSetQuantity(quantityText)
        onUpdateWeekday(pendingWeekday)
        onUpdatePrice(priceText.ifBlank { null })
        onUpdateComment(commentText.ifBlank { null })
        onUpdateSupermarket(pendingSupermarket)
        if (itemIsInAndetBucketForEditing(item, userCategories) && pendingCategoryId != item.category) {
            onUpdateCategory(pendingCategoryId)
        }
        onDismiss()
    }

    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.dismissOnDoubleTap(onDismiss),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    modifier = Modifier.padding(top = 2.dp),
                    text = "Rediger vare"
                )
                TextButton(
                    onClick = ::commit,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Gem")
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {

                // ── Name ──────────────────────────────────────────────────
                var expanded by remember { mutableStateOf(false) }
                val suggestions = remember(nameText, catalogItems, existingItems) {
                    grocerySuggestions(nameText, catalogItems, existingItems)
                }
                val showSuggestions = expanded && suggestions.isNotEmpty()
                ExposedDropdownMenuBox(
                    expanded = showSuggestions,
                    onExpandedChange = { expanded = it },
                ) {
                    OutlinedTextField(
                        value = nameText,
                        onValueChange = { value ->
                            nameText = value
                            expanded = value.isNotBlank()
                        },
                        label = { Text("Navn") },
                        leadingIcon = {
                            IconButton(
                                onClick = {
                                    val encoded = Uri.encode(nameText.ifBlank { item.name })
                                    val intent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://etilbudsavis.dk/soeg/$encoded")
                                    )
                                    context.startActivity(intent)
                                }
                            ) {
                                Icon(
                                    modifier = Modifier.size(24.dp),
                                    painter = painterResource(R.drawable.ic_etilbudsavis),
                                    contentDescription = "Søg på eTilbudsavis"
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                            .clearNameOnLongPress(nameText.isNotEmpty()) {
                                expanded = false
                                nameText = ""
                            }
                            .menuAnchor(MenuAnchorType.PrimaryEditable),
                        textStyle = MaterialTheme.typography.bodyMedium,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        )
                    )
                    ExposedDropdownMenu(
                        expanded = showSuggestions,
                        onDismissRequest = { expanded = false },
                    ) {
                        suggestions.forEach { suggestion ->
                            GrocerySuggestionRow(suggestion, userCategories) {
                                nameText = suggestion.name
                                expanded = false
                            }
                        }
                    }
                }

                // ── Category (only when item is under Andet — move to another aisle) ──
                if (itemIsInAndetBucketForEditing(item, userCategories)) {
                    val selectedCategoryLabel = userCategories
                        .firstOrNull { it.id == pendingCategoryId }?.name.orEmpty()
                    ExposedDropdownMenuBox(
                        expanded = categoryDropdownExpanded,
                        onExpandedChange = {
                            categoryDropdownExpanded = if (userCategories.isNotEmpty()) it else false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedTextField(
                            value = selectedCategoryLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.category_required)) },
                            placeholder = {
                                Text(
                                    if (userCategories.isEmpty()) "Opret kategorier under Indstillinger"
                                    else stringResource(R.string.choose_category)
                                )
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryDropdownExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(),
                            textStyle = MaterialTheme.typography.bodyMedium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                        )
                        ExposedDropdownMenu(
                            expanded = categoryDropdownExpanded,
                            onDismissRequest = { categoryDropdownExpanded = false },
                        ) {
                            userCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name) },
                                    onClick = {
                                        pendingCategoryId = cat.id
                                        categoryDropdownExpanded = false
                                    },
                                    trailingIcon = if (cat.id == pendingCategoryId) {
                                        {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else null,
                                )
                            }
                        }
                    }
                }

                // ── Quantity stepper ──────────────────────────────────────
                val qty = quantityText.trimStart().takeWhile { it.isDigit() }.toIntOrNull() ?: 1
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { value -> quantityText = value },
                    label = { Text("Mængde") },
                    leadingIcon = {
                        IconButton(
                            onClick = { if (qty > 1) quantityText = (qty - 1).toString() },
                            enabled = qty > 1
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Decrease quantity",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    trailingIcon = {
                        IconButton(onClick = { quantityText = (qty + 1).toString() }) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Increase quantity",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    )
                )

                // ── Supermarket ───────────────────────────────────────────
                ShopSelectorField(
                    value = pendingSupermarket,
                    shops = shops,
                    onValueChange = { pendingSupermarket = it }
                )

                // ── Price ─────────────────────────────────────────────────
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { value ->
                        priceText = value
                    },
                    label = { Text("Pris") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.LocalOffer,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    )
                )

                // ── Weekday selector ──────────────────────────────────────
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Dag, hvor tilbuddet starter",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WEEKDAYS.forEach { day ->
                        val selected = pendingWeekday?.let { dateToWeekdayAbbr(it) } == day
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable {
                                    pendingWeekday =
                                        if (selected) null else weekdayNameToNextDate(day)
                                }
                        ) {
                            Text(
                                text = day.take(1),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected)
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // ── Comment ───────────────────────────────────────────────
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { value ->
                        commentText = value
                    },
                    label = { Text("Kommentar") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Notes,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    minLines = 1,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    )
                )
            }
        },
        confirmButton = {}
    )
}


@Composable
private fun DetailPill(
    icon: @Composable () -> Unit,
    label: String,
    alpha: Float,
    backgroundColor: Color? = null,
    contentColor: Color? = null,
    textStyle: TextStyle = MaterialTheme.typography.labelSmall,
) {
    val bgColor =
        backgroundColor ?: MaterialTheme.colorScheme.secondaryContainer.copy(alpha = alpha * 1f)
    val fgColor = contentColor ?: MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = alpha)

    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            CompositionLocalProvider(LocalContentColor provides fgColor) {
                icon()
            }
            Text(
                text = label,
                style = textStyle,
                color = fgColor,
                maxLines = 1
            )
        }
    }
}


@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_shark_shopper),
            contentDescription = null,
            tint = if (LocalThemeSpec.current.useDarkPalette(isSystemInDarkTheme())) Color.White else Color(0xFF461264),
            modifier = Modifier.size(160.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Din liste er tom",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Tap + for at tilføje en vare",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddGroceryItemDialog(
    name: String,
    quantity: String,
    category: UserCategory?,
    weekday: String?,
    price: String,
    supermarket: String?,
    userCategories: List<UserCategory>,
    shops: List<Shop>,
    existingItems: List<GroceryItem>,
    catalogItems: List<CatalogItem>,
    itemAddedCount: Int,
    onNameChange: (String) -> Unit,
    onQuantityChange: (String) -> Unit,
    onCategoryChange: (UserCategory) -> Unit,
    onWeekdayChange: (String?) -> Unit,
    onPriceChange: (String) -> Unit,
    onSupermarketChange: (String?) -> Unit,
    onFillFromSuggestion: (GroceryItem) -> Unit,
    onFillFromCatalogSuggestion: (CatalogItem) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var categoryExpanded by remember { mutableStateOf(false) }
    var suggestionsExpanded by remember { mutableStateOf(false) }
    var suggestionDelay by remember { mutableStateOf<Job?>(null) }
    var nameFieldValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(name, selection = TextRange(name.length)))
    }
    val coroutineScope = rememberCoroutineScope()
    var showCloseInsteadOfAdd by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    fun cancelSuggestionDelay() {
        suggestionDelay?.cancel()
        suggestionDelay = null
    }

    val suggestions = remember(name, catalogItems, existingItems) {
        grocerySuggestions(name, catalogItems, existingItems)
    }
    val showSuggestions = suggestionsExpanded && suggestionDelay == null && suggestions.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.dismissOnDoubleTap(onDismiss),
        properties = DialogProperties(dismissOnClickOutside = false),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.add_items))
                val canAdd = name.isNotBlank() && (category != null || userCategories.isEmpty())
                // Keep the same tap target so a second tap closes after adding.
                Button(
                    onClick = {
                        if (showCloseInsteadOfAdd) {
                            onDismiss()
                        } else {
                            onConfirm()
                            showCloseInsteadOfAdd = true
                        }
                    },
                    enabled = showCloseInsteadOfAdd || canAdd,
                    modifier = Modifier.widthIn(min = 88.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(if (showCloseInsteadOfAdd) R.string.close else R.string.add))
                }
            }
        },
        text = {
            val focusManager = LocalFocusManager.current
            val keyboardController = LocalSoftwareKeyboardController.current

            // Focus the name on open. Clear it after a successful add.
            LaunchedEffect(itemAddedCount) {
                if (itemAddedCount == 0) {
                    focusRequester.requestFocus()
                    keyboardController?.show()
                } else {
                    if (nameFieldValue.text != name) {
                        nameFieldValue = TextFieldValue(name, selection = TextRange(name.length))
                    }
                    suggestionsExpanded = false
                    cancelSuggestionDelay()
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {

                // ── Name field with autocomplete ──────────────────────────
                ExposedDropdownMenuBox(
                    expanded = showSuggestions,
                    onExpandedChange = { expanded ->
                        suggestionsExpanded = expanded
                        if (!expanded) cancelSuggestionDelay()
                    }
                ) {
                    OutlinedTextField(
                        value = nameFieldValue,
                        onValueChange = { updatedValue ->
                            val previousName = nameFieldValue.text
                            nameFieldValue = updatedValue
                            val updatedName = updatedValue.text
                            if (updatedName != previousName) {
                                showCloseInsteadOfAdd = false
                                cancelSuggestionDelay()
                                if (updatedName.isNotBlank() && updatedName.length < previousName.length) {
                                    suggestionDelay = coroutineScope.launch {
                                        delay(500)
                                        suggestionDelay = null
                                    }
                                }
                                suggestionsExpanded = updatedName.isNotBlank()
                                onNameChange(updatedName)
                            }
                        },
                        label = { Text(stringResource(R.string.name)) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clearNameOnLongPress(nameFieldValue.text.isNotEmpty()) {
                                suggestionsExpanded = false
                                cancelSuggestionDelay()
                                nameFieldValue = TextFieldValue()
                                onNameChange("")
                            }
                            .menuAnchor()
                            .focusRequester(focusRequester)
                            .onFocusChanged {
                                if (it.isFocused) {
                                    showCloseInsteadOfAdd = false
                                } else {
                                    suggestionsExpanded = false
                                    cancelSuggestionDelay()
                                }
                            }
                    )
                    ExposedDropdownMenu(
                        expanded = showSuggestions,
                        onDismissRequest = { suggestionsExpanded = false }
                    ) {
                        suggestions.forEach { suggestion ->
                            GrocerySuggestionRow(suggestion, userCategories) {
                                nameFieldValue = TextFieldValue(
                                    text = suggestion.name,
                                    selection = TextRange(suggestion.name.length),
                                )
                                suggestion.catalog?.let(onFillFromCatalogSuggestion)
                                    ?: suggestion.listItem?.let(onFillFromSuggestion)
                                suggestionsExpanded = false
                            }
                        }
                    }
                }

                // ── Quantity ──────────────────────────────────────────────
                val qty = quantity.toIntOrNull() ?: 1
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { v ->
                        val filtered = v.filter { it.isDigit() }
                        onQuantityChange(if (filtered.isEmpty()) "1" else filtered)
                    },
                    label = { Text(stringResource(R.string.quantity)) },
                    leadingIcon = {
                        IconButton(
                            onClick = {
                                focusManager.clearFocus()
                                onQuantityChange((qty - 1).coerceAtLeast(1).toString())
                            },
                            enabled = qty > 1
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Decrease quantity",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    trailingIcon = {
                        IconButton(onClick = {
                            focusManager.clearFocus()
                            onQuantityChange((qty + 1).toString())
                        }) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Increase quantity",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // ── Category ──────────────────────────────────────────────
                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = {
                        categoryExpanded = if (userCategories.isNotEmpty()) it else false
                    }
                ) {
                    OutlinedTextField(
                        value = category?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.category_required)) },
                        placeholder = {
                            Text(
                                if (userCategories.isEmpty()) "Opret kategorier under Indstillinger"
                                else stringResource(R.string.choose_category)
                            )
                        },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        userCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    onCategoryChange(cat)
                                    categoryExpanded = false
                                },
                                trailingIcon = if (cat.id == category?.id) ({
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }) else null
                            )
                        }
                    }
                }

                // ── Shop ──────────────────────────────────────────────────
                ShopSelectorField(
                    value = supermarket,
                    shops = shops,
                    onValueChange = onSupermarketChange
                )

                // ── Price ───────────────────────────────────────────────────
                OutlinedTextField(
                    value = price,
                    onValueChange = onPriceChange,
                    label = { Text("Pris") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.LocalOffer,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    )
                )

                // ── Weekday (offer start day) ─────────────────────────────
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Dag, hvor tilbuddet starter",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WEEKDAYS.forEach { day ->
                        val selected = weekday?.let { dateToWeekdayAbbr(it) } == day
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable {
                                    focusManager.clearFocus()
                                    onWeekdayChange(
                                        if (selected) null else weekdayNameToNextDate(day)
                                    )
                                }
                        ) {
                            Text(
                                text = day.take(1),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected)
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )
}
