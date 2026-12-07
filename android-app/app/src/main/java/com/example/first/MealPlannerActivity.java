package com.example.first;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import com.example.first.RoleUtils;

public class MealPlannerActivity extends AppCompatActivity {
    private Button btnGenerate;
    private Button btnRegenerate;
    private LinearLayout mealPlannerContainer;
    private TabLayout tabDays;
    private RecyclerView rvMeals;
    private MealAdapter mealAdapter;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private String currentUserId;
    private String userAllergies;
    private String userDietaryPreferences;
    private List<DayPlan> weekPlan = new ArrayList<>();
    private String currentWeekKey;
    private android.widget.TextView tvWeekInfo;
    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private ImageButton btnMenu;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_meal_planner);
        // Restrict admin access
        String uid = getSharedPreferences("MyPrefs", MODE_PRIVATE).getString("user_id", null);
        if (uid != null) {
            RoleUtils.restrictAdminAccess(this, uid);
        }

        btnGenerate = findViewById(R.id.btn_generate_meal_planner);
        btnRegenerate = findViewById(R.id.btn_regenerate_meal_planner);
        mealPlannerContainer = findViewById(R.id.meal_planner_container);
        tabDays = findViewById(R.id.tab_days);
        rvMeals = findViewById(R.id.rv_meals);
        tvWeekInfo = findViewById(R.id.tv_week_info);
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());
        drawerLayout = findViewById(R.id.drawerLayout);
        navigationView = findViewById(R.id.navigationView);
        // Set nav header if not set in XML
        if (navigationView.getHeaderCount() == 0) {
            navigationView.inflateHeaderView(R.layout.nav_header);
        }
        rvMeals.setLayoutManager(new LinearLayoutManager(this));
        
        // Add some debugging for RecyclerView
        Log.d("MealPlanner", "RecyclerView initialized: " + (rvMeals != null));
        if (rvMeals != null) {
            Log.d("MealPlanner", "RecyclerView layout manager: " + rvMeals.getLayoutManager());
        }

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        if (mAuth.getCurrentUser() != null) {
            currentUserId = mAuth.getCurrentUser().getUid();
        } else {
            currentUserId = null;
        }
        
        // Generate current week key (format: YYYY-WW)
        currentWeekKey = getCurrentWeekKey();
        
        // Update week info display
        updateWeekInfoDisplay();

        // Hide generate button initially
        btnGenerate.setVisibility(View.GONE);
        
        btnRegenerate.setOnClickListener(v -> {
            // Force regenerate for current week
            fetchUserPreferencesAndGenerate(true);
        });

        // Setup navigation drawer
        setupNavigationDrawer();
        
        // Check if meal plan exists for current week
        checkAndLoadMealPlan();
    }

    private String getCurrentWeekKey() {
        Calendar calendar = Calendar.getInstance();
        int year = calendar.get(Calendar.YEAR);
        int week = calendar.get(Calendar.WEEK_OF_YEAR);
        return String.format(Locale.US, "%d-W%02d", year, week);
    }

    private void updateWeekInfoDisplay() {
        Calendar calendar = Calendar.getInstance();
        SimpleDateFormat dateFormat = new SimpleDateFormat("MMM dd", Locale.US);
        
        // Get start of week (Sunday)
        calendar.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY);
        String weekStart = dateFormat.format(calendar.getTime());
        
        // Get end of week (Saturday)
        calendar.set(Calendar.DAY_OF_WEEK, Calendar.SATURDAY);
        String weekEnd = dateFormat.format(calendar.getTime());
        
        String weekInfo = String.format("Week of %s - %s", weekStart, weekEnd);
        tvWeekInfo.setText(weekInfo);
    }

    private void checkAndLoadMealPlan() {
        Log.d("MealPlanner", "Checking meal plan for week: " + currentWeekKey);
        
        db.collection("users").document(currentUserId)
            .collection("meal_plans").document(currentWeekKey)
            .get()
            .addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists()) {
                    // Load existing meal plan
                    Log.d("MealPlanner", "Found existing meal plan for week: " + currentWeekKey);
                    loadMealPlanFromFirestore(documentSnapshot);
                } else {
                    // Generate new meal plan
                    Log.d("MealPlanner", "No existing meal plan found, generating new one");
                    Toast.makeText(this, "Generating new meal plan for this week", Toast.LENGTH_SHORT).show();
                    fetchUserPreferencesAndGenerate(false);
                }
            })
            .addOnFailureListener(e -> {
                Log.e("MealPlanner", "Error checking meal plan", e);
                Toast.makeText(this, "Error loading meal plan", Toast.LENGTH_SHORT).show();
                fetchUserPreferencesAndGenerate(false);
            });
    }

    private void loadMealPlanFromFirestore(com.google.firebase.firestore.DocumentSnapshot documentSnapshot) {
        try {
            String weekPlanJson = documentSnapshot.getString("week_plan");
            if (weekPlanJson != null) {
                parseAndDisplayMealPlan(weekPlanJson);
                Toast.makeText(this, "Loaded existing meal plan for this week", Toast.LENGTH_SHORT).show();
            } else {
                Log.w("MealPlanner", "Week plan JSON is null");
                fetchUserPreferencesAndGenerate(false);
            }
        } catch (Exception e) {
            Log.e("MealPlanner", "Error loading meal plan from Firestore", e);
            fetchUserPreferencesAndGenerate(false);
        }
    }

    private void fetchUserPreferencesAndGenerate(boolean forceRegenerate) {
        btnRegenerate.setEnabled(false);
        db.collection("users").document(currentUserId)
            .get()
            .addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists()) {
                    userAllergies = documentSnapshot.getString("allergy");
                    userDietaryPreferences = documentSnapshot.getString("dietaryPreference");
                    if (forceRegenerate) {
                        // Force regenerate even if plan exists
                        generateMealPlan();
                    } else {
                        // Only generate if no plan exists
                        generateMealPlan();
                    }
                } else {
                    btnRegenerate.setEnabled(true);
                    Toast.makeText(this, "User data not found", Toast.LENGTH_SHORT).show();
                }
            })
            .addOnFailureListener(e -> {
                btnRegenerate.setEnabled(true);
                Toast.makeText(this, "Failed to fetch user preferences", Toast.LENGTH_SHORT).show();
            });
    }

    private void generateMealPlan() {
        new Thread(() -> {
            try {
                JSONObject requestData = new JSONObject();
                requestData.put("user_id", currentUserId);
                requestData.put("allergies", userAllergies != null ? userAllergies : "");
                requestData.put("dietary_preferences", userDietaryPreferences != null ? userDietaryPreferences : "");
                Log.d("MealPlanner", "Request data: " + requestData.toString());
                URL url = new URL(ApiConfig.BASE_URL + "/meal-plan");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Accept", "application/json");
                conn.setDoOutput(true);
                conn.setDoInput(true);

                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = requestData.toString().getBytes("utf-8");
                    os.write(input, 0, input.length);
                    Log.d("MealPlanner", "Data sent to backend");
                }

                int responseCode = conn.getResponseCode();
                Log.d("MealPlanner", "Response code: " + responseCode);
                StringBuilder response = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(
                        responseCode == HttpURLConnection.HTTP_OK ? conn.getInputStream() : conn.getErrorStream(), "utf-8"))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        response.append(line.trim());
                    }
                }

                Log.d("MealPlanner", "Response body: " + response.toString());

                if (responseCode == HttpURLConnection.HTTP_OK) {
                    parseAndDisplayMealPlan(response.toString());
                    // Save to Firebase
                    saveMealPlanToFirestore(response.toString());
                } else {
                    runOnUiThread(() -> {
                        btnRegenerate.setEnabled(true);
                        Toast.makeText(this, "Failed to generate meal plan", Toast.LENGTH_SHORT).show();
                    });
                }
            } catch (Exception e) {
                Log.e("MealPlanner", "Network error", e);
                runOnUiThread(() -> {
                    btnRegenerate.setEnabled(true);
                    Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private void saveMealPlanToFirestore(String weekPlanJson) {
        Map<String, Object> mealPlanData = new HashMap<>();
        mealPlanData.put("week_plan", weekPlanJson);
        mealPlanData.put("generated_at", new Date());
        mealPlanData.put("week_key", currentWeekKey);

        db.collection("users").document(currentUserId)
            .collection("meal_plans").document(currentWeekKey)
            .set(mealPlanData)
            .addOnSuccessListener(aVoid -> {
                Log.d("MealPlanner", "Meal plan saved to Firestore for week: " + currentWeekKey);
                runOnUiThread(() -> {
                    Toast.makeText(this, "New meal plan generated and saved for this week", Toast.LENGTH_SHORT).show();
                });
            })
            .addOnFailureListener(e -> {
                Log.e("MealPlanner", "Error saving meal plan to Firestore", e);
                runOnUiThread(() -> {
                    Toast.makeText(this, "Error saving meal plan", Toast.LENGTH_SHORT).show();
                });
            });
    }

    private void parseAndDisplayMealPlan(String json) {
        try {
            Log.d("MealPlanner", "Starting to parse JSON: " + json.substring(0, Math.min(200, json.length())) + "...");
            JSONArray weekArray = new JSONArray(json);
            Log.d("MealPlanner", "Parsed JSON array with " + weekArray.length() + " days");
            
            weekPlan.clear();
            for (int i = 0; i < weekArray.length(); i++) {
                JSONObject dayObj = weekArray.getJSONObject(i);
                String day = dayObj.getString("day");
                JSONArray mealsArr = dayObj.getJSONArray("meals");
                Log.d("MealPlanner", "Day " + day + " has " + mealsArr.length() + " meals");
                
                List<Meal> meals = new ArrayList<>();
                for (int j = 0; j < mealsArr.length(); j++) {
                    JSONObject mealObj = mealsArr.getJSONObject(j);
                    Meal meal = new Meal();
                    if (mealObj.has("id")) meal.id = mealObj.getInt("id");
                    meal.type = capitalizeFirstLetter(mealObj.getString("type"));
                    meal.cuisine = capitalizeFirstLetter(mealObj.getString("cuisine"));
                    meal.name = capitalizeFirstLetter(mealObj.getString("name"));
                    meal.timeMinutes = mealObj.optInt("timeMinutes", 0);
                    meals.add(meal);
                    Log.d("MealPlanner", "Added meal: " + meal.name + " (" + meal.type + ")");
                }
                weekPlan.add(new DayPlan(day, meals));
            }
            
            Log.d("MealPlanner", "Successfully parsed " + weekPlan.size() + " days, calling showMealPlannerUI");
            runOnUiThread(this::showMealPlannerUI);
        } catch (Exception e) {
            Log.e("MealPlanner", "Error parsing meal plan", e);
            runOnUiThread(() -> {
                btnRegenerate.setEnabled(true);
                Toast.makeText(this, "Failed to parse meal plan: " + e.getMessage(), Toast.LENGTH_LONG).show();
            });
        }
    }

    private void showMealPlannerUI() {
        Log.d("MealPlanner", "showMealPlannerUI called with " + weekPlan.size() + " days");
        
        btnRegenerate.setVisibility(View.VISIBLE);
        btnRegenerate.setEnabled(true);
        mealPlannerContainer.setVisibility(View.VISIBLE);
        tabDays.removeAllTabs();
        
        for (DayPlan dayPlan : weekPlan) {
            tabDays.addTab(tabDays.newTab().setText(dayPlan.day));
            Log.d("MealPlanner", "Added tab for " + dayPlan.day + " with " + dayPlan.meals.size() + " meals");
        }
        
        if (!weekPlan.isEmpty()) {
            Log.d("MealPlanner", "Setting meals for first day");
            setMealsForDay(0);
        } else {
            Log.w("MealPlanner", "Week plan is empty!");
            Toast.makeText(this, "No meal plan data available", Toast.LENGTH_SHORT).show();
            btnRegenerate.setEnabled(true);
        }
        
        tabDays.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                Log.d("MealPlanner", "Tab selected: " + tab.getPosition());
                setMealsForDay(tab.getPosition());
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        
        Log.d("MealPlanner", "showMealPlannerUI completed");
    }

    private void setMealsForDay(int dayIndex) {
        Log.d("MealPlanner", "setMealsForDay called with index: " + dayIndex);
        
        if (dayIndex < 0 || dayIndex >= weekPlan.size()) {
            Log.w("MealPlanner", "Invalid day index: " + dayIndex + ", weekPlan size: " + weekPlan.size());
            return;
        }
        
        List<Meal> meals = weekPlan.get(dayIndex).meals;
        Log.d("MealPlanner", "Setting " + meals.size() + " meals for day " + weekPlan.get(dayIndex).day);
        
        if (mealAdapter == null) {
            Log.d("MealPlanner", "Creating new MealAdapter");
            mealAdapter = new MealAdapter(meals);
            rvMeals.setAdapter(mealAdapter);
        } else {
            Log.d("MealPlanner", "Updating existing MealAdapter");
            mealAdapter.setMeals(meals);
        }
        
        Log.d("MealPlanner", "setMealsForDay completed");
    }

    // --- Data Models ---
    public static class Meal {
        public int id;
        public String type;
        public String cuisine;
        public String name;
        public int timeMinutes;
    }
    public static class DayPlan {
        public String day;
        public List<Meal> meals;
        public DayPlan(String day, List<Meal> meals) {
            this.day = day;
            this.meals = meals;
        }
    }

    // Helper method to capitalize first letter of a string
    private String capitalizeFirstLetter(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return text.substring(0, 1).toUpperCase() + text.substring(1).toLowerCase();
    }

    private void setupNavigationDrawer() {
        // Setup menu button to open drawer
        btnMenu = findViewById(R.id.btnMenu);
        if (btnMenu != null) {
            btnMenu.setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.END));
        }

        // Setup navigation item selection
        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            
            if (id == R.id.nav_home) {
                Intent intent = new Intent(this, MainActivity.class);
                startActivity(intent);
                finish();
            } else if (id == R.id.nav_meal_planner) {
                // Already in meal planner, do nothing
            } else if (id == R.id.nav_recipes) {
                Intent intent = new Intent(this, AvailableIngredientsActivity.class);
                startActivity(intent);
                finish();
            } else if (id == R.id.nav_shopping) {
                Intent intent = new Intent(this, ShoppingListActivity.class);
                startActivity(intent);
                finish();
            } else if (id == R.id.nav_profile) {
                Intent intent = new Intent(this, ProfileActivity.class);
                startActivity(intent);
                finish();
            } else if (id == R.id.nav_saved_recipes) {
                Intent intent = new Intent(this, SavedRecipeActivity.class);
                startActivity(intent);
                finish();
            }else if (id == R.id.nav_logout) {
                // Handle logout
                mAuth.signOut();
                Intent intent = new Intent(this, LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
            
            drawerLayout.closeDrawer(GravityCompat.END);
            return true;
        });
    }
} 