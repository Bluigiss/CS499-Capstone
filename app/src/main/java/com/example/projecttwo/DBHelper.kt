package com.example.projecttwo

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DBHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "inventory_app.db"
        const val DATABASE_VERSION = 4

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
        private const val INDEX_ITEMS_USER_ID = "index_items_user_id"
        private val ITEM_COLUMNS = arrayOf(
            COL_ITEM_ID,
            COL_ITEM_NAME,
            COL_ITEM_QTY,
            COL_ITEM_MIN_QTY,
            COL_ITEM_USER_ID
        )
    }

    // Enforce valid user references through the schema's foreign-key constraint.
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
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

        db.execSQL(createUsers)
        createItemsTable(db, TABLE_ITEMS)
        createItemsUserIndex(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Add the minimum-stock value while preserving existing inventory.
        if (oldVersion < 2) {
            db.execSQL(
                "ALTER TABLE $TABLE_ITEMS ADD COLUMN $COL_ITEM_MIN_QTY INTEGER NOT NULL DEFAULT 0"
            )
        }

        // Add database validation and convert saved plain-text passwords.
        if (oldVersion < 4) {
            migrateItemsToVersionFour(db)
            migratePasswordsToHashed(db)
        }
    }

    // Create a user account and report whether it was added.
    fun createUser(username: String, password: String): Boolean {
        if (username.isBlank() || password.isEmpty()) return false
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COL_USERNAME, username)
            put(COL_PASSWORD, PasswordHasher.hash(password))
        }
        val id = db.insert(TABLE_USERS, null, cv)
        return id != -1L
    }

    // Check whether the supplied credentials match a saved account.
    fun checkUser(username: String, password: String): Boolean {
        val db = readableDatabase
        return db.query(
            TABLE_USERS,
            arrayOf(COL_PASSWORD),
            "$COL_USERNAME = ?",
            arrayOf(username),
            null, null, null
        ).use { cursor ->
            cursor.moveToFirst() &&
                PasswordHasher.verify(
                    password,
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_PASSWORD)).orEmpty()
                )
        }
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
            ITEM_COLUMNS,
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

    // Load items at or below their minimum stock for one user.
    fun getLowStockItemsForUser(userId: Int): List<Item> {
        val list = mutableListOf<Item>()
        val cursor = readableDatabase.query(
            TABLE_ITEMS,
            ITEM_COLUMNS,
            "$COL_ITEM_USER_ID = ? AND $COL_ITEM_QTY <= $COL_ITEM_MIN_QTY",
            arrayOf(userId.toString()),
            null,
            null,
            "$COL_ITEM_QTY ASC, $COL_ITEM_NAME ASC"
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
            ITEM_COLUMNS,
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

    // Create an items table with required fields and a valid user owner.
    private fun createItemsTable(db: SQLiteDatabase, tableName: String) {
        db.execSQL(
            """
                CREATE TABLE $tableName (
                    $COL_ITEM_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                    $COL_ITEM_NAME TEXT NOT NULL,
                    $COL_ITEM_QTY INTEGER NOT NULL CHECK ($COL_ITEM_QTY >= 0),
                    $COL_ITEM_MIN_QTY INTEGER NOT NULL DEFAULT 0 CHECK ($COL_ITEM_MIN_QTY >= 0),
                    $COL_ITEM_USER_ID INTEGER NOT NULL,
                    CHECK (length(trim($COL_ITEM_NAME)) > 0),
                    FOREIGN KEY ($COL_ITEM_USER_ID) REFERENCES $TABLE_USERS($COL_USER_ID)
                )
            """.trimIndent()
        )
    }

    // Rebuild the table with database-level validation while preserving item IDs and values.
    private fun migrateItemsToVersionFour(db: SQLiteDatabase) {
        val temporaryTable = "${TABLE_ITEMS}_new"
        createItemsTable(db, temporaryTable)
        db.execSQL(
            """
                INSERT INTO $temporaryTable (
                    $COL_ITEM_ID,
                    $COL_ITEM_NAME,
                    $COL_ITEM_QTY,
                    $COL_ITEM_MIN_QTY,
                    $COL_ITEM_USER_ID
                )
                SELECT
                    $COL_ITEM_ID,
                    $COL_ITEM_NAME,
                    $COL_ITEM_QTY,
                    $COL_ITEM_MIN_QTY,
                    $COL_ITEM_USER_ID
                FROM $TABLE_ITEMS
            """.trimIndent()
        )
        db.execSQL("DROP TABLE $TABLE_ITEMS")
        db.execSQL("ALTER TABLE $temporaryTable RENAME TO $TABLE_ITEMS")
        createItemsUserIndex(db)
    }

    // Replace legacy plain-text passwords with salted password hashes.
    private fun migratePasswordsToHashed(db: SQLiteDatabase) {
        val passwords = db.query(
            TABLE_USERS,
            arrayOf(COL_USER_ID, COL_PASSWORD),
            null,
            null,
            null,
            null,
            null
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        cursor.getInt(cursor.getColumnIndexOrThrow(COL_USER_ID)) to
                            cursor.getString(cursor.getColumnIndexOrThrow(COL_PASSWORD))
                    )
                }
            }
        }

        for ((userId, password) in passwords) {
            val values = ContentValues().apply {
                put(COL_PASSWORD, PasswordHasher.hash(password))
            }
            check(
                db.update(
                    TABLE_USERS,
                    values,
                    "$COL_USER_ID = ?",
                    arrayOf(userId.toString())
                ) == 1
            ) { "Could not migrate password for user ID $userId" }
        }
    }

    // Speed up queries that retrieve items by owner.
    private fun createItemsUserIndex(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE INDEX $INDEX_ITEMS_USER_ID ON $TABLE_ITEMS($COL_ITEM_USER_ID)"
        )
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
