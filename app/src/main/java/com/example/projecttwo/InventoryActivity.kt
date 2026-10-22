package com.example.projecttwo

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class InventoryActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: InventoryAdapter
    private val items = mutableListOf<Item>()
    private lateinit var db: DBHelper
    private var userId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_inventory)

        db = DBHelper(this)
        userId = intent.getIntExtra("userId", -1)

        recyclerView = findViewById(R.id.recyclerViewInventory)
        recyclerView.layoutManager = GridLayoutManager(this, 1)

        adapter = InventoryAdapter(
            items,
            onIncrease = { item ->
                item.quantity++
                db.updateItem(item.id, item.name, item.quantity)
                adapter.notifyDataSetChanged()
            },
            onDecrease = { item ->
                if (item.quantity > 0) {
                    item.quantity--
                    db.updateItem(item.id, item.name, item.quantity)
                    adapter.notifyDataSetChanged()
                }
            },
            onDelete = { item ->
                db.deleteItem(item.id)
                items.remove(item)
                adapter.notifyDataSetChanged()
            }
        )

        recyclerView.adapter = adapter

        findViewById<Button>(R.id.btnAddItem).setOnClickListener {
            val intent = Intent(this, AddEditItemActivity::class.java)
            intent.putExtra("userId", userId)
            startActivity(intent)
        }

        loadItemsFromDB()
    }

    override fun onResume() {
        super.onResume()
        loadItemsFromDB()
    }

    private fun loadItemsFromDB() {
        items.clear()
        items.addAll(db.getAllItemsForUser(userId))
        adapter.notifyDataSetChanged()
    }
}
