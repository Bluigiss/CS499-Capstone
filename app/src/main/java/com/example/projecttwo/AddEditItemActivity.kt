package com.example.projecttwo

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class AddEditItemActivity : AppCompatActivity() {

    // Form fields and item state.
    private lateinit var etName: EditText
    private lateinit var etQty: EditText
    private lateinit var etMinimumQty: EditText
    private lateinit var btnSave: Button
    private lateinit var btnCancel: Button
    private lateinit var repository: InventoryRepository
    private var editingId: Int? = null
    private var userId: Int = -1

    // Load the form and fill it when an existing item is being edited.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit_item)

        repository = InventoryRepository(this)
        // Connect the form and actions.
        etName = findViewById(R.id.itemNameField)
        etQty = findViewById(R.id.quantityField)
        etMinimumQty = findViewById(R.id.minimumQuantityField)
        btnSave = findViewById(R.id.saveButton)
        btnCancel = findViewById(R.id.cancelButton)

        userId = intent.getIntExtra("userId", -1)
        if (userId < 0) {
            Toast.makeText(this, R.string.inventory_operation_failed, Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // No item ID means the form is creating an item rather than editing one.
        editingId = intent.getIntExtra("itemId", -1).takeIf { it != -1 }

        val itemId = editingId
        if (itemId != null) {
            val item = repository.getItem(itemId, userId)
            if (item == null) {
                Toast.makeText(this, R.string.item_not_found, Toast.LENGTH_SHORT).show()
                finish()
                return
            }
            etName.setText(item.name)
            etQty.setText(item.quantity.toString())
            etMinimumQty.setText(item.minimumQuantity.toString())
        }

        btnSave.setOnClickListener { saveItem() }
        btnCancel.setOnClickListener { finish() }
    }

    // Validate the entered values and save the item through the repository.
    private fun saveItem() {
        // Validate the form before saving.
        val name = etName.text.toString().trim()
        val quantity = etQty.text.toString().trim().toIntOrNull()
        if (quantity == null) {
            etQty.error = getString(R.string.validation_quantity)
            etQty.requestFocus()
            return
        }

        val minimumQuantity = etMinimumQty.text.toString().trim().toIntOrNull()
        if (minimumQuantity == null) {
            etMinimumQty.error = getString(R.string.validation_minimum_quantity)
            etMinimumQty.requestFocus()
            return
        }

        val validationError = InventoryRules.validate(
            name,
            quantity,
            minimumQuantity
        )

        when (validationError) {
            InventoryValidationError.EMPTY_NAME -> {
                etName.error = getString(R.string.validation_item_name_required)
                etName.requestFocus()
                return
            }
            InventoryValidationError.INVALID_QUANTITY -> {
                etQty.error = getString(R.string.validation_quantity)
                etQty.requestFocus()
                return
            }
            InventoryValidationError.INVALID_MINIMUM_QUANTITY -> {
                etMinimumQty.error = getString(R.string.validation_minimum_quantity)
                etMinimumQty.requestFocus()
                return
            }
            null -> Unit
        }

        if (!repository.saveItem(
                editingId,
                name,
                quantity,
                minimumQuantity,
                userId
            )
        ) {
            Toast.makeText(this, R.string.inventory_operation_failed, Toast.LENGTH_SHORT).show()
            return
        }

        Toast.makeText(
            this,
            if (editingId == null) R.string.item_added else R.string.item_updated,
            Toast.LENGTH_SHORT
        ).show()
        finish()
    }

    // Release the database helper when the screen closes.
    override fun onDestroy() {
        repository.close()
        super.onDestroy()
    }
}
