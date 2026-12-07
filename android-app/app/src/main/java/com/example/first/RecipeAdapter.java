package com.example.first;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class RecipeAdapter extends RecyclerView.Adapter<RecipeAdapter.RecipeViewHolder> {

    private Context context;
    private List<Recipe> recipeList;
    private OnRecipeClickListener listener;

    public RecipeAdapter(Context context, List<Recipe> recipeList, OnRecipeClickListener listener) {
        this.context = context;
        this.recipeList = recipeList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public RecipeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_recipe, parent, false);
        return new RecipeViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RecipeViewHolder holder, int position) {
        Recipe recipe = recipeList.get(position);
        holder.recipeName.setText(capitalizeFirstLetter(recipe.getName()));
        holder.recipeScore.setText(String.format("Score: %.1f", recipe.getScore()));
        
        // Set ingredients
        if (recipe.getIngredients() != null && !recipe.getIngredients().isEmpty()) {
            List<String> capitalizedIngredients = new ArrayList<>();
            for (String ingredient : recipe.getIngredients()) {
                capitalizedIngredients.add(capitalizeFirstLetter(ingredient));
            }
            String ingredientsText = "Ingredients: " + String.join(", ", capitalizedIngredients);
            holder.recipeIngredient.setText(ingredientsText);
        } else {
            holder.recipeIngredient.setText("No ingredients listed");
        }
        
        // Set cooking time
        if (recipe.minutes > 0) {
            holder.recipeTime.setText(String.format("Cooking Time: %d minutes", recipe.minutes));
        } else {
            holder.recipeTime.setText("Cooking time not specified");
        }
        // Removed all code related to recipeSteps
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onRecipeClick(position);
            }
        });
    }

    @Override
    public int getItemCount() {
        return recipeList.size();
    }

    // Helper method to capitalize first letter of a string
    private String capitalizeFirstLetter(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return text.substring(0, 1).toUpperCase() + text.substring(1).toLowerCase();
    }

    static class RecipeViewHolder extends RecyclerView.ViewHolder {
        TextView recipeName, recipeScore, recipeIngredient, recipeTime;

        public RecipeViewHolder(@NonNull View itemView) {
            super(itemView);
            recipeName = itemView.findViewById(R.id.recipeName);
            recipeScore = itemView.findViewById(R.id.recipeScore);
            recipeIngredient = itemView.findViewById(R.id.recipeIngredient);
            recipeTime = itemView.findViewById(R.id.recipeTime);
        }
    }

    public interface OnRecipeClickListener {
        void onRecipeClick(int position);
    }
}
