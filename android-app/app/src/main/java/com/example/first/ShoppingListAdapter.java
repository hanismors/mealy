package com.example.first;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class ShoppingListAdapter extends RecyclerView.Adapter<ShoppingListAdapter.ShoppingItemViewHolder> {

    private List<ShoppingItem> shoppingItems;
    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemCheckedChanged(ShoppingItem item, boolean isChecked);
    }

    public ShoppingListAdapter(List<ShoppingItem> shoppingItems, OnItemClickListener listener) {
        this.shoppingItems = shoppingItems;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ShoppingItemViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_shopping_list, parent, false);
        return new ShoppingItemViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ShoppingItemViewHolder holder, int position) {
        ShoppingItem item = shoppingItems.get(position);
        holder.bind(item);
    }

    @Override
    public int getItemCount() {
        return shoppingItems.size();
    }

    public void updateItems(List<ShoppingItem> newItems) {
        this.shoppingItems = newItems;
        notifyDataSetChanged();
    }

    public void addItem(ShoppingItem item) {
        shoppingItems.add(item);
        notifyItemInserted(shoppingItems.size() - 1);
    }

    public void removeItem(ShoppingItem item) {
        int position = shoppingItems.indexOf(item);
        if (position != -1) {
            shoppingItems.remove(position);
            notifyItemRemoved(position);
        }
    }

    public void removeSelectedItems() {
        // Remove all completed items
        for (int i = shoppingItems.size() - 1; i >= 0; i--) {
            if (shoppingItems.get(i).isCompleted()) {
                shoppingItems.remove(i);
                notifyItemRemoved(i);
            }
        }
    }

    public boolean hasSelectedItems() {
        for (ShoppingItem item : shoppingItems) {
            if (item.isCompleted()) {
                return true;
            }
        }
        return false;
    }

    class ShoppingItemViewHolder extends RecyclerView.ViewHolder {
        private CheckBox checkBoxItem;
        private TextView textViewItemName;
        private TextView textViewItemQuantity;

        public ShoppingItemViewHolder(@NonNull View itemView) {
            super(itemView);
            checkBoxItem = itemView.findViewById(R.id.checkBoxItem);
            textViewItemName = itemView.findViewById(R.id.textViewItemName);
            textViewItemQuantity = itemView.findViewById(R.id.textViewItemQuantity);
        }

        public void bind(ShoppingItem item) {
            try {
                // Set text content
                if (textViewItemName != null) {
                    textViewItemName.setText(item.getName());
                }
                if (textViewItemQuantity != null) {
                    textViewItemQuantity.setText(item.getDisplayText());
                }

                // Remove previous listener to avoid conflicts
                if (checkBoxItem != null) {
                    checkBoxItem.setOnCheckedChangeListener(null);
                    checkBoxItem.setChecked(item.isCompleted());
                    
                    // Set new listener
                    checkBoxItem.setOnCheckedChangeListener((buttonView, isChecked) -> {
                        if (listener != null) {
                            listener.onItemCheckedChanged(item, isChecked);
                        }
                    });
                }

                // Apply strikethrough if completed
                if (item.isCompleted()) {
                    if (textViewItemName != null) {
                        textViewItemName.setPaintFlags(textViewItemName.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                    }
                    if (textViewItemQuantity != null) {
                        textViewItemQuantity.setPaintFlags(textViewItemQuantity.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                    }
                } else {
                    if (textViewItemName != null) {
                        textViewItemName.setPaintFlags(textViewItemName.getPaintFlags() & (~android.graphics.Paint.STRIKE_THRU_TEXT_FLAG));
                    }
                    if (textViewItemQuantity != null) {
                        textViewItemQuantity.setPaintFlags(textViewItemQuantity.getPaintFlags() & (~android.graphics.Paint.STRIKE_THRU_TEXT_FLAG));
                    }
                }
            } catch (Exception e) {
                // Log error but don't crash
                android.util.Log.e("ShoppingListAdapter", "Error binding item: " + e.getMessage());
            }
        }
    }
} 