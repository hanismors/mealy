package com.example.first;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.navigation.NavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import android.app.AlertDialog;
import android.widget.ImageButton;

public class SavedRecipeActivity extends AppCompatActivity {

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private RecyclerView recyclerView;
    private SavedRecipeAdapter adapter;
    private List<Recipe> savedRecipes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_saved_recipe);

        // Initialize Firebase
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());
        drawerLayout = findViewById(R.id.drawerLayout);
        navigationView = findViewById(R.id.navigationView);
        // Set nav header if not set in XML
        if (navigationView.getHeaderCount() == 0) {
            navigationView.inflateHeaderView(R.layout.nav_header);
        }
        setupNavigation();

        // Initialize RecyclerView
        recyclerView = findViewById(R.id.recyclerViewSavedRecipes);
        savedRecipes = new ArrayList<>();
        adapter = new SavedRecipeAdapter(savedRecipes, this::onRecipeClick, this::onDeleteClick);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        // Load saved recipes
        loadSavedRecipes();
    }

    private void loadSavedRecipes() {
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Please login to view saved recipes", Toast.LENGTH_SHORT).show();
            return;
        }

        db.collection("users").document(currentUser.getUid())
                .collection("saved_recipes")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    savedRecipes.clear();
                    for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                        Recipe recipe = document.toObject(Recipe.class);
                        if (recipe != null) {
                            savedRecipes.add(recipe);
                        }
                    }
                    adapter.notifyDataSetChanged();
                    
                    if (savedRecipes.isEmpty()) {
                        Toast.makeText(this, "No saved recipes found", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Error loading saved recipes: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void onRecipeClick(Recipe recipe) {
        // Navigate to recipe detail
        Intent intent = new Intent(this, RecipeDetailActivity.class);
        intent.putExtra("recipe_id", recipe.getId());
        startActivity(intent);
    }

    private void onDeleteClick(Recipe recipe, int position) {
        new AlertDialog.Builder(this)
            .setTitle("Unsave Recipe")
            .setMessage("Are you sure you want to remove this recipe from your saved recipes?")
            .setPositiveButton("Yes", (dialog, which) -> {
                FirebaseUser currentUser = mAuth.getCurrentUser();
                if (currentUser == null) return;
                db.collection("users").document(currentUser.getUid())
                    .collection("saved_recipes")
                    .document(String.valueOf(recipe.getId()))
                    .delete()
                    .addOnSuccessListener(aVoid -> {
                        savedRecipes.remove(position);
                        adapter.notifyItemRemoved(position);
                        Toast.makeText(this, "Recipe removed from saved recipes", Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e -> Toast.makeText(this, "Failed to remove recipe", Toast.LENGTH_SHORT).show());
            })
            .setNegativeButton("No", null)
            .show();
    }

    private void setupNavigation() {
        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) {
                Intent intent = new Intent(this, MainActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intent);
            } else if (id == R.id.nav_meal_planner) {
                Intent intent = new Intent(this, MealPlannerActivity.class);
                startActivity(intent);
            } else if (id == R.id.nav_recipes) {
                Intent intent = new Intent(this, AvailableIngredientsActivity.class);
                startActivity(intent);
            } else if (id == R.id.nav_shopping) {
                Intent intent = new Intent(this, ShoppingListActivity.class);
                startActivity(intent);
            } else if (id == R.id.nav_saved_recipes) {
                // Already in saved recipes, do nothing
            } else if (id == R.id.nav_profile) {
                Intent intent = new Intent(this, ProfileActivity.class);
                startActivity(intent);
            } else if (id == R.id.nav_logout) {
                mAuth.signOut();
                Intent intent = new Intent(this, LoginActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                finish();
            }
            drawerLayout.closeDrawer(GravityCompat.END);
            return true;
        });
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            drawerLayout.openDrawer(GravityCompat.END);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
} 