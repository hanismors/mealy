package com.example.first;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class TodayMealAdapter extends RecyclerView.Adapter<TodayMealAdapter.ViewHolder> {
    public static class TodayMeal {
        public int id;
        public String type;
        public String name;
        public TodayMeal(int id, String type, String name) {
            this.id = id;
            this.type = type;
            this.name = name;
        }
    }

    public interface OnMealClickListener {
        void onMealClick(int recipeId);
    }

    private List<TodayMeal> meals;
    private OnMealClickListener listener;

    public TodayMealAdapter(List<TodayMeal> meals, OnMealClickListener listener) {
        this.meals = meals;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_today_meal, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        TodayMeal meal = meals.get(position);
        holder.tvMealType.setText(capitalizeFirstLetter(meal.type));
        holder.tvMealName.setText(capitalizeFirstLetter(meal.name));
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onMealClick(meal.id);
        });
    }

    @Override
    public int getItemCount() {
        return meals.size();
    }

    public void setMeals(List<TodayMeal> meals) {
        this.meals = meals;
        notifyDataSetChanged();
    }

    // Helper method to capitalize first letter of a string
    private String capitalizeFirstLetter(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return text.substring(0, 1).toUpperCase() + text.substring(1).toLowerCase();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvMealType, tvMealName;
        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvMealType = itemView.findViewById(R.id.tvMealType);
            tvMealName = itemView.findViewById(R.id.tvMealName);
        }
    }
} 