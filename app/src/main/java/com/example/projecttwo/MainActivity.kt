package com.example.projecttwo

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var btnInventory: Button
    private lateinit var btnAdd: Button
    private lateinit var btnPermission: Button

    private var userId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        userId = intent.getIntExtra("userId", -1)

        btnInventory = findViewById(R.id.btnViewInventory)
        btnAdd = findViewById(R.id.btnAddNew)
        btnPermission = findViewById(R.id.btnPermission)

        btnInventory.setOnClickListener {
            val intent = Intent(this, InventoryActivity::class.java)
            intent.putExtra("userId", userId)
            startActivity(intent)
        }

        btnAdd.setOnClickListener {
            val intent = Intent(this, AddEditItemActivity::class.java)
            intent.putExtra("userId", userId)
            startActivity(intent)
        }

        btnPermission.setOnClickListener {
            startActivity(Intent(this, PermissionActivity::class.java))
        }
    }
}
