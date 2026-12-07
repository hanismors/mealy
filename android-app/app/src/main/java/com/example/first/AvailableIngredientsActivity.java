package com.example.first;



import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import com.google.android.material.navigation.NavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import android.text.TextWatcher;
import android.text.Editable;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.net.HttpURLConnection;
import android.view.MenuItem;
import com.example.first.RoleUtils;

public class AvailableIngredientsActivity extends AppCompatActivity {
    private static final String TAG = "AvailableIngredients";
    private LinearLayout ingredientsContainer;
    private EditText searchEditText;
    private List<String> ingredients;
    private List<View> ingredientViews;
    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private String currentUserId;
    private Map<String, Integer> ingredientToIdMap = new HashMap<>();
    private Map<Integer, Recipe> recipeIdToRecipeMap = new HashMap<>();
    private Map<String, Integer> recipeNameToIdMap = new HashMap<>();
    private String userAllergies;
    private String userDietaryPreferences;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Button generateRecipeButton;
        try {
            super.onCreate(savedInstanceState);
            Log.d(TAG, "onCreate: Starting activity");

            setContentView(R.layout.activity_available_ingredients);

            // Restrict admin access
            String uid = getSharedPreferences("MyPrefs", MODE_PRIVATE).getString("user_id", null);
            if (uid != null) {
                RoleUtils.restrictAdminAccess(this, uid);
            }

            // Initialize Firebase only for authentication
            mAuth = FirebaseAuth.getInstance();
            if (mAuth.getCurrentUser() != null) {
                currentUserId = mAuth.getCurrentUser().getUid();
            } else {
                currentUserId = null;
            }
            db = FirebaseFirestore.getInstance();

            // Fetch user's allergy and dietary preferences and available ingredients
            db.collection("users").document(currentUserId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        userAllergies = documentSnapshot.getString("allergy");
                        userDietaryPreferences = documentSnapshot.getString("dietaryPreference");
                        List<String> savedIngredients = (List<String>) documentSnapshot.get("availableIngredients");
                        if (savedIngredients != null && !savedIngredients.isEmpty()) {
                            for (String ingredient : savedIngredients) {
                                addIngredientToList(ingredient, false); // Don't save to Firestore again
                            }
                        } else {
                            addDefaultIngredients();
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error fetching user preferences", e);
                    Toast.makeText(this, "Error loading user preferences", Toast.LENGTH_SHORT).show();
                    addDefaultIngredients();
                });

            // Initialize navigation components
            drawerLayout = findViewById(R.id.drawerLayout);
            navigationView = findViewById(R.id.navigationView);
            // Set nav header if not set in XML
            if (navigationView.getHeaderCount() == 0) {
                navigationView.inflateHeaderView(R.layout.nav_header);
            }

            // Setup toolbar
            Toolbar toolbar = findViewById(R.id.toolbar);
            setSupportActionBar(toolbar);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setTitle("My Ingredients");
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            }

            // Set up navigation
            setupNavigation();

            ingredientsContainer = findViewById(R.id.ingredientsContainer);
            searchEditText = findViewById(R.id.searchEditText);
            ImageButton addItemButton = findViewById(R.id.addItemButton);
            generateRecipeButton = findViewById(R.id.generateRecipeButton);
            ImageButton searchButton = findViewById(R.id.searchButton);
            ImageButton btnMenu = findViewById(R.id.btnMenu);
            btnMenu.setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.END));

            ingredients = new ArrayList<>();
            ingredientViews = new ArrayList<>();

            // Initialize ingredient mappings
            initializeMappings();
            
            // Remove addDefaultIngredients() here, now handled after Firestore fetch
            // Log.d(TAG, "onCreate: Default ingredients added");

            // Search functionality
            searchEditText.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filterIngredients(s.toString());
                }

                @Override
                public void afterTextChanged(Editable s) {
                }
            });

            // Add new ingredient button
            addItemButton.setOnClickListener(v -> showAddIngredientDialog());

            Log.d(TAG, "onCreate: Activity setup completed successfully");
        } catch (Exception e) {
            Log.e(TAG, "onCreate: Error setting up activity", e);
            throw e;
        }

        generateRecipeButton.setOnClickListener(v -> {
            List<String> selectedIngredients = new ArrayList<>();
            for (View view : ingredientViews) {
                CheckBox checkBox = view.findViewById(R.id.ingredientCheckbox);
                if (checkBox.isChecked()) {
                    selectedIngredients.add(checkBox.getText().toString());
                }
            }

            if (selectedIngredients.isEmpty()) {
                Toast.makeText(this, "Please select at least one ingredient", Toast.LENGTH_SHORT).show();
                return;
            }

            try {
                // Convert selected ingredients to JSON
                JSONArray ingredientsJsonArray = new JSONArray();
                for (String ingredient : selectedIngredients) {
                    ingredientsJsonArray.put(ingredient);
                }

                JSONObject requestData = new JSONObject();
                requestData.put("ingredients", ingredientsJsonArray);
                requestData.put("user_id", currentUserId);
                // Send allergies as a JSON array
                JSONArray allergiesArray = new JSONArray();
                if (userAllergies != null && !userAllergies.isEmpty()) {
                    String[] allergies = userAllergies.split(",");
                    for (String allergy : allergies) {
                        String trimmed = allergy.trim();
                        if (!trimmed.isEmpty() && !trimmed.equalsIgnoreCase("None")) {
                            allergiesArray.put(trimmed);
                        }
                    }
                }
                requestData.put("allergies", allergiesArray);
                // FIX: send dietary_preferences as a JSON array
                JSONArray dietaryPrefsArray = new JSONArray();
                if (userDietaryPreferences != null && !userDietaryPreferences.isEmpty()) {
                    String[] prefs = userDietaryPreferences.split(",");
                    for (String pref : prefs) {
                        String trimmed = pref.trim();
                        if (!trimmed.isEmpty()) {
                            dietaryPrefsArray.put(trimmed);
                        }
                    }
                }
                requestData.put("dietary_preferences", dietaryPrefsArray);

                Log.d(TAG, "Sending request with data: " + requestData.toString());

                // Send request to Flask backend
                new Thread(() -> {
                    try {
                        java.net.URL url = new java.net.URL(ApiConfig.BASE_URL + "/recommend");
                        java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
                        conn.setRequestMethod("POST");
                        conn.setRequestProperty("Content-Type", "application/json");
                        conn.setRequestProperty("Accept", "application/json");
                        conn.setDoOutput(true);
                        conn.setDoInput(true);

                        // Write the request body
                        try (java.io.OutputStream os = conn.getOutputStream()) {
                            byte[] input = requestData.toString().getBytes("utf-8");
                            os.write(input, 0, input.length);
                        }

                        // Get the response
                        int responseCode = conn.getResponseCode();
                        String response;
                        try (java.io.BufferedReader br = new java.io.BufferedReader(
                                new java.io.InputStreamReader(
                                    responseCode == HttpURLConnection.HTTP_OK ? 
                                    conn.getInputStream() : conn.getErrorStream(), "utf-8"))) {
                            StringBuilder responseBuilder = new StringBuilder();
                            String responseLine;
                            while ((responseLine = br.readLine()) != null) {
                                responseBuilder.append(responseLine.trim());
                            }
                            response = responseBuilder.toString();
                        }

                        if (responseCode == HttpURLConnection.HTTP_OK) {
                            // Pass to RecipeResultsActivity
                            runOnUiThread(() -> {
                                Intent intent = new Intent(AvailableIngredientsActivity.this, RecipeResultsActivity.class);
                                intent.putExtra("recipes_json", response);
                                intent.putExtra("user_id", currentUserId);
                                startActivity(intent);
                            });
                        } else {
                            Log.e(TAG, "Server returned error code: " + responseCode + " with response: " + response);
                            runOnUiThread(() -> {
                                if (response.contains("No mapped recipes found")) {
                                    Toast.makeText(this, "No recipes found for selected ingredients. Please try different ingredients.", Toast.LENGTH_LONG).show();
                                } else {
                                    Toast.makeText(this, "Server error: " + responseCode, Toast.LENGTH_SHORT).show();
                                }
                            });
                        }

                        conn.disconnect();
                    } catch (Exception e) {
                        Log.e(TAG, "Error sending request to Flask backend", e);
                        runOnUiThread(() ->
                            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                        );
                    }
                }).start();
            } catch (Exception e) {
                Log.e(TAG, "Error preparing request", e);
            }
        });
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void initializeMappings() {
        // Map ingredient names to IDs
        ingredientToIdMap = new HashMap<>();
        ingredientToIdMap.put("Chicken breast", 1);
        ingredientToIdMap.put("Tomatoes", 2);
        ingredientToIdMap.put("Onions", 3);
        ingredientToIdMap.put("Garlic", 4);
        ingredientToIdMap.put("Potatoes", 5);
        ingredientToIdMap.put("Carrots", 6);
        ingredientToIdMap.put("Spinach", 7);
        ingredientToIdMap.put("Rice", 8);
        ingredientToIdMap.put("Eggs", 9);
        ingredientToIdMap.put("Milk", 10);
        // Add more ingredients as needed
    }

    private void setupNavigation() {
        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();

            if (id == R.id.nav_home) {
                Intent intent = new Intent(this, MainActivity.class);
                startActivity(intent);
                finish();
            } else if (id == R.id.nav_meal_planner) {
                Intent intent = new Intent(this, MealPlannerActivity.class);
                startActivity(intent);
                finish();
            } else if (id == R.id.nav_recipes) {
                // Already in recipes, do nothing
            } else if (id == R.id.nav_shopping) {
                // Start Shopping List Activity
                Intent intent = new Intent(this, ShoppingListActivity.class);
                startActivity(intent);
                finish();
            } else if (id == R.id.nav_profile) {
                // Start Profile Activity
                Intent intent = new Intent(this, ProfileActivity.class);
                startActivity(intent);
                finish();
            } else if (id == R.id.nav_saved_recipes) {
                Intent intent = new Intent(this, SavedRecipeActivity.class);
                startActivity(intent);
                finish();
            }else if (id == R.id.nav_logout) {
                Intent intent = new Intent(this, LoginActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                finish();
            }

            drawerLayout.closeDrawer(GravityCompat.END);
            return true;
        });
    }

    // Helper method to save ingredients to Firestore
    private void saveIngredientsToFirestore() {
        if (currentUserId == null || db == null) return;
        db.collection("users").document(currentUserId)
            .update("availableIngredients", new ArrayList<>(ingredients))
            .addOnSuccessListener(aVoid -> Log.d(TAG, "Ingredients updated"))
            .addOnFailureListener(e -> Log.e(TAG, "Error updating ingredients", e));
    }

    private void addDefaultIngredients() {
        try {
            String[] defaultIngredients = {
                "Chicken breast", "Tomatoes", "Onions", "Garlic",
                "Potatoes", "Carrots", "Spinach", "Rice", "Eggs", "Milk"
            };

            for (String ingredient : defaultIngredients) {
                addIngredientToList(ingredient, true); // Save to Firestore
            }
        } catch (Exception e) {
            Log.e(TAG, "addDefaultIngredients: Error adding default ingredients", e);
            throw e;
        }
    }

    // Overloaded method to control Firestore update
    private void addIngredientToList(String ingredient, boolean saveToFirestore) {
        try {
            if (!ingredients.contains(ingredient)) {
                ingredients.add(ingredient);
                View ingredientView = createIngredientView(ingredient);
                ingredientViews.add(ingredientView);
                ingredientsContainer.addView(ingredientView);
                if (saveToFirestore) saveIngredientsToFirestore();
            }
        } catch (Exception e) {
            Log.e(TAG, "addIngredientToList: Error adding ingredient: " + ingredient, e);
            throw e;
        }
    }

    // Old method for compatibility (default: save to Firestore)
    private void addIngredientToList(String ingredient) {
        addIngredientToList(ingredient, true);
    }

    private View createIngredientView(String ingredient) {
        try {
            View view = LayoutInflater.from(this).inflate(R.layout.item_ingredient, null);
            CheckBox checkBox = view.findViewById(R.id.ingredientCheckbox);
            checkBox.setText(ingredient);

            view.findViewById(R.id.removeButton).setOnClickListener(v -> {
                ingredientsContainer.removeView(view);
                ingredients.remove(ingredient);
                ingredientViews.remove(view);
                saveIngredientsToFirestore(); // Save after removing
            });

            return view;
        } catch (Exception e) {
            Log.e(TAG, "createIngredientView: Error creating view for ingredient: " + ingredient, e);
            throw e;
        }
    }

    private void filterIngredients(String query) {
        try {
            for (View view : ingredientViews) {
                CheckBox checkBox = view.findViewById(R.id.ingredientCheckbox);
                String ingredient = checkBox.getText().toString();
                if (ingredient.toLowerCase().contains(query.toLowerCase())) {
                    view.setVisibility(View.VISIBLE);
                } else {
                    view.setVisibility(View.GONE);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "filterIngredients: Error filtering ingredients", e);
        }
    }

    private void showAddIngredientDialog() {
        try {
            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            final EditText input = new EditText(this);
            builder.setTitle("Add New Ingredient")
                   .setView(input)
                   .setPositiveButton("Add", (dialog, which) -> {
                       String newIngredient = input.getText().toString().trim();
                       if (!newIngredient.isEmpty()) {
                           addIngredientToList(newIngredient);
                       }
                   })
                   .setNegativeButton("Cancel", null)
                   .show();
        } catch (Exception e) {
            Log.e(TAG, "showAddIngredientDialog: Error showing dialog", e);
        }
    }
}