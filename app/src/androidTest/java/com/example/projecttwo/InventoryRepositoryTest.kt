package com.example.projecttwo

import android.content.Context
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
        val repository = InventoryRepository(context)
        try {
            assertTrue(repository.saveItem(null, "Paper", 4, 2, userId = 7))
            val item = repository.getItemsForUser(7).single()

            assertTrue(repository.saveItem(item.id, "Copy paper", 5, 3, userId = 7))
            val editedItem = repository.getItem(item.id, 7)
            assertNotNull(editedItem)
            assertEquals("Copy paper", editedItem?.name)
            assertEquals(3, editedItem?.minimumQuantity)

            assertTrue(repository.updateQuantity(editedItem!!, 6, userId = 7))
            assertEquals(6, repository.getItem(item.id, 7)?.quantity)

            assertTrue(repository.getItemsForUser(8).isEmpty())
            assertFalse(repository.updateQuantity(editedItem, 1, userId = 8))
            assertFalse(repository.deleteItem(item.id, userId = 8))

            assertTrue(repository.deleteItem(item.id, userId = 7))
            assertNull(repository.getItem(item.id, 7))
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

            val savedItem = helper.getAllItemsForUser(17).single()
            assertEquals(23, savedItem.id)
            assertEquals("Saved item", savedItem.name)
            assertEquals(3, savedItem.quantity)
            assertEquals(0, savedItem.minimumQuantity)
        } finally {
            helper.close()
        }
    }
}
