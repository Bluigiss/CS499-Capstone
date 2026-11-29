package com.example.projecttwo

import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log

// Keeps inventory database calls out of the Activities.
class InventoryRepository(context: Context) {
    private val database = DBHelper(context.applicationContext)

    private companion object {
        const val TAG = "InventoryRepository"
    }

    // Read inventory records for the active user.
    fun getItemsForUser(userId: Int): List<Item> = database.getAllItemsForUser(userId)

    // Read items that have reached their minimum stock for the active user.
    fun getLowStockItemsForUser(userId: Int): List<Item> =
        database.getLowStockItemsForUser(userId)

    // Look up one item without allowing access to another user's record.
    fun getItem(itemId: Int, userId: Int): Item? = database.getItemById(itemId, userId)

    // Validate and save a new or existing item.
    fun saveItem(
        itemId: Int?,
        name: String,
        quantity: Int,
        minimumQuantity: Int,
        userId: Int
    ): Boolean {
        if (userId < 0 || InventoryRules.validate(name, quantity, minimumQuantity) != null) {
            return false
        }

        return try {
            if (itemId == null) {
                database.insertItem(name.trim(), quantity, minimumQuantity, userId) != -1L
            } else {
                database.updateItem(itemId, name.trim(), quantity, minimumQuantity, userId) == 1
            }
        } catch (exception: SQLiteException) {
            Log.e(TAG, "Could not save inventory item", exception)
            false
        }
    }

    // Apply inventory actions while keeping writes scoped to the user.
    fun updateQuantity(item: Item, quantity: Int, userId: Int): Boolean {
        if (userId < 0 || quantity < 0) return false
        return try {
            database.updateItemQuantity(item.id, quantity, userId) == 1
        } catch (exception: SQLiteException) {
            Log.e(TAG, "Could not update inventory quantity", exception)
            false
        }
    }

    // Delete only the active user's item and log database failures.
    fun deleteItem(itemId: Int, userId: Int): Boolean {
        if (userId < 0) return false
        return try {
            database.deleteItem(itemId, userId) == 1
        } catch (exception: SQLiteException) {
            Log.e(TAG, "Could not delete inventory item", exception)
            false
        }
    }

    // Release the database helper when its owner Activity is finished.
    fun close() {
        database.close()
    }
}
