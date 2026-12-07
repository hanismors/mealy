package com.example.first;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class MealAdapter extends RecyclerView.Adapter<MealAdapter.MealViewHolder> {
    private List<MealPlannerActivity.Meal> meals;

    public MealAdapter(List<MealPlannerActivity.Meal> meals) {
        this.meals = meals;
    }

    public void setMeals(List<MealPlannerActivity.Meal> meals) {
        this.meals = meals;
        android.util.Log.d("MealAdapter", "setMeals called with " + (meals != null ? meals.size() : 0) + " meals");
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MealViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_meal_card, parent, false);
        return new MealViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MealViewHolder holder, int position) {
        MealPlannerActivity.Meal meal = meals.get(position);
        android.util.Log.d("MealAdapter", "onBindViewHolder called for position " + position + " with meal: " + meal.name);
        
        holder.mealName.setText(capitalizeFirstLetter(meal.name));
        holder.mealType.setText(capitalizeFirstLetter(meal.type));
        // If you use Glide or Picasso, you can load imageUrl here
        // Example with Glide:
        // Glide.with(holder.mealImage.getContext()).load(meal.imageUrl).into(holder.mealImage);
        // For now, leave blank or set a placeholder

        holder.itemView.setOnClickListener(v -> {
            android.content.Context context = v.getContext();
            android.content.Intent intent = new android.content.Intent(context, RecipeDetailActivity.class);
            intent.putExtra("recipe_id", meal.id);
            context.startActivity(intent);
        });
    }

    @Override
    public int getItemCount() {
        int count = meals != null ? meals.size() : 0;
        android.util.Log.d("MealAdapter", "getItemCount called, returning: " + count);
        return count;
    }

    // Helper method to capitalize first letter of a string
    private String capitalizeFirstLetter(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return text.substring(0, 1).toUpperCase() + text.substring(1).toLowerCase();
    }

    static class MealViewHolder extends RecyclerView.ViewHolder {
        TextView mealName, mealType;
        MealViewHolder(@NonNull View itemView) {
            super(itemView);
            mealName = itemView.findViewById(R.id.mealName);
            mealType = itemView.findViewById(R.id.mealType);
        }
    }
} 