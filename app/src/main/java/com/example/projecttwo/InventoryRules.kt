package com.example.projecttwo

// Possible stock states shown on an inventory card.
enum class InventoryStatus {
    IN_STOCK,
    LOW_STOCK,
    OUT_OF_STOCK
}

// Options used to filter the inventory list.
enum class InventoryFilter {
    ALL,
    LOW_STOCK,
    OUT_OF_STOCK
}

// Options used to sort the inventory list.
// Order MUST match inventory_sort_modes string array in strings.xml
enum class InventorySortMode {
    URGENCY,        // Most urgent first (default) - index 0
    NAME,           // Alphabetical by item name - index 1
    QUANTITY        // Lowest quantity first - index 2
}

// Reasons an item form cannot be saved.
enum class InventoryValidationError {
    EMPTY_NAME,
    INVALID_QUANTITY,
    INVALID_MINIMUM_QUANTITY
}

object InventoryRules {
    // Check item input before it reaches the database.
    fun validate(
        name: String,
        quantity: Int,
        minimumQuantity: Int
    ): InventoryValidationError? {
        return when {
            name.isBlank() -> InventoryValidationError.EMPTY_NAME
            quantity < 0 -> InventoryValidationError.INVALID_QUANTITY
            minimumQuantity < 0 -> InventoryValidationError.INVALID_MINIMUM_QUANTITY
            else -> null
        }
    }

    // Classify stock based on the current and minimum quantities.
    fun status(item: Item): InventoryStatus {
        return when {
            item.quantity == 0 -> InventoryStatus.OUT_OF_STOCK
            item.quantity <= item.minimumQuantity -> InventoryStatus.LOW_STOCK
            else -> InventoryStatus.IN_STOCK
        }
    }

    // Calculate the shortage (how far below minimum an item is).
    // Returns 0 if the item is adequately stocked.
    fun shortage(item: Item): Int {
        return if (item.quantity <= item.minimumQuantity) {
            item.minimumQuantity - item.quantity
        } else {
            0
        }
    }

    // Match both the name search and selected stock filter.
    fun filterItems(
        items: List<Item>,
        query: String,
        filter: InventoryFilter
    ): List<Item> {
        val trimmedQuery = query.trim()
        return items.filter { item ->
            item.name.contains(trimmedQuery, ignoreCase = true) &&
                (filter == InventoryFilter.ALL || matchesFilter(status(item), filter))
        }
    }

    fun filterAndSortItems(
        items: List<Item>,
        query: String,
        filter: InventoryFilter,
        sortMode: InventorySortMode
    ): List<Item> {
        // Urgency sorting shares each item's status with the filter.
        if (sortMode == InventorySortMode.URGENCY) {
            return sortByUrgency(items, query.trim(), filter)
        }
        val filteredItems = filterItems(items, query, filter)
        return sortItems(filteredItems, sortMode)
    }

    // Sort items according to the selected mode.
    fun sortItems(items: List<Item>, sortMode: InventorySortMode): List<Item> {
        return when (sortMode) {
            InventorySortMode.NAME -> items.sortedBy { it.name }
            InventorySortMode.QUANTITY -> items.sortedBy { it.quantity }
            InventorySortMode.URGENCY -> sortByUrgency(items, "", InventoryFilter.ALL)
        }
    }

    private fun matchesFilter(status: InventoryStatus, filter: InventoryFilter): Boolean {
        return when (filter) {
            InventoryFilter.ALL -> true
            InventoryFilter.LOW_STOCK -> status == InventoryStatus.LOW_STOCK
            InventoryFilter.OUT_OF_STOCK -> status == InventoryStatus.OUT_OF_STOCK
        }
    }

    private data class UrgencyKey(val item: Item, val priority: Int, val shortage: Int)

    // Compute sort keys once per matching item rather than during each comparison.
    private fun sortByUrgency(items: List<Item>, query: String, filter: InventoryFilter): List<Item> {
        val keys = items.mapNotNull { item ->
            if (!item.name.contains(query, ignoreCase = true)) {
                null
            } else {
                val itemStatus = status(item)
                if (!matchesFilter(itemStatus, filter)) {
                    null
                } else {
                    val priority = when (itemStatus) {
                        InventoryStatus.OUT_OF_STOCK -> 0
                        InventoryStatus.LOW_STOCK -> 1
                        InventoryStatus.IN_STOCK -> 2
                    }
                    UrgencyKey(item, priority, shortage(item))
                }
            }
        }
        // Most urgent status first, then largest shortage, then name.
        return keys.sortedWith(
            compareBy<UrgencyKey> { it.priority }
                .thenByDescending { it.shortage }
                .thenBy { it.item.name }
        ).map { it.item }
    }
}
