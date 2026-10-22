package com.example.projecttwo

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class AddEditItemActivity : AppCompatActivity() {

    private lateinit var etName: EditText
    private lateinit var etQty: EditText
    private lateinit var btnSave: Button
    private lateinit var btnCancel: Button
    private lateinit var db: DBHelper
    private var editingId: Int? = null
    private var userId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit_item)

        db = DBHelper(this)
        etName = findViewById(R.id.itemNameField)
        etQty = findViewById(R.id.quantityField)
        btnSave = findViewById(R.id.saveButton)
        btnCancel = findViewById(R.id.cancelButton)

        userId = intent.getIntExtra("userId", -1)

        editingId = intent.getIntExtra("itemId", -1).takeIf { it != -1 }

        if (editingId != null) {
            val item = db.getItemById(editingId!!)
            item?.let {
                etName.setText(it.name)
                etQty.setText(it.quantity.toString())
            }
        }

        btnSave.setOnClickListener { saveItem() }
        btnCancel.setOnClickListener { finish() }
    }

    private fun saveItem() {
        val name = etName.text.toString().trim()
        val qtyText = etQty.text.toString().trim()

        if (name.isEmpty() || qtyText.isEmpty()) {
            Toast.makeText(this, "Please enter name and quantity", Toast.LENGTH_SHORT).show()
            return
        }

        val qty = qtyText.toIntOrNull()
        if (qty == null || qty < 0) {
            Toast.makeText(this, "Enter a valid quantity", Toast.LENGTH_SHORT).show()
            return
        }

        if (editingId != null) {
            db.updateItem(editingId!!, name, qty)
            Toast.makeText(this, "Item updated", Toast.LENGTH_SHORT).show()
        } else {
            db.insertItem(name, qty, userId)
            Toast.makeText(this, "Item added", Toast.LENGTH_SHORT).show()
        }

        finish()
    }
}
