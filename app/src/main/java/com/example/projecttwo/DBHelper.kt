package com.example.projecttwo

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DBHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "inventory_app.db"
        const val DATABASE_VERSION = 2

        // Users table and column names.
        const val TABLE_USERS = "users"
        const val COL_USER_ID = "id"
        const val COL_USERNAME = "username"
        const val COL_PASSWORD = "password"

        // Items table and column names.
        const val TABLE_ITEMS = "items"
        const val COL_ITEM_ID = "id"
        const val COL_ITEM_NAME = "name"
        const val COL_ITEM_QTY = "quantity"
        const val COL_ITEM_MIN_QTY = "minimum_quantity"
        const val COL_ITEM_USER_ID = "user_id" // link items to users
    }

    override fun onCreate(db: SQLiteDatabase) {
        // Create the account and inventory tables.
        val createUsers = """
            CREATE TABLE $TABLE_USERS (
                $COL_USER_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_USERNAME TEXT UNIQUE,
                $COL_PASSWORD TEXT
            );
        """.trimIndent()

        val createItems = """
            CREATE TABLE $TABLE_ITEMS (
                $COL_ITEM_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_ITEM_NAME TEXT,
                $COL_ITEM_QTY INTEGER,
                $COL_ITEM_MIN_QTY INTEGER NOT NULL DEFAULT 0,
                $COL_ITEM_USER_ID INTEGER
            );
        """.trimIndent()

        db.execSQL(createUsers)
        db.execSQL(createItems)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Add the minimum-stock value without removing existing items.
        if (oldVersion < 2) {
            db.execSQL(
                "ALTER TABLE $TABLE_ITEMS ADD COLUMN $COL_ITEM_MIN_QTY INTEGER NOT NULL DEFAULT 0"
            )
        }
    }

    // Create a user account and report whether it was added.
    fun createUser(username: String, password: String): Boolean {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COL_USERNAME, username)
            put(COL_PASSWORD, password)
        }
        val id = db.insert(TABLE_USERS, null, cv)
        return id != -1L
    }

    // Check whether the supplied credentials match a saved account.
    fun checkUser(username: String, password: String): Boolean {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_USERS,
            arrayOf(COL_USER_ID),
            "$COL_USERNAME = ? AND $COL_PASSWORD = ?",
            arrayOf(username, password),
            null, null, null
        )
        val exists = cursor.count > 0
        cursor.close()
        return exists
    }

    // Check whether a username is already in use.
    fun userExists(username: String): Boolean {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_USERS, arrayOf(COL_USER_ID),
            "$COL_USERNAME = ?", arrayOf(username),
            null, null, null
        )
        val exists = cursor.count > 0
        cursor.close()
        return exists
    }

    // Return the account ID needed to scope inventory operations.
    fun getUserId(username: String): Int? {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_USERS,
            arrayOf(COL_USER_ID),
            "$COL_USERNAME = ?",
            arrayOf(username),
            null, null, null
        )
        val id = if (cursor.moveToFirst()) cursor.getInt(cursor.getColumnIndexOrThrow(COL_USER_ID)) else null
        cursor.close()
        return id
    }

    // Add an item and associate it with its owner.
    fun insertItem(name: String, quantity: Int, minimumQuantity: Int, userId: Int): Long {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COL_ITEM_NAME, name)
            put(COL_ITEM_QTY, quantity)
            put(COL_ITEM_MIN_QTY, minimumQuantity)
            put(COL_ITEM_USER_ID, userId)
        }
        return db.insert(TABLE_ITEMS, null, cv)
    }

    // Update an item only when it belongs to the given user.
    fun updateItem(id: Int, name: String, quantity: Int, minimumQuantity: Int, userId: Int): Int {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COL_ITEM_NAME, name)
            put(COL_ITEM_QTY, quantity)
            put(COL_ITEM_MIN_QTY, minimumQuantity)
        }
        return db.update(
            TABLE_ITEMS,
            cv,
            "$COL_ITEM_ID = ? AND $COL_ITEM_USER_ID = ?",
            arrayOf(id.toString(), userId.toString())
        )
    }

    // Change only an item's current quantity.
    fun updateItemQuantity(id: Int, quantity: Int, userId: Int): Int {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COL_ITEM_QTY, quantity)
        }
        return db.update(
            TABLE_ITEMS,
            cv,
            "$COL_ITEM_ID = ? AND $COL_ITEM_USER_ID = ?",
            arrayOf(id.toString(), userId.toString())
        )
    }

    // Delete an item only when it belongs to the given user.
    fun deleteItem(id: Int, userId: Int): Int {
        val db = writableDatabase
        return db.delete(
            TABLE_ITEMS,
            "$COL_ITEM_ID = ? AND $COL_ITEM_USER_ID = ?",
            arrayOf(id.toString(), userId.toString())
        )
    }

    // Load the active user's items in name order.
    fun getAllItemsForUser(userId: Int): List<Item> {
        val list = mutableListOf<Item>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_ITEMS,
            null,
            "$COL_ITEM_USER_ID = ?",
            arrayOf(userId.toString()),
            null, null,
            "$COL_ITEM_NAME ASC"
        )
        cursor.use {
            if (it.moveToFirst()) {
                do {
                    list.add(it.toItem())
                } while (it.moveToNext())
            }
        }
        return list
    }

    // Load one item while checking both its ID and owner.
    fun getItemById(id: Int, userId: Int): Item? {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_ITEMS,
            null,
            "$COL_ITEM_ID = ? AND $COL_ITEM_USER_ID = ?",
            arrayOf(id.toString(), userId.toString()),
            null,
            null,
            null
        )
        val item = cursor.use {
            if (it.moveToFirst()) it.toItem() else null
        }
        return item
    }

    // Convert the current database row into the app's item model.
    private fun android.database.Cursor.toItem(): Item {
        return Item(
            id = getInt(getColumnIndexOrThrow(COL_ITEM_ID)),
            name = getString(getColumnIndexOrThrow(COL_ITEM_NAME)),
            quantity = getInt(getColumnIndexOrThrow(COL_ITEM_QTY)),
            minimumQuantity = getInt(getColumnIndexOrThrow(COL_ITEM_MIN_QTY))
        )
    }
}
