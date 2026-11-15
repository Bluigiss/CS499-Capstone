package com.example.projecttwo

// Holds the inventory values shown and saved by the app.
data class Item(
    val id: Int,
    val name: String,
    val quantity: Int,
    // Defaults older inventory records to no minimum threshold.
    val minimumQuantity: Int = 0,
)
