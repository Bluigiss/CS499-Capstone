package com.example.projecttwo

import android.content.Context

// Keeps inventory database calls out of the Activities.
class InventoryRepository(context: Context) {
    private val database = DBHelper(context.applicationContext)

    // Read inventory records for the active user.
    fun getItemsForUser(userId: Int): List<Item> = database.getAllItemsForUser(userId)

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

        return if (itemId == null) {
            database.insertItem(name.trim(), quantity, minimumQuantity, userId) != -1L
        } else {
            database.updateItem(itemId, name.trim(), quantity, minimumQuantity, userId) == 1
        }
    }

    // Apply inventory actions while keeping writes scoped to the user.
    fun updateQuantity(item: Item, quantity: Int, userId: Int): Boolean {
        if (userId < 0 || quantity < 0) return false
        return database.updateItemQuantity(item.id, quantity, userId) == 1
    }

    fun deleteItem(itemId: Int, userId: Int): Boolean {
        if (userId < 0) return false
        return database.deleteItem(itemId, userId) == 1
    }

    // Release the database helper when its owner Activity is finished.
    fun close() {
        database.close()
    }
}
