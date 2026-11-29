package com.example.projecttwo

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.ArrayRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class InventoryActivity : AppCompatActivity() {

    // Screen state and inventory data source.
    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: InventoryAdapter
    private val items = mutableListOf<Item>()
    private val visibleItems = mutableListOf<Item>()
    private lateinit var repository: InventoryRepository
    private lateinit var inventorySummary: TextView
    private lateinit var searchField: EditText
    private lateinit var inventoryFilter: Spinner
    private lateinit var inventorySort: Spinner
    private var selectedFilter = InventoryFilter.ALL
    private var selectedSort = InventorySortMode.URGENCY
    private var userId: Int = -1

    // Set up the inventory list, search, filters, and item actions.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_inventory)

        repository = InventoryRepository(this)
        userId = intent.getIntExtra("userId", -1)
        inventorySummary = findViewById(R.id.txtInventorySummary)
        searchField = findViewById(R.id.inventorySearchField)
        inventoryFilter = findViewById(R.id.inventoryFilter)
        inventorySort = findViewById(R.id.inventorySort)

        recyclerView = findViewById(R.id.recyclerViewInventory)
        recyclerView.layoutManager = GridLayoutManager(this, 1)

        // Spinner choices must stay in the same order as their enum values.
        setupSpinner(inventoryFilter, R.array.inventory_filters) { position ->
            selectedFilter = InventoryFilter.values()[position]
            refreshVisibleItems()
        }
        setupSpinner(inventorySort, R.array.inventory_sort_modes) { position ->
            selectedSort = InventorySortMode.values()[position]
            refreshVisibleItems()
        }

        // Recompute the visible results whenever the search text changes.
        searchField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(text: Editable?) {
                refreshVisibleItems()
            }
        })

        // Send item changes to the repository and refresh the screen after success.
        adapter = InventoryAdapter(
            visibleItems,
            onIncrease = { item ->
                // Avoid overflowing the largest supported quantity.
                if (item.quantity == Int.MAX_VALUE) {
                    showOperationFailed()
                } else {
                    updateItemQuantity(item, item.quantity + 1)
                }
            },
            onDecrease = { item ->
                if (item.quantity > 0) {
                    updateItemQuantity(item, item.quantity - 1)
                }
            },
            onDelete = { item ->
                AlertDialog.Builder(this)
                    .setTitle(R.string.delete_confirmation_title)
                    .setMessage(getString(R.string.delete_confirmation_message, item.name))
                    .setNegativeButton(R.string.btn_cancel, null)
                    .setPositiveButton(R.string.btn_delete) { _, _ ->
                        if (repository.deleteItem(item.id, userId)) {
                            items.removeAll { it.id == item.id }
                            refreshInventory()
                        } else {
                            showOperationFailed()
                        }
                    }
                    .show()
            },
            onEdit = { item -> startAddEditActivity(item.id) }
        )

        recyclerView.adapter = adapter

        findViewById<Button>(R.id.btnAddItem).setOnClickListener {
            startAddEditActivity()
        }

    }

    // Reload inventory so edits made on another screen are reflected.
    override fun onResume() {
        super.onResume()
        loadItemsFromDB()
    }

    // Close the repository's database helper with the Activity.
    override fun onDestroy() {
        repository.close()
        super.onDestroy()
    }

    // Connect a spinner to its labels and selection callback.
    private fun setupSpinner(spinner: Spinner, @ArrayRes choices: Int, onSelected: (Int) -> Unit) {
        spinner.adapter = ArrayAdapter.createFromResource(
            this,
            choices,
            android.R.layout.simple_spinner_item
        ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                onSelected(position)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    // An item ID opens edit mode; without one, the form creates a new item.
    private fun startAddEditActivity(itemId: Int? = null) {
        val intent = Intent(this, AddEditItemActivity::class.java).apply {
            putExtra("userId", userId)
            if (itemId != null) putExtra("itemId", itemId)
        }
        startActivity(intent)
    }

    // Only update the screen after the database accepts the change.
    private fun updateItemQuantity(item: Item, quantity: Int) {
        if (repository.updateQuantity(item, quantity, userId)) {
            updateItem(item.copy(quantity = quantity))
        } else {
            showOperationFailed()
        }
    }

    // Refresh the list and summary when returning to this screen.
    private fun loadItemsFromDB() {
        items.clear()
        items.addAll(repository.getItemsForUser(userId))
        refreshInventory()
    }

    // Replace an item's cached value after a successful quantity update.
    private fun updateItem(updatedItem: Item) {
        val index = items.indexOfFirst { it.id == updatedItem.id }
        if (index != -1) {
            items[index] = updatedItem
            refreshInventory()
        }
    }

    // Refresh the visible list and the counts after inventory changes.
    private fun refreshInventory() {
        refreshVisibleItems()
        updateInventorySummary()
    }

    // Apply the search, stock filter, and sort mode to all loaded items.
    private fun refreshVisibleItems() {
        // Spinner callbacks can arrive before the adapter is set up.
        if (!::adapter.isInitialized) return
        val itemsToFilter = if (selectedFilter == InventoryFilter.LOW_STOCK) {
            repository.getLowStockItemsForUser(userId)
        } else {
            items
        }
        val visible = InventoryRules.filterAndSortItems(
            itemsToFilter,
            searchField.text.toString(),
            selectedFilter,
            selectedSort
        )
        adapter.replaceItems(visible)
    }

    // Summarize all inventory items, including those hidden by search or filters.
    private fun updateInventorySummary() {
        var lowStockCount = 0
        var outOfStockCount = 0
        for (item in items) {
            when (InventoryRules.status(item)) {
                InventoryStatus.LOW_STOCK -> lowStockCount++
                InventoryStatus.OUT_OF_STOCK -> outOfStockCount++
                InventoryStatus.IN_STOCK -> Unit
            }
        }
        inventorySummary.text = getString(
            R.string.inventory_summary,
            items.size,
            lowStockCount + outOfStockCount,
            lowStockCount,
            outOfStockCount
        )
    }

    // Tell the user when a requested inventory change was not saved.
    private fun showOperationFailed() {
        Toast.makeText(this, R.string.inventory_operation_failed, Toast.LENGTH_SHORT).show()
    }
}
