package com.example.projecttwo

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView

// Binds inventory data to cards and forwards button actions to the Activity.
class InventoryAdapter(
    private val items: MutableList<Item>,
    private val onIncrease: (Item) -> Unit,
    private val onDecrease: (Item) -> Unit,
    private val onDelete: (Item) -> Unit,
    private val onEdit: (Item) -> Unit
) : RecyclerView.Adapter<InventoryAdapter.InventoryViewHolder>() {

    // Views shown for one inventory item.
    class InventoryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtName: TextView = view.findViewById(R.id.txtName)
        val txtQty: TextView = view.findViewById(R.id.txtQty)
        val txtMinimumQty: TextView = view.findViewById(R.id.txtMinimumQty)
        val txtStatus: TextView = view.findViewById(R.id.txtStatus)
        val btnIncrease: ImageButton = view.findViewById(R.id.btnIncrease)
        val btnDecrease: ImageButton = view.findViewById(R.id.btnDecrease)
        val btnEdit: ImageButton = view.findViewById(R.id.btnEdit)
        val btnDelete: ImageButton = view.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): InventoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_inventory_card, parent, false)
        return InventoryViewHolder(view)
    }

    // Fill each card with item details and its current stock status.
    override fun onBindViewHolder(holder: InventoryViewHolder, position: Int) {
        // Show item details and connect its buttons.
        val item = items[position]

        holder.txtName.text = item.name
        holder.txtQty.text = item.quantity.toString()
        holder.txtMinimumQty.text = holder.itemView.context.getString(
            R.string.item_minimum_quantity,
            item.minimumQuantity
        )
        val status = InventoryRules.status(item)
        holder.txtStatus.text = holder.itemView.context.getString(
            when (status) {
                InventoryStatus.IN_STOCK -> R.string.status_in_stock
                InventoryStatus.LOW_STOCK -> R.string.status_low_stock
                InventoryStatus.OUT_OF_STOCK -> R.string.status_out_of_stock
            }
        )
        holder.txtStatus.setTextColor(
            ContextCompat.getColor(
                holder.itemView.context,
                when (status) {
                    InventoryStatus.IN_STOCK -> R.color.inventory_in_stock
                    InventoryStatus.LOW_STOCK -> R.color.inventory_low_stock
                    InventoryStatus.OUT_OF_STOCK -> R.color.inventory_out_of_stock
                }
            )
        )

        holder.btnIncrease.setOnClickListener {
            onIncrease(item)
        }

        holder.btnDecrease.setOnClickListener {
            if (item.quantity > 0) onDecrease(item)
        }

        holder.btnDelete.setOnClickListener {
            onDelete(item)
        }

        holder.btnEdit.setOnClickListener {
            onEdit(item)
        }

        holder.btnDecrease.isEnabled = item.quantity > 0
    }

    override fun getItemCount(): Int = items.size

    // Replace the visible cards after a search, filter, or database refresh.
    fun replaceItems(updatedItems: List<Item>) {
        items.clear()
        items.addAll(updatedItems)
        notifyDataSetChanged()
    }

    // Refresh one card after its quantity or details change.
    fun updateItem(updatedItem: Item) {
        val position = items.indexOfFirst { it.id == updatedItem.id }
        if (position != -1) {
            items[position] = updatedItem
            notifyItemChanged(position)
        }
    }

    // Remove a deleted item from the visible cards.
    fun removeItem(item: Item) {
        val position = items.indexOfFirst { it.id == item.id }
        if (position != -1) {
            items.removeAt(position)
            notifyItemRemoved(position)
        }
    }
}
