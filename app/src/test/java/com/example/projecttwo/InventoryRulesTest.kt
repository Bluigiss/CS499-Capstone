package com.example.projecttwo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InventoryRulesTest {
    // Check the zero, threshold, and above-threshold stock cases.
    @Test
    fun statusClassifiesEmptyAndThresholdItems() {
        assertEquals(
            InventoryStatus.OUT_OF_STOCK,
            InventoryRules.status(Item(id = 1, name = "Paper", quantity = 0, minimumQuantity = 4))
        )
        assertEquals(
            InventoryStatus.LOW_STOCK,
            InventoryRules.status(Item(id = 2, name = "Ink", quantity = 4, minimumQuantity = 4))
        )
        assertEquals(
            InventoryStatus.IN_STOCK,
            InventoryRules.status(Item(id = 3, name = "Boxes", quantity = 5, minimumQuantity = 4))
        )
        assertEquals(
            InventoryStatus.IN_STOCK,
            InventoryRules.status(Item(id = 4, name = "Tape", quantity = 1, minimumQuantity = 0))
        )
    }

    // Check blank names, negative values, and valid zero quantities.
    @Test
    fun validationRequiresNameAndNonnegativeQuantities() {
        assertEquals(
            InventoryValidationError.EMPTY_NAME,
            InventoryRules.validate("  ", 1, 0)
        )
        assertEquals(
            InventoryValidationError.INVALID_QUANTITY,
            InventoryRules.validate("Paper", -1, 0)
        )
        assertEquals(
            InventoryValidationError.INVALID_MINIMUM_QUANTITY,
            InventoryRules.validate("Paper", 1, -1)
        )
        assertNull(InventoryRules.validate("Paper", 0, 0))
    }

    // Verify that a name search and stock filter are applied together.
    @Test
    fun filteringCombinesNameSearchAndStockStatus() {
        val items = listOf(
            Item(id = 1, name = "Printer Paper", quantity = 2, minimumQuantity = 5),
            Item(id = 2, name = "Paper Clips", quantity = 0, minimumQuantity = 2),
            Item(id = 3, name = "Ink", quantity = 8, minimumQuantity = 3)
        )

        assertEquals(
            listOf(items[0], items[1]),
            InventoryRules.filterItems(items, "paper", InventoryFilter.ALL)
        )
        assertEquals(
            listOf(items[0]),
            InventoryRules.filterItems(items, "PAPER", InventoryFilter.LOW_STOCK)
        )
        assertEquals(
            listOf(items[1]),
            InventoryRules.filterItems(items, "paper", InventoryFilter.OUT_OF_STOCK)
        )
        assertEquals(
            items,
            InventoryRules.filterItems(items, "", InventoryFilter.ALL)
        )
    }
}