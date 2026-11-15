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

    // Match both the name search and selected stock filter.
    fun filterItems(
        items: List<Item>,
        query: String,
        filter: InventoryFilter
    ): List<Item> {
        return items.filter { item ->
            val matchesQuery = item.name.contains(query.trim(), ignoreCase = true)
            val matchesFilter = when (filter) {
                InventoryFilter.ALL -> true
                InventoryFilter.LOW_STOCK -> status(item) == InventoryStatus.LOW_STOCK
                InventoryFilter.OUT_OF_STOCK -> status(item) == InventoryStatus.OUT_OF_STOCK
            }
            matchesQuery && matchesFilter
        }
    }
}
