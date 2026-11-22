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

    // Test sorting by name (alphabetical order).
    @Test
    fun sortByNameSortsAlphabetically() {
        val items = listOf(
            Item(id = 1, name = "Zebra Paper", quantity = 10, minimumQuantity = 5),
            Item(id = 2, name = "Ink Cartridges", quantity = 2, minimumQuantity = 3),
            Item(id = 3, name = "Apple Clips", quantity = 15, minimumQuantity = 5)
        )

        val sorted = InventoryRules.sortItems(items, InventorySortMode.NAME)

        assertEquals(3, sorted.size)
        assertEquals("Apple Clips", sorted[0].name)
        assertEquals("Ink Cartridges", sorted[1].name)
        assertEquals("Zebra Paper", sorted[2].name)
    }

    // Test sorting by quantity (lowest quantity first).
    @Test
    fun sortByQuantitySortsAscending() {
        val items = listOf(
            Item(id = 1, name = "Paper", quantity = 10, minimumQuantity = 5),
            Item(id = 2, name = "Ink", quantity = 2, minimumQuantity = 3),
            Item(id = 3, name = "Boxes", quantity = 5, minimumQuantity = 4)
        )

        val sorted = InventoryRules.sortItems(items, InventorySortMode.QUANTITY)

        assertEquals(3, sorted.size)
        assertEquals("Ink", sorted[0].name)       // qty 2
        assertEquals("Boxes", sorted[1].name)     // qty 5
        assertEquals("Paper", sorted[2].name)     // qty 10
    }

    // Test urgency sort prioritizes out-of-stock items first.
    @Test
    fun sortByUrgencyPrioritizesOutOfStock() {
        val items = listOf(
            Item(id = 1, name = "Paper", quantity = 10, minimumQuantity = 5),
            Item(id = 2, name = "Ink", quantity = 0, minimumQuantity = 3),
            Item(id = 3, name = "Boxes", quantity = 2, minimumQuantity = 4)
        )

        val sorted = InventoryRules.sortItems(items, InventorySortMode.URGENCY)

        assertEquals(3, sorted.size)
        assertEquals("Ink", sorted[0].name)       // OUT_OF_STOCK
        assertEquals("Boxes", sorted[1].name)     // LOW_STOCK
        assertEquals("Paper", sorted[2].name)     // IN_STOCK
    }

    // Test that urgency sort sorts by shortage within the same status.
    @Test
    fun sortByUrgencySortsByShortageWithinStatus() {
        val items = listOf(
            Item(id = 1, name = "Tape", quantity = 1, minimumQuantity = 5),     // LOW_STOCK, shortage 4
            Item(id = 2, name = "Clips", quantity = 2, minimumQuantity = 3),    // LOW_STOCK, shortage 1
            Item(id = 3, name = "Paper", quantity = 3, minimumQuantity = 3)     // LOW_STOCK, shortage 0 (at minimum)
        )

        val sorted = InventoryRules.sortItems(items, InventorySortMode.URGENCY)

        assertEquals(3, sorted.size)
        assertEquals("Tape", sorted[0].name)      // shortage 4 (most urgent)
        assertEquals("Clips", sorted[1].name)     // shortage 1
        assertEquals("Paper", sorted[2].name)     // shortage 0 (at minimum, but LOW_STOCK)
    }

    // Test that urgency sort sorts by name within same status and shortage.
    @Test
    fun sortByUrgencySortsByNameWithinStatusAndShortage() {
        val items = listOf(
            Item(id = 1, name = "Zebra Tape", quantity = 2, minimumQuantity = 5),
            Item(id = 2, name = "Apple Tape", quantity = 2, minimumQuantity = 5),
            Item(id = 3, name = "Monkey Tape", quantity = 2, minimumQuantity = 5)
        )

        val sorted = InventoryRules.sortItems(items, InventorySortMode.URGENCY)

        assertEquals(3, sorted.size)
        assertEquals("Apple Tape", sorted[0].name)    // A comes first
        assertEquals("Monkey Tape", sorted[1].name)   // M comes next
        assertEquals("Zebra Tape", sorted[2].name)    // Z comes last
    }

    // Test sorting with a mix of statuses and shortages.
    @Test
    fun sortByUrgencySortsComplexMixture() {
        val items = listOf(
            Item(id = 1, name = "Printer Paper", quantity = 20, minimumQuantity = 10),  // IN_STOCK
            Item(id = 2, name = "Ink Cartridges", quantity = 3, minimumQuantity = 5),   // LOW_STOCK, shortage 2
            Item(id = 3, name = "Shipping Boxes", quantity = 0, minimumQuantity = 10),  // OUT_OF_STOCK, shortage 10
            Item(id = 4, name = "Packing Tape", quantity = 1, minimumQuantity = 5),     // LOW_STOCK, shortage 4
            Item(id = 5, name = "Envelopes", quantity = 0, minimumQuantity = 2),        // OUT_OF_STOCK, shortage 2
            Item(id = 6, name = "Staples", quantity = 500, minimumQuantity = 100)       // IN_STOCK
        )

        val sorted = InventoryRules.sortItems(items, InventorySortMode.URGENCY)

        assertEquals(6, sorted.size)
        // Out-of-stock items first, sorted by shortage (descending):
        assertEquals("Shipping Boxes", sorted[0].name)  // OUT_OF_STOCK, shortage 10
        assertEquals("Envelopes", sorted[1].name)       // OUT_OF_STOCK, shortage 2
        // Low-stock items next, sorted by shortage (descending):
        assertEquals("Packing Tape", sorted[2].name)    // LOW_STOCK, shortage 4
        assertEquals("Ink Cartridges", sorted[3].name)  // LOW_STOCK, shortage 2
        // In-stock items last, sorted by name:
        assertEquals("Printer Paper", sorted[4].name)   // IN_STOCK
        assertEquals("Staples", sorted[5].name)         // IN_STOCK
    }

    // Test that sorting an empty list returns empty.
    @Test
    fun sortingEmptyListReturnsEmpty() {
        val empty = emptyList<Item>()

        assertEquals(empty, InventoryRules.sortItems(empty, InventorySortMode.NAME))
        assertEquals(empty, InventoryRules.sortItems(empty, InventorySortMode.QUANTITY))
        assertEquals(empty, InventoryRules.sortItems(empty, InventorySortMode.URGENCY))
    }

    // Test that sorting a single-item list returns that item.
    @Test
    fun sortingSingleItemReturnsThatItem() {
        val single = listOf(Item(id = 1, name = "Paper", quantity = 5, minimumQuantity = 2))

        assertEquals(single, InventoryRules.sortItems(single, InventorySortMode.NAME))
        assertEquals(single, InventoryRules.sortItems(single, InventorySortMode.QUANTITY))
        assertEquals(single, InventoryRules.sortItems(single, InventorySortMode.URGENCY))
    }

    // Test that sorting twice gives the same result.
    @Test
    fun sortingIsIdempotent() {
        val items = listOf(
            Item(id = 1, name = "Paper", quantity = 10, minimumQuantity = 5),
            Item(id = 2, name = "Ink", quantity = 2, minimumQuantity = 3),
            Item(id = 3, name = "Boxes", quantity = 5, minimumQuantity = 4)
        )

        val firstSort = InventoryRules.sortItems(items, InventorySortMode.URGENCY)
        val secondSort = InventoryRules.sortItems(firstSort, InventorySortMode.URGENCY)

        assertEquals(firstSort, secondSort)
    }

    // Test shortage calculation.
    @Test
    fun shortageCalculatesCorrectly() {
        // Item at exactly the minimum: low-stock, but shortage is 0
        val atMinimum = Item(id = 1, name = "Paper", quantity = 5, minimumQuantity = 5)
        assertEquals(0, InventoryRules.shortage(atMinimum))

        // Item below minimum: shortage is the difference
        val below = Item(id = 2, name = "Ink", quantity = 2, minimumQuantity = 5)
        assertEquals(3, InventoryRules.shortage(below))

        // Item above minimum: shortage should be 0
        val above = Item(id = 3, name = "Boxes", quantity = 10, minimumQuantity = 5)
        assertEquals(0, InventoryRules.shortage(above))

        // Out-of-stock item: shortage is the full minimum
        val outOfStock = Item(id = 4, name = "Tape", quantity = 0, minimumQuantity = 5)
        assertEquals(5, InventoryRules.shortage(outOfStock))
    }

    // Compare the combined pipeline with separate filtering and sorting.
    @Test
    fun combinedPipelineMatchesFilteringThenSortingForEveryMode() {
        val items = listOf(
            Item(1, "Paper", 0, 5),
            Item(2, "paper clips", 2, 5),
            Item(3, "PAPER", 5, 5),
            Item(4, "Paper", 8, 2),
            Item(5, "Ink", 0, 0),
            Item(6, "Paper", 0, 5),
            Item(7, "Tape", Int.MAX_VALUE, Int.MAX_VALUE)
        )
        val queries = listOf("", "  PAPER  ", "ink", "missing")

        for (query in queries) {
            for (filter in InventoryFilter.values()) {
                for (sortMode in InventorySortMode.values()) {
                    val filtered = InventoryRules.filterItems(items, query, filter)
                    val expected = when (sortMode) {
                        InventorySortMode.NAME -> filtered.sortedBy { it.name }
                        InventorySortMode.QUANTITY -> filtered.sortedBy { it.quantity }
                        InventorySortMode.URGENCY -> filtered.sortedWith(
                            compareBy<Item> {
                                when (InventoryRules.status(it)) {
                                    InventoryStatus.OUT_OF_STOCK -> 0
                                    InventoryStatus.LOW_STOCK -> 1
                                    InventoryStatus.IN_STOCK -> 2
                                }
                            }.thenByDescending { InventoryRules.shortage(it) }.thenBy { it.name }
                        )
                    }
                    assertEquals(
                        "query=$query, filter=$filter, sort=$sortMode",
                        expected,
                        InventoryRules.filterAndSortItems(items, query, filter, sortMode)
                    )
                }
            }
        }
    }

    // Equal urgency keys should keep the items in their original order.
    @Test
    fun urgencySortPreservesInputOrderForEqualKeys() {
        val items = listOf(
            Item(2, "Paper", 0, 5),
            Item(1, "Paper", 0, 5),
            Item(3, "Paper", 0, 5)
        )
        assertEquals(items, InventoryRules.sortItems(items, InventorySortMode.URGENCY))
        assertEquals(
            items,
            InventoryRules.filterAndSortItems(items, "paper", InventoryFilter.OUT_OF_STOCK, InventorySortMode.URGENCY)
        )
    }
}