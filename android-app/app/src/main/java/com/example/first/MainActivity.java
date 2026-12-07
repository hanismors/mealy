package com.example.first;

import static android.content.ContentValues.TAG;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.navigation.NavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Calendar;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import com.example.first.RoleUtils;


public class MainActivity extends AppCompatActivity {


    private DrawerLayout drawerLayout;
    private NavigationView navigationView;

    FirebaseFirestore firestore;
    FirebaseAuth auth;
    FirebaseUser user;
    TextView textView;
    RecyclerView rvTodayMeals;
    TodayMealAdapter todayMealAdapter;
    List<TodayMealAdapter.TodayMeal> todayMealsList = new ArrayList<>();


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        // Check login state
        boolean isLoggedIn = getSharedPreferences("MyPrefs", MODE_PRIVATE).getBoolean("isLoggedIn", false);
        if (!isLoggedIn) {
            Intent intent = new Intent(getApplicationContext(), LoginActivity.class);
            startActivity(intent);
            finish();
            return;
        }
        // Restrict admin access
        String uid = getSharedPreferences("MyPrefs", MODE_PRIVATE).getString("user_id", null);
        if (uid != null) {
            RoleUtils.restrictAdminAccess(this, uid);
        }
        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        textView = findViewById(R.id.user_name);
        rvTodayMeals = findViewById(R.id.rvTodayMeals);

        user = auth.getCurrentUser();

        fetchUsername();
        loadTodayMealPlan();

        setupViews();
        setupClickListeners();

        // Show admin menu item if user is admin (after setupViews)
        String userRole = getSharedPreferences("MyPrefs", MODE_PRIVATE).getString("user_role", "user");
        navigationView = findViewById(R.id.navigationView);
        if (navigationView != null) {
            MenuItem adminItem = navigationView.getMenu().findItem(R.id.nav_admin_panel);
            if (adminItem != null) {
                adminItem.setVisible("admin".equals(userRole));
            }
        }
    }




    private void fetchUsername() {
        if (user != null) {
            DocumentReference userRef = firestore.collection("users").document(user.getUid());
            userRef.get().addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists()) {
                    String username = documentSnapshot.getString("username");
                    if (username != null && !username.isEmpty()) {
                        textView.setText(username);
                    } else {
                        textView.setText("User"); // Fallback if username doesn't exist
                    }
                }
            }).addOnFailureListener(e -> {
                Log.w(TAG, "Error fetching username", e);
                textView.setText(user.getEmail()); // Fallback to email if error
            });
        }
    }

    private void loadTodayMealPlan() {
        if (user == null) return;

        Calendar calendar = Calendar.getInstance();
        int year = calendar.get(Calendar.YEAR);
        int week = calendar.get(Calendar.WEEK_OF_YEAR);
        String weekKey = String.format(Locale.US, "%d-W%02d", year, week);

        int today = calendar.get(Calendar.DAY_OF_WEEK);
        String dayName = getDayName(today);

        firestore.collection("users").document(user.getUid())
                .collection("meal_plans")
                .document(weekKey)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    todayMealsList.clear();
                    if (documentSnapshot.exists()) {
                        String weekPlanJson = documentSnapshot.getString("week_plan");
                        if (weekPlanJson != null) {
                            try {
                                org.json.JSONArray weekArray = new org.json.JSONArray(weekPlanJson);
                                for (int i = 0; i < weekArray.length(); i++) {
                                    org.json.JSONObject dayObj = weekArray.getJSONObject(i);
                                    String day = dayObj.getString("day");
                                    if (day.equalsIgnoreCase(dayName)) {
                                        org.json.JSONArray mealsArr = dayObj.getJSONArray("meals");
                                        for (int j = 0; j < mealsArr.length(); j++) {
                                            org.json.JSONObject mealObj = mealsArr.getJSONObject(j);
                                            int id = mealObj.getInt("id");
                                            String type = capitalizeFirstLetter(mealObj.getString("type"));
                                            String name = capitalizeFirstLetter(mealObj.getString("name"));
                                            todayMealsList.add(new TodayMealAdapter.TodayMeal(id, type, name));
                                        }
                                        Log.d(TAG, "Today's meals loaded: " + todayMealsList.size());
                                        break;
                                    }
                                }
                                todayMealAdapter.notifyDataSetChanged();
                                if (todayMealsList.isEmpty()) {
                                    todayMealsList.add(new TodayMealAdapter.TodayMeal(-1, "-", "No meal planned for today"));
                                    todayMealAdapter.notifyDataSetChanged();
                                }
                            } catch (Exception e) {
                                Log.w(TAG, "Error parsing meal plan JSON", e);
                                todayMealsList.add(new TodayMealAdapter.TodayMeal(-1, "-", "No meal planned for today"));
                                todayMealAdapter.notifyDataSetChanged();
                            }
                        } else {
                            todayMealsList.add(new TodayMealAdapter.TodayMeal(-1, "-", "No meal planned for today"));
                            todayMealAdapter.notifyDataSetChanged();
                        }
                    } else {
                        todayMealsList.add(new TodayMealAdapter.TodayMeal(-1, "-", "No meal planned for today"));
                        todayMealAdapter.notifyDataSetChanged();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "Error loading today's meal plan", e);
                    todayMealsList.add(new TodayMealAdapter.TodayMeal(-1, "-", "No meal planned for today"));
                    todayMealAdapter.notifyDataSetChanged();
                });
    }

    private String getDayName(int dayOfWeek) {
        switch (dayOfWeek) {
            case Calendar.SUNDAY: return "Sunday";
            case Calendar.MONDAY: return "Monday";
            case Calendar.TUESDAY: return "Tuesday";
            case Calendar.WEDNESDAY: return "Wednesday";
            case Calendar.THURSDAY: return "Thursday";
            case Calendar.FRIDAY: return "Friday";
            case Calendar.SATURDAY: return "Saturday";
            default: return "Monday";
        }
    }

    private void setupViews() {

        // Initialize DrawerLayout and NavigationView
        drawerLayout = findViewById(R.id.main); // Use the ID of your DrawerLayout
        navigationView = findViewById(R.id.navigationView);

        // Set up NavigationView item click listener
        navigationView.setNavigationItemSelectedListener(new NavigationView.OnNavigationItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                return onNavigationItemSelectedHandler(item);
            }
        });

        // Set the current date to textViewDate
        TextView textViewDate = findViewById(R.id.textViewDate);
        String currentDate = new SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(new Date());
        textViewDate.setText(currentDate);

        rvTodayMeals = findViewById(R.id.rvTodayMeals);
        rvTodayMeals.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
        todayMealAdapter = new TodayMealAdapter(todayMealsList, recipeId -> {
            Intent intent = new Intent(MainActivity.this, RecipeDetailActivity.class);
            intent.putExtra("recipe_id", recipeId);
            startActivity(intent);
        });
        rvTodayMeals.setAdapter(todayMealAdapter);
    }



    private void setupClickListeners() {
        findViewById(R.id.btnMenu).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                drawerLayout.openDrawer(GravityCompat.END);//Open drawer
            }
        });

        findViewById(R.id.btnMealPlan).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, MealPlannerActivity.class);
                startActivity(intent);
            }
        });

        findViewById(R.id.btnRecipes).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, AvailableIngredientsActivity.class);
                startActivity(intent);
            }
        });

        findViewById(R.id.btnShopList).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, ShoppingListActivity.class);
                startActivity(intent);
            }
        });

        findViewById(R.id.btnProfile).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, ProfileActivity.class);
                startActivity(intent);
            }
        });

        findViewById(R.id.btnSaveRecipe).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity.this, SavedRecipeActivity.class);
                startActivity(intent);
            }
        });
    }

    // Helper method to capitalize first letter of a string
    private String capitalizeFirstLetter(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return text.substring(0, 1).toUpperCase() + text.substring(1).toLowerCase();
    }

    public boolean onNavigationItemSelectedHandler(@NonNull MenuItem item) {
        // Handle navigation view item clicks here
        int id = item.getItemId();

        if (id == R.id.nav_home) {
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
        } else if (id == R.id.nav_meal_planner) {
            //Start MealPlannerActivity
            Intent intent = new Intent(this, MealPlannerActivity.class);
            startActivity(intent);
        } else if (id == R.id.nav_recipes) {
            // Start Available Ingredients Activity
            Intent intent = new Intent(this, AvailableIngredientsActivity.class);
            startActivity(intent);
        } else if (id == R.id.nav_shopping) {
            // Start Shopping List Activity
            Intent intent = new Intent(this, ShoppingListActivity.class);
            startActivity(intent);
        } else if (id == R.id.nav_profile) {
            // Start Profile Activity
            Intent intent = new Intent(this, ProfileActivity.class);
            startActivity(intent);
        } else if (id == R.id.nav_saved_recipes) {
            Intent intent = new Intent(this, SavedRecipeActivity.class);
            startActivity(intent);
        }
        else if (id == R.id.nav_logout) {
            // Handle logout
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        } else if (id == R.id.nav_admin_panel) {
            // Start AdminActivity
            Intent intent = new Intent(this, AdminActivity.class);
            startActivity(intent);
        }

        drawerLayout.closeDrawer(GravityCompat.END);
        return true;
    }

}
