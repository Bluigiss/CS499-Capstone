package com.example.projecttwo

import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InventoryRepositoryTest {
    private lateinit var context: Context
    private lateinit var appContext: Context
    private lateinit var testDatabaseName: String

    // Redirect the helper to a unique database without touching real inventory.
    @Before
    fun setUp() {
        appContext = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        testDatabaseName = "inventory_test_${UUID.randomUUID()}.db"
        context = object : ContextWrapper(appContext) {
            override fun getApplicationContext(): Context = this

            override fun getDatabasePath(name: String): File {
                require(name == DBHelper.DATABASE_NAME)
                return appContext.getDatabasePath(testDatabaseName)
            }
        }
    }

    // Remove test data after each run.
    @After
    fun tearDown() {
        if (::appContext.isInitialized && ::testDatabaseName.isInitialized) {
            appContext.deleteDatabase(testDatabaseName)
        }
    }

    // Verify item operations stay limited to the owning user.
    @Test
    fun repositorySupportsCrudWithoutCrossingUserBoundaries() {
        val ownerId = createUser("owner")
        val otherUserId = createUser("other")
        val repository = InventoryRepository(context)
        try {
            assertTrue(repository.saveItem(null, "Paper", 4, 2, ownerId))
            val item = repository.getItemsForUser(ownerId).single()

            assertTrue(repository.saveItem(item.id, "Copy paper", 5, 3, ownerId))
            val editedItem = repository.getItem(item.id, ownerId)
            assertNotNull(editedItem)
            assertEquals("Copy paper", editedItem?.name)
            assertEquals(3, editedItem?.minimumQuantity)

            assertTrue(repository.updateQuantity(editedItem!!, 6, ownerId))
            assertEquals(6, repository.getItem(item.id, ownerId)?.quantity)

            assertTrue(repository.getItemsForUser(otherUserId).isEmpty())
            assertFalse(repository.updateQuantity(editedItem, 1, otherUserId))
            assertFalse(repository.deleteItem(item.id, otherUserId))

            assertTrue(repository.deleteItem(item.id, ownerId))
            assertNull(repository.getItem(item.id, ownerId))
        } finally {
            repository.close()
        }
    }

    // Verify low-stock results are user-scoped and ordered by urgency.
    @Test
    fun lowStockQueryReturnsOnlyTheActiveUsersItemsAtOrBelowMinimum() {
        val ownerId = createUser("owner")
        val otherUserId = createUser("other")
        val repository = InventoryRepository(context)
        try {
            assertTrue(repository.saveItem(null, "Out of stock", 0, 5, ownerId))
            assertTrue(repository.saveItem(null, "Zinc", 2, 4, ownerId))
            assertTrue(repository.saveItem(null, "Apple", 2, 5, ownerId))
            assertTrue(repository.saveItem(null, "At minimum", 5, 5, ownerId))
            assertTrue(repository.saveItem(null, "Adequate", 9, 5, ownerId))
            assertTrue(repository.saveItem(null, "Other user's item", 0, 3, otherUserId))

            assertEquals(
                listOf("Out of stock", "Apple", "Zinc", "At minimum"),
                repository.getLowStockItemsForUser(ownerId).map { it.name }
            )
        } finally {
            repository.close()
        }
    }

    // Verify the upgrade adds the default minimum without deleting saved data.
    @Test
    fun upgradePreservesUsersAndItemsAndDefaultsMinimumQuantityToZero() {
        val database = appContext.openOrCreateDatabase(
            testDatabaseName,
            Context.MODE_PRIVATE,
            null
        )
        database.execSQL(
            """
                CREATE TABLE ${DBHelper.TABLE_USERS} (
                    ${DBHelper.COL_USER_ID} INTEGER PRIMARY KEY AUTOINCREMENT,
                    ${DBHelper.COL_USERNAME} TEXT UNIQUE,
                    ${DBHelper.COL_PASSWORD} TEXT
                )
            """.trimIndent()
        )
        database.execSQL(
            """
                CREATE TABLE ${DBHelper.TABLE_ITEMS} (
                    ${DBHelper.COL_ITEM_ID} INTEGER PRIMARY KEY AUTOINCREMENT,
                    ${DBHelper.COL_ITEM_NAME} TEXT,
                    ${DBHelper.COL_ITEM_QTY} INTEGER,
                    ${DBHelper.COL_ITEM_USER_ID} INTEGER
                )
            """.trimIndent()
        )
        database.execSQL(
            "INSERT INTO ${DBHelper.TABLE_USERS} VALUES (17, 'saved-user', 'password')"
        )
        database.execSQL(
            "INSERT INTO ${DBHelper.TABLE_ITEMS} VALUES (23, 'Saved item', 3, 17)"
        )
        database.version = 1
        database.close()

        val helper = DBHelper(context)
        try {
            assertTrue(helper.checkUser("saved-user", "password"))
            assertEquals(17, helper.getUserId("saved-user"))
            assertStoredPasswordIsHashed(helper, 17)

            val savedItem = helper.getAllItemsForUser(17).single()
            assertEquals(23, savedItem.id)
            assertEquals("Saved item", savedItem.name)
            assertEquals(3, savedItem.quantity)
            assertEquals(0, savedItem.minimumQuantity)
        } finally {
            helper.close()
        }
    }

    // Verify version-two data survives the ownership and index migration.
    @Test
    fun versionTwoUpgradePreservesRowsAndAddsItemConstraintsAndIndex() {
        val database = appContext.openOrCreateDatabase(
            testDatabaseName,
            Context.MODE_PRIVATE,
            null
        )
        database.execSQL(
            """
                CREATE TABLE ${DBHelper.TABLE_USERS} (
                    ${DBHelper.COL_USER_ID} INTEGER PRIMARY KEY AUTOINCREMENT,
                    ${DBHelper.COL_USERNAME} TEXT UNIQUE,
                    ${DBHelper.COL_PASSWORD} TEXT
                )
            """.trimIndent()
        )
        database.execSQL(
            """
                CREATE TABLE ${DBHelper.TABLE_ITEMS} (
                    ${DBHelper.COL_ITEM_ID} INTEGER PRIMARY KEY AUTOINCREMENT,
                    ${DBHelper.COL_ITEM_NAME} TEXT,
                    ${DBHelper.COL_ITEM_QTY} INTEGER,
                    ${DBHelper.COL_ITEM_MIN_QTY} INTEGER NOT NULL DEFAULT 0,
                    ${DBHelper.COL_ITEM_USER_ID} INTEGER
                )
            """.trimIndent()
        )
        database.execSQL(
            "INSERT INTO ${DBHelper.TABLE_USERS} VALUES (17, 'saved-user', 'password')"
        )
        database.execSQL(
            "INSERT INTO ${DBHelper.TABLE_ITEMS} VALUES (23, 'Saved item', 3, 5, 17)"
        )
        database.version = 2
        database.close()

        val helper = DBHelper(context)
        try {
            val savedItem = helper.getAllItemsForUser(17).single()
            assertEquals(23, savedItem.id)
            assertEquals("Saved item", savedItem.name)
            assertEquals(3, savedItem.quantity)
            assertEquals(5, savedItem.minimumQuantity)
            assertTrue(helper.checkUser("saved-user", "password"))
            assertStoredPasswordIsHashed(helper, 17)

            assertEquals(-1L, helper.insertItem("Orphan item", 1, 0, userId = 999))

            val invalidItem = ContentValues().apply {
                putNull(DBHelper.COL_ITEM_NAME)
                put(DBHelper.COL_ITEM_QTY, 1)
                put(DBHelper.COL_ITEM_MIN_QTY, 0)
                put(DBHelper.COL_ITEM_USER_ID, 17)
            }
            assertEquals(
                -1L,
                helper.writableDatabase.insert(DBHelper.TABLE_ITEMS, null, invalidItem)
            )
            assertThrows(SQLiteConstraintException::class.java) {
                helper.writableDatabase.execSQL(
                    """
                        INSERT INTO ${DBHelper.TABLE_ITEMS}
                            (${DBHelper.COL_ITEM_NAME}, ${DBHelper.COL_ITEM_QTY},
                             ${DBHelper.COL_ITEM_MIN_QTY}, ${DBHelper.COL_ITEM_USER_ID})
                        VALUES ('   ', 1, 0, 17)
                    """.trimIndent()
                )
            }
            assertThrows(SQLiteConstraintException::class.java) {
                helper.writableDatabase.execSQL(
                    """
                        INSERT INTO ${DBHelper.TABLE_ITEMS}
                            (${DBHelper.COL_ITEM_NAME}, ${DBHelper.COL_ITEM_QTY},
                             ${DBHelper.COL_ITEM_MIN_QTY}, ${DBHelper.COL_ITEM_USER_ID})
                        VALUES ('Invalid quantity', -1, 0, 17)
                    """.trimIndent()
                )
            }
            assertThrows(SQLiteConstraintException::class.java) {
                helper.writableDatabase.execSQL(
                    """
                        INSERT INTO ${DBHelper.TABLE_ITEMS}
                            (${DBHelper.COL_ITEM_NAME}, ${DBHelper.COL_ITEM_QTY},
                             ${DBHelper.COL_ITEM_MIN_QTY}, ${DBHelper.COL_ITEM_USER_ID})
                        VALUES ('Invalid minimum', 1, -1, 17)
                    """.trimIndent()
                )
            }

            val requiredColumns = setOf(
                DBHelper.COL_ITEM_NAME,
                DBHelper.COL_ITEM_QTY,
                DBHelper.COL_ITEM_MIN_QTY,
                DBHelper.COL_ITEM_USER_ID
            )
            val nonNullColumns = mutableSetOf<String>()
            helper.readableDatabase.rawQuery("PRAGMA table_info(${DBHelper.TABLE_ITEMS})", null).use {
                while (it.moveToNext()) {
                    if (it.getInt(it.getColumnIndexOrThrow("notnull")) == 1) {
                        nonNullColumns.add(it.getString(it.getColumnIndexOrThrow("name")))
                    }
                }
            }
            assertTrue(nonNullColumns.containsAll(requiredColumns))

            helper.readableDatabase.rawQuery("PRAGMA foreign_key_list(${DBHelper.TABLE_ITEMS})", null).use {
                assertTrue(it.moveToFirst())
                assertEquals(DBHelper.TABLE_USERS, it.getString(it.getColumnIndexOrThrow("table")))
                assertEquals(DBHelper.COL_ITEM_USER_ID, it.getString(it.getColumnIndexOrThrow("from")))
            }

            helper.readableDatabase.rawQuery("PRAGMA index_list(${DBHelper.TABLE_ITEMS})", null).use {
                var hasUserIndex = false
                while (it.moveToNext()) {
                    if (it.getString(it.getColumnIndexOrThrow("name")) == "index_items_user_id") {
                        hasUserIndex = true
                    }
                }
                assertTrue(hasUserIndex)
            }
        } finally {
            helper.close()
        }
    }

    // Verify a valid version-three database upgrades without losing its user or item.
    @Test
    fun versionThreeUpgradePreservesValidRowsAndHashesPasswords() {
        createVersionThreeDatabase(quantity = 3)

        val helper = DBHelper(context)
        try {
            assertTrue(helper.checkUser("saved-user", "password"))
            assertStoredPasswordIsHashed(helper, 17)

            val savedItem = helper.getAllItemsForUser(17).single()
            assertEquals(23, savedItem.id)
            assertEquals("Saved item", savedItem.name)
            assertEquals(3, savedItem.quantity)
            assertEquals(4, savedItem.minimumQuantity)
        } finally {
            helper.close()
        }
    }

    // Verify invalid legacy rows trigger rollback and leave the old database intact.
    @Test
    fun versionThreeUpgradeRejectsInvalidRowsAndRollsBackWithoutLosingData() {
        createVersionThreeDatabase(quantity = -1)

        assertThrows(SQLiteConstraintException::class.java) {
            DBHelper(context).writableDatabase
        }

        appContext.openOrCreateDatabase(testDatabaseName, Context.MODE_PRIVATE, null).use {
            assertEquals(3, it.version)
            it.rawQuery(
                "SELECT ${DBHelper.COL_ITEM_QTY} FROM ${DBHelper.TABLE_ITEMS} " +
                    "WHERE ${DBHelper.COL_ITEM_ID} = 23",
                null
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(-1, cursor.getInt(0))
            }
            it.rawQuery(
                "SELECT ${DBHelper.COL_PASSWORD} FROM ${DBHelper.TABLE_USERS} " +
                    "WHERE ${DBHelper.COL_USER_ID} = 17",
                null
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("password", cursor.getString(0))
            }
        }
    }

    // Verify account creation stores a salted hash instead of the supplied password.
    @Test
    fun newlyCreatedAccountsStoreHashedPasswords() {
        val helper = DBHelper(context)
        try {
            assertFalse(helper.createUser(" ", "password"))
            assertFalse(helper.createUser("user", ""))
            assertTrue(helper.createUser("new-user", "secret-password"))
            val userId = helper.getUserId("new-user") ?: error("Test account was not created")
            assertTrue(helper.checkUser("new-user", "secret-password"))
            assertFalse(helper.checkUser("new-user", "wrong-password"))
            assertStoredPasswordIsHashed(helper, userId)
        } finally {
            helper.close()
        }
    }

    // Create a test account and return its database ID.
    private fun createUser(username: String): Int {
        val helper = DBHelper(context)
        return try {
            assertTrue(helper.createUser(username, "test-password"))
            helper.getUserId(username) ?: error("Test account was not created")
        } finally {
            helper.close()
        }
    }

    // Confirm the database stores a hash, not the original password.
    private fun assertStoredPasswordIsHashed(helper: DBHelper, userId: Int) {
        helper.readableDatabase.rawQuery(
            "SELECT ${DBHelper.COL_PASSWORD} FROM ${DBHelper.TABLE_USERS} " +
                "WHERE ${DBHelper.COL_USER_ID} = ?",
            arrayOf(userId.toString())
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            val storedPassword = cursor.getString(0)
            assertTrue(storedPassword.startsWith("pbkdf2-sha256:"))
            assertFalse(storedPassword == "password")
        }
    }

    // Build a legacy database to exercise version-four upgrade behavior.
    private fun createVersionThreeDatabase(quantity: Int) {
        val database = appContext.openOrCreateDatabase(
            testDatabaseName,
            Context.MODE_PRIVATE,
            null
        )
        database.execSQL(
            """
                CREATE TABLE ${DBHelper.TABLE_USERS} (
                    ${DBHelper.COL_USER_ID} INTEGER PRIMARY KEY AUTOINCREMENT,
                    ${DBHelper.COL_USERNAME} TEXT UNIQUE,
                    ${DBHelper.COL_PASSWORD} TEXT
                )
            """.trimIndent()
        )
        database.execSQL(
            """
                CREATE TABLE ${DBHelper.TABLE_ITEMS} (
                    ${DBHelper.COL_ITEM_ID} INTEGER PRIMARY KEY AUTOINCREMENT,
                    ${DBHelper.COL_ITEM_NAME} TEXT NOT NULL,
                    ${DBHelper.COL_ITEM_QTY} INTEGER NOT NULL,
                    ${DBHelper.COL_ITEM_MIN_QTY} INTEGER NOT NULL DEFAULT 0,
                    ${DBHelper.COL_ITEM_USER_ID} INTEGER NOT NULL,
                    FOREIGN KEY (${DBHelper.COL_ITEM_USER_ID})
                        REFERENCES ${DBHelper.TABLE_USERS}(${DBHelper.COL_USER_ID})
                )
            """.trimIndent()
        )
        database.execSQL(
            "INSERT INTO ${DBHelper.TABLE_USERS} VALUES (17, 'saved-user', 'password')"
        )
        database.execSQL(
            "INSERT INTO ${DBHelper.TABLE_ITEMS} VALUES (23, 'Saved item', $quantity, 4, 17)"
        )
        database.version = 3
        database.close()
    }
}
