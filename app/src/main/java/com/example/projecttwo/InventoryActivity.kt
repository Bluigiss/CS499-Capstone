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
    private var selectedFilter = InventoryFilter.ALL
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

        recyclerView = findViewById(R.id.recyclerViewInventory)
        recyclerView.layoutManager = GridLayoutManager(this, 1)

        inventoryFilter.adapter = ArrayAdapter.createFromResource(
            this,
            R.array.inventory_filters,
            android.R.layout.simple_spinner_item
        ).also { spinnerAdapter ->
            spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        // Refilter the list whenever the selected stock status changes.
        inventoryFilter.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                selectedFilter = InventoryFilter.values()[position]
                refreshVisibleItems()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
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
                if (item.quantity == Int.MAX_VALUE) {
                    showOperationFailed()
                } else if (repository.updateQuantity(item, item.quantity + 1, userId)) {
                    updateItem(item.copy(quantity = item.quantity + 1))
                } else {
                    showOperationFailed()
                }
            },
            onDecrease = { item ->
                if (item.quantity > 0) {
                    if (repository.updateQuantity(item, item.quantity - 1, userId)) {
                        updateItem(item.copy(quantity = item.quantity - 1))
                    } else {
                        showOperationFailed()
                    }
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
            onEdit = { item ->
                startActivity(
                    Intent(this, AddEditItemActivity::class.java)
                        .putExtra("userId", userId)
                        .putExtra("itemId", item.id)
                )
            }
        )

        recyclerView.adapter = adapter

        findViewById<Button>(R.id.btnAddItem).setOnClickListener {
            val intent = Intent(this, AddEditItemActivity::class.java)
            intent.putExtra("userId", userId)
            startActivity(intent)
        }

    }

    override fun onResume() {
        super.onResume()
        loadItemsFromDB()
    }

    override fun onDestroy() {
        repository.close()
        super.onDestroy()
    }

    // Refresh the list and summary when returning to this screen.
    private fun loadItemsFromDB() {
        items.clear()
        items.addAll(repository.getItemsForUser(userId))
        refreshInventory()
    }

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

    // Apply the current search text and stock filter to all loaded items.
    private fun refreshVisibleItems() {
        if (!::adapter.isInitialized) return
        adapter.replaceItems(
            InventoryRules.filterItems(
                items,
                searchField.text.toString(),
                selectedFilter
            )
        )
    }

    // Summarize all inventory items, including those hidden by search or filters.
    private fun updateInventorySummary() {
        val lowStockCount = items.count { InventoryRules.status(it) == InventoryStatus.LOW_STOCK }
        val outOfStockCount = items.count { InventoryRules.status(it) == InventoryStatus.OUT_OF_STOCK }
        inventorySummary.text = getString(
            R.string.inventory_summary,
            items.size,
            lowStockCount + outOfStockCount,
            lowStockCount,
            outOfStockCount
        )
    }

    private fun showOperationFailed() {
        Toast.makeText(this, R.string.inventory_operation_failed, Toast.LENGTH_SHORT).show()
    }
}
