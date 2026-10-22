package com.example.projecttwo

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DBHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "inventory_app.db"
        const val DATABASE_VERSION = 1

        // Users table
        const val TABLE_USERS = "users"
        const val COL_USER_ID = "id"
        const val COL_USERNAME = "username"
        const val COL_PASSWORD = "password"

        // Items table
        const val TABLE_ITEMS = "items"
        const val COL_ITEM_ID = "id"
        const val COL_ITEM_NAME = "name"
        const val COL_ITEM_QTY = "quantity"
        const val COL_ITEM_USER_ID = "user_id" // link items to users
    }

    override fun onCreate(db: SQLiteDatabase) {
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
                $COL_ITEM_USER_ID INTEGER
            );
        """.trimIndent()

        db.execSQL(createUsers)
        db.execSQL(createItems)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_USERS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_ITEMS")
        onCreate(db)
    }

    // --- Users ---
    fun createUser(username: String, password: String): Boolean {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COL_USERNAME, username)
            put(COL_PASSWORD, password)
        }
        val id = db.insert(TABLE_USERS, null, cv)
        return id != -1L
    }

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

    // --- Items CRUD ---
    fun insertItem(name: String, quantity: Int, userId: Int): Long {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COL_ITEM_NAME, name)
            put(COL_ITEM_QTY, quantity)
            put(COL_ITEM_USER_ID, userId)
        }
        return db.insert(TABLE_ITEMS, null, cv)
    }

    fun updateItem(id: Int, name: String, quantity: Int): Int {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COL_ITEM_NAME, name)
            put(COL_ITEM_QTY, quantity)
        }
        return db.update(TABLE_ITEMS, cv, "$COL_ITEM_ID=?", arrayOf(id.toString()))
    }

    fun deleteItem(id: Int): Int {
        val db = writableDatabase
        return db.delete(TABLE_ITEMS, "$COL_ITEM_ID=?", arrayOf(id.toString()))
    }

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
        if (cursor.moveToFirst()) {
            do {
                val id = cursor.getInt(cursor.getColumnIndexOrThrow(COL_ITEM_ID))
                val name = cursor.getString(cursor.getColumnIndexOrThrow(COL_ITEM_NAME))
                val qty = cursor.getInt(cursor.getColumnIndexOrThrow(COL_ITEM_QTY))
                list.add(Item(id, name, qty))
            } while (cursor.moveToNext())
        }
        cursor.close()
        return list
    }

    fun getItemById(id: Int): Item? {
        val db = readableDatabase
        val cursor = db.query(TABLE_ITEMS, null, "$COL_ITEM_ID=?", arrayOf(id.toString()), null, null, null)
        var item: Item? = null
        if (cursor.moveToFirst()) {
            val name = cursor.getString(cursor.getColumnIndexOrThrow(COL_ITEM_NAME))
            val qty = cursor.getInt(cursor.getColumnIndexOrThrow(COL_ITEM_QTY))
            item = Item(id, name, qty)
        }
        cursor.close()
        return item
    }
}
