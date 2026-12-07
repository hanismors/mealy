package com.example.first;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.navigation.NavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import android.widget.ImageButton;
import com.example.first.RoleUtils;

public class RecipeResultsActivity extends AppCompatActivity implements RecipeAdapter.OnRecipeClickListener {

    private RecyclerView recyclerView;
    private RecipeAdapter adapter;
    private List<Recipe> recipeList;
    private FirebaseAuth mAuth;
    private DrawerLayout drawerLayout;
    private NavigationView navigationView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recipe_results);
        // Restrict admin access
        String uid = getSharedPreferences("MyPrefs", MODE_PRIVATE).getString("user_id", null);
        if (uid != null) {
            RoleUtils.restrictAdminAccess(this, uid);
        }

        // Initialize Firebase Auth only
        mAuth = FirebaseAuth.getInstance();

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
        recyclerView = findViewById(R.id.recipesRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recipeList = new ArrayList<>();

        // Get recipes from intent
        try {
            String recipesJson = getIntent().getStringExtra("recipes_json");
            JSONObject jsonResponse = new JSONObject(recipesJson);
            JSONArray predictions = jsonResponse.getJSONArray("predictions");
            
            for (int i = 0; i < predictions.length(); i++) {
                JSONObject jsonObject = predictions.getJSONObject(i);
                Recipe recipe = new Recipe();
                
                // Parse recipe ID
                if (jsonObject.has("id")) {
                    recipe.setId(jsonObject.getInt("id"));
                }
                
                recipe.setName(capitalizeFirstLetter(jsonObject.getString("name")));
                recipe.setScore((float) jsonObject.getDouble("predicted_rating"));
                
                // Parse ingredients
                JSONArray ingredientsArray = jsonObject.getJSONArray("ingredients");
                List<String> ingredientsList = new ArrayList<>();
                for (int j = 0; j < ingredientsArray.length(); j++) {
                    ingredientsList.add(capitalizeFirstLetter(ingredientsArray.getString(j)));
                }
                recipe.setIngredients(ingredientsList);
                
                // Parse cooking time
                if (jsonObject.has("minutes")) {
                    recipe.minutes = jsonObject.getInt("minutes");
                }
                
                // Parse steps
                if (jsonObject.has("steps")) {
                    JSONArray stepsArray = jsonObject.getJSONArray("steps");
                    List<String> stepsList = new ArrayList<>();
                    for (int j = 0; j < stepsArray.length(); j++) {
                        stepsList.add(capitalizeFirstLetter(stepsArray.getString(j)));
                    }
                    recipe.steps = stepsList;
                }
                
                // Add recipe to list
                recipeList.add(recipe);
            }

            // Setup adapter with click listener
            adapter = new RecipeAdapter(this, recipeList, this);
            recyclerView.setAdapter(adapter);
            
        } catch (JSONException e) {
            e.printStackTrace();
            Toast.makeText(this, "Error loading recipes", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    @Override
    public void onRecipeClick(int position) {
        Recipe recipe = recipeList.get(position);
        Intent intent = new Intent(this, RecipeDetailActivity.class);
        intent.putExtra("recipe_id", recipe.getId());  // Pass recipe ID
        startActivity(intent);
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
                // Already in recipes, do nothing
            } else if (id == R.id.nav_shopping) {
                Intent intent = new Intent(this, ShoppingListActivity.class);
                startActivity(intent);
            } else if (id == R.id.nav_saved_recipes) {
                Intent intent = new Intent(this, SavedRecipeActivity.class);
                startActivity(intent);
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

    // Helper method to capitalize first letter of a string
    private String capitalizeFirstLetter(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return text.substring(0, 1).toUpperCase() + text.substring(1).toLowerCase();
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
