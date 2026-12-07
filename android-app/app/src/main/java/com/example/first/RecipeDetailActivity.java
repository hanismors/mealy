package com.example.first;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.google.android.material.navigation.NavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.concurrent.atomic.AtomicInteger;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.utils.ColorTemplate;

import org.json.JSONArray;

import java.util.ArrayList;
import android.widget.ImageButton;

public class RecipeDetailActivity extends AppCompatActivity {

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recipe_detail);

        // Initialize Firebase Auth only
        mAuth = FirebaseAuth.getInstance();

        // Setup navigation
        drawerLayout = findViewById(R.id.drawerLayout);
        navigationView = findViewById(R.id.navigationView);
        // Set nav header if not set in XML
        if (navigationView.getHeaderCount() == 0) {
            navigationView.inflateHeaderView(R.layout.nav_header);
        }
        setupNavigation();

        // Find all views
        TextView tvRecipeName = findViewById(R.id.tvRecipeName);
        TextView tvMinutes = findViewById(R.id.tvMinutes);
        TextView tvSteps = findViewById(R.id.tvSteps);
        TextView tvDescription = findViewById(R.id.tvDescription);
        TextView tvIngredients = findViewById(R.id.tvIngredients);
        TextView tvCuisine = findViewById(R.id.tvCuisine);
        PieChart pieChart = findViewById(R.id.pieChartNutrition);
        Button saveButton = findViewById(R.id.saveButton);
        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageButton btnMenu = findViewById(R.id.btnMenu);
        
        // Set menu button to open navigation drawer
        if (btnMenu != null) {
            btnMenu.setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.END));
        }

        // Get recipe_id from intent
        Intent intent = getIntent();
        int recipeId = intent.getIntExtra("recipe_id", -1);
        final String[] recipeNameHolder = {null}; // To hold the recipe name for saving

        if (recipeId != -1) {
            new Thread(() -> {
                try {
                    java.net.URL url = new java.net.URL(ApiConfig.BASE_URL + "/recipe/" + recipeId);
                    java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    conn.setRequestProperty("Accept", "application/json");

                    int responseCode = conn.getResponseCode();
                    if (responseCode == 200) {
                        java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(conn.getInputStream()));
                        String inputLine;
                        StringBuilder response = new StringBuilder();
                        while ((inputLine = in.readLine()) != null) {
                            response.append(inputLine);
                        }
                        in.close();

                        org.json.JSONObject json = new org.json.JSONObject(response.toString());
                        runOnUiThread(() -> {
                            try {
                                tvRecipeName.setText(capitalizeFirstLetter(json.optString("name", "")));
                                // Ingredients
                                org.json.JSONArray ingrArr = json.optJSONArray("ingredients");
                                StringBuilder ingredients = new StringBuilder();
                                if (ingrArr != null) {
                                    for (int i = 0; i < ingrArr.length(); i++) {
                                        ingredients.append("- ").append(capitalizeFirstLetter(ingrArr.getString(i))).append("\n");
                                    }
                                }
                                tvIngredients.setText(ingredients.toString());

                                tvMinutes.setText("Minutes: " + json.optInt("minutes", 0));
                                tvDescription.setText(capitalizeFirstLetter(json.optString("description", "")));
                                tvCuisine.setText("Cuisine: " + capitalizeFirstLetter(json.optString("cuisine", "")));
                                recipeNameHolder[0] = capitalizeFirstLetter(json.optString("name", ""));


                                // Steps
                                org.json.JSONArray stepsArr = json.optJSONArray("steps");
                                StringBuilder steps = new StringBuilder();
                                if (stepsArr != null) {
                                    for (int i = 0; i < stepsArr.length(); i++) {
                                        steps.append((i+1) + ". " + capitalizeFirstLetter(stepsArr.getString(i)) + "\n");
                                    }
                                }
                                tvSteps.setText(steps.toString());

                                // Nutrition Pie Chart
                                JSONArray nutritionArr = json.optJSONArray("nutrition");
                                String[] nutritionLabels = {"Calories", "Total Fat", "Sugar", "Sodium", "Protein", "Saturated Fat", "Carbohydrates"};
                                ArrayList<PieEntry> entries = new ArrayList<>();
                                boolean hasData = false;
                                if (nutritionArr != null) {
                                    for (int i = 0; i < nutritionArr.length() && i < nutritionLabels.length; i++) {
                                        float value = (float) nutritionArr.optDouble(i, 0);
                                        entries.add(new PieEntry(value, nutritionLabels[i]));
                                        hasData = true;
                                    }
                                }
                                if (!hasData) {
                                    pieChart.setNoDataText("No nutrition data available for this recipe.");
                                    Toast.makeText(this, "No nutrition data available for this recipe.", Toast.LENGTH_SHORT).show();
                                    pieChart.clear();
                                } else {
                                    PieDataSet dataSet = new PieDataSet(entries, "Nutrition Breakdown");
                                    dataSet.setColors(ColorTemplate.MATERIAL_COLORS);
                                    dataSet.setDrawValues(false); // Hide values on slices
                                    pieChart.setDrawHoleEnabled(true); // Donut style for center text
                                    pieChart.setHoleRadius(60f);
                                    pieChart.setTransparentCircleRadius(65f);
                                    pieChart.getLegend().setEnabled(true); // Show legend
                                    pieChart.setDrawEntryLabels(false); // Hide entry labels
                                    pieChart.setEntryLabelColor(android.graphics.Color.BLACK);
                                    pieChart.setEntryLabelTextSize(14f);
                                    pieChart.animateY(1000);
                                    pieChart.setUsePercentValues(false);
                                    pieChart.getDescription().setEnabled(false);
                                    PieData data = new PieData(dataSet);
                                    pieChart.setData(data);
                                    // Set center text to calories value if available
                                    float calories = 0f;
                                    if (nutritionArr != null && nutritionArr.length() > 0) {
                                        calories = (float) nutritionArr.optDouble(0, 0);
                                    }
                                    if (calories > 0) {
                                        pieChart.setCenterText(String.format("%.0f\nkcal", calories));
                                        pieChart.setCenterTextSize(20f);
                                    } else {
                                        pieChart.setCenterText("");
                                    }
                                    pieChart.invalidate();
                                }

                            } catch (Exception e) {
                                tvRecipeName.setText("Error: " + e.getMessage());
                            }
                        });
                    } else {
                        runOnUiThread(() -> tvRecipeName.setText("Recipe not found"));
                    }
                } catch (Exception e) {
                    runOnUiThread(() -> tvRecipeName.setText("Error: " + e.getMessage()));
                }
            }).start();
        } else {
            tvRecipeName.setText("No recipe ID provided");
        }

        saveButton.setOnClickListener(v -> {
            FirebaseUser currentUser = mAuth.getCurrentUser();
            if (currentUser == null) {
                Toast.makeText(this, "Please login to save recipes", Toast.LENGTH_SHORT).show();
                return;
            }
            if (recipeId == -1 || recipeNameHolder[0] == null) {
                Toast.makeText(this, "Recipe not loaded yet", Toast.LENGTH_SHORT).show();
                return;
            }
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            // Save only id and name
            java.util.HashMap<String, Object> data = new java.util.HashMap<>();
            data.put("id", recipeId);
            data.put("name", recipeNameHolder[0]);
            db.collection("users").document(currentUser.getUid())
                .collection("saved_recipes")
                .document(String.valueOf(recipeId))
                .set(data)
                .addOnSuccessListener(aVoid -> Toast.makeText(this, "Recipe saved!", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e -> Toast.makeText(this, "Failed to save recipe", Toast.LENGTH_SHORT).show());
        });

        btnBack.setOnClickListener(v -> finish());

        // Add shopping list button
        Button addToShoppingListButton = findViewById(R.id.addToShoppingListButton);
        if (addToShoppingListButton != null) {
            addToShoppingListButton.setOnClickListener(v -> {
                // Get ingredients from the current recipe and add to shopping list
                addIngredientsToShoppingList();
            });
        }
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
                // Handle shopping list
                Intent intent = new Intent(this, ShoppingListActivity.class);
                startActivity(intent);
            } else if (id == R.id.nav_saved_recipes) {
                Intent intent = new Intent(this, SavedRecipeActivity.class);
                startActivity(intent);
            } else if (id == R.id.nav_profile) {
                Intent intent = new Intent(this, ProfileActivity.class);
                startActivity(intent);
            }else if (id == R.id.nav_logout) {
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

    private void fetchRecipeDetails(int recipeId, TextView titleView, TextView ingredientsView, TextView instructionsView) {
        new Thread(() -> {
            try {
                java.net.URL url = new java.net.URL(ApiConfig.BASE_URL + "/recipe/" + recipeId);
                java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("Accept", "application/json");

                int responseCode = conn.getResponseCode();
                if (responseCode == 200) {
                    java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(conn.getInputStream()));
                    String inputLine;
                    StringBuilder response = new StringBuilder();
                    while ((inputLine = in.readLine()) != null) {
                        response.append(inputLine);
                    }
                    in.close();

                    org.json.JSONObject json = new org.json.JSONObject(response.toString());
                    String name = json.optString("name", "No name");
                    StringBuilder ingredients = new StringBuilder();
                    org.json.JSONArray ingrArr = json.optJSONArray("ingredients");
                    if (ingrArr != null) {
                        for (int i = 0; i < ingrArr.length(); i++) {
                            ingredients.append("- ").append(capitalizeFirstLetter(ingrArr.getString(i))).append("\n");
                        }
                    }
                    StringBuilder instructions = new StringBuilder();
                    org.json.JSONArray instrArr = json.optJSONArray("instructions");
                    if (instrArr != null) {
                        for (int i = 0; i < instrArr.length(); i++) {
                            instructions.append((i+1) + ". " + capitalizeFirstLetter(instrArr.getString(i)) + "\n");
                        }
                    }

                    runOnUiThread(() -> {
                        titleView.setText(capitalizeFirstLetter(name));
                        ingredientsView.setText(ingredients.toString());
                        instructionsView.setText(instructions.toString());
                    });
                } else {
                    runOnUiThread(() -> titleView.setText("Recipe not found"));
                }
            } catch (Exception e) {
                runOnUiThread(() -> titleView.setText("Error: " + e.getMessage()));
            }
        }).start();
    }

    // Helper method to capitalize first letter of a string
    private String capitalizeFirstLetter(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return text.substring(0, 1).toUpperCase() + text.substring(1).toLowerCase();
    }

    // Helper to format tags
    private String formatTags(String tagsRaw) {
        String tagsFormatted = tagsRaw.replace("[", "").replace("]", "").replace("'", "");
        String[] tagsArray = tagsFormatted.split(",");
        StringBuilder tagsBuilder = new StringBuilder();
        for (String tag : tagsArray) {
            tagsBuilder.append(tag.trim()).append("  ");
        }
        return tagsBuilder.toString();
    }

    private void addIngredientsToShoppingList() {
        TextView tvIngredients = findViewById(R.id.tvIngredients);
        String ingredientsText = tvIngredients.getText().toString();
        
        if (ingredientsText.isEmpty()) {
            Toast.makeText(this, "No ingredients available for this recipe", Toast.LENGTH_SHORT).show();
            return;
        }

        // Parse ingredients and add to shopping list
        String[] ingredients = ingredientsText.split("\n");
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        FirebaseUser user = mAuth.getCurrentUser();

        if (user == null) {
            Toast.makeText(this, "Please log in to add items to shopping list", Toast.LENGTH_SHORT).show();
            return;
        }

        // Count valid ingredients first
        int totalIngredients = 0;
        for (String ingredient : ingredients) {
            if (ingredient.trim().startsWith("- ")) {
                totalIngredients++;
            }
        }
        
        if (totalIngredients == 0) {
            Toast.makeText(this, "No valid ingredients found", Toast.LENGTH_SHORT).show();
            return;
        }
        
        final int finalTotalIngredients = totalIngredients;
        AtomicInteger addedCount = new AtomicInteger(0);
        
        for (String ingredient : ingredients) {
            if (ingredient.trim().startsWith("- ")) {
                String cleanIngredient = ingredient.trim().substring(2); // Remove "- "
                
                // Create shopping item (default quantity of 1)
                ShoppingItem item = new ShoppingItem(cleanIngredient, 1, "", user.getUid());
                
                firestore.collection("shopping_lists")
                        .add(item)
                        .addOnSuccessListener(documentReference -> {
                            int currentCount = addedCount.incrementAndGet();
                            if (currentCount == finalTotalIngredients) {
                                Toast.makeText(this, "Added " + currentCount + " ingredients to shopping list", Toast.LENGTH_SHORT).show();
                            }
                        })
                        .addOnFailureListener(e -> {
                            Toast.makeText(this, "Failed to add some ingredients", Toast.LENGTH_SHORT).show();
                        });
            }
        }
    }
}