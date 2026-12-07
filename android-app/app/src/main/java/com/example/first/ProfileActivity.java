package com.example.first;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;
import android.widget.ImageButton;
import com.example.first.RoleUtils;

public class ProfileActivity extends AppCompatActivity {
    private TextInputEditText usernameEditText, emailEditText, dietaryPreferenceView, allergyView ;
    private View changePassBtn,username;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private FirebaseUser currentUser;
    private DrawerLayout drawerLayout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);
        // Restrict admin access
        String uid = getSharedPreferences("MyPrefs", MODE_PRIVATE).getString("user_id", null);
        if (uid != null) {
            RoleUtils.restrictAdminAccess(this, uid);
        }

        // Initialize Firebase instances
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        currentUser = mAuth.getCurrentUser(); // Still get user for profile, but do not redirect if null

        // Initialize views
        username = findViewById(R.id.tvProfileTitle);
        usernameEditText = findViewById(R.id.usernameEditText);
        emailEditText = findViewById(R.id.emailEditText);
        changePassBtn = findViewById(R.id.changePassword);
        MaterialButton saveButton = findViewById(R.id.saveButton);
        dietaryPreferenceView = findViewById(R.id.actvDietaryPreference); // same ID as RegisterActivity
        allergyView = findViewById(R.id.actvAllergy);
        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());


        // Initialize option views
        View dietaryPreferencesOption = findViewById(R.id.dietaryPreferencesOption);
        View allergyOption = findViewById(R.id.allergyOption);
        View savedRecipeOption = findViewById(R.id.savedRecipeOption);

        changePassBtn.setOnClickListener(v -> {
            showChangePasswordDialog();  // trigger dialog
        });
        
        if (dietaryPreferencesOption != null) {
            dietaryPreferencesOption.setOnClickListener(v ->
                Toast.makeText(ProfileActivity.this, "Dietary Preferences clicked", Toast.LENGTH_SHORT).show()
            );
        }
        if (allergyOption != null) {
            allergyOption.setOnClickListener(v ->
                Toast.makeText(ProfileActivity.this, "Allergy / Dislike Food clicked", Toast.LENGTH_SHORT).show()
            );
        }
        if (savedRecipeOption != null) {
            savedRecipeOption.setOnClickListener(v ->
                {
                    Intent intent = new Intent(ProfileActivity.this, SavedRecipeActivity.class);
                    startActivity(intent);
                }
            );
        }

        // Load user data
        loadUserData();
        setupViews();
        setupClickListeners();
        // Set up click listeners
        saveButton.setOnClickListener(v -> saveUserData());
    }

    private void showChangePasswordDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Change Password");

        // Create layout for dialog
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 40, 50, 10);

        // Input fields
        final EditText inputOldPassword = new EditText(this);
        inputOldPassword.setHint("Old Password");
        inputOldPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(inputOldPassword);

        final EditText inputNewPassword = new EditText(this);
        inputNewPassword.setHint("New Password");
        inputNewPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(inputNewPassword);

        builder.setView(layout);

        // Buttons
        builder.setPositiveButton("Change", (dialog, which) -> {
            String oldPass = inputOldPassword.getText().toString().trim();
            String newPass = inputNewPassword.getText().toString().trim();

            if (oldPass.isEmpty() || newPass.isEmpty()) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
                return;
            }

            changePassword(oldPass, newPass); // Call actual function
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());

        builder.show();
    }

    private void changePassword(String oldPassword, String newPassword) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null && user.getEmail() != null) {
            AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), oldPassword);

            user.reauthenticate(credential)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            user.updatePassword(newPassword)
                                    .addOnCompleteListener(updateTask -> {
                                        if (updateTask.isSuccessful()) {
                                            Toast.makeText(this, "Password updated successfully", Toast.LENGTH_SHORT).show();
                                        } else {
                                            Toast.makeText(this, "Failed to update password", Toast.LENGTH_SHORT).show();
                                        }
                                    });
                        } else {
                            Toast.makeText(this, "Old password incorrect", Toast.LENGTH_SHORT).show();
                        }
                    });
        }
    }



    private void loadUserData() {
        if (currentUser != null) {
            emailEditText.setText(currentUser.getEmail());
            emailEditText.setEnabled(false);
            // Load additional user data from Firestore
            db.collection("users").document(currentUser.getUid())
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        usernameEditText.setText(documentSnapshot.getString("username"));
                        dietaryPreferenceView.setText(documentSnapshot.getString("dietaryPreference"));
                        allergyView.setText(documentSnapshot.getString("allergy"));
                    }
                })
                .addOnFailureListener(e -> 
                    Toast.makeText(ProfileActivity.this, "Error loading profile data", Toast.LENGTH_SHORT).show()
                );
        }
    }

    private void saveUserData() {
        if (currentUser == null) return;

        String username = usernameEditText.getText().toString().trim();
        String email = emailEditText.getText().toString();
        String dietaryPreference = dietaryPreferenceView.getText().toString();
        String allergy = allergyView.getText().toString();

        if (username.isEmpty()) {
            usernameEditText.setError("Username is required");
            return;
        }

        // Check if email is changed
        String currentEmail = currentUser.getEmail();
        if (currentEmail != null && !currentEmail.equals(email)) {
            // Email changed, update in FirebaseAuth
            currentUser.updateEmail(email)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        // Also update Firestore
                        Map<String, Object> userData = new HashMap<>();
                        userData.put("username", username);
                        userData.put("email", email);
                        userData.put("dietaryPreference", dietaryPreference);
                        userData.put("allergy", allergy);
                        db.collection("users").document(currentUser.getUid())
                            .set(userData)
                            .addOnSuccessListener(aVoid ->
                                Toast.makeText(ProfileActivity.this, "Email updated. Please log in again.", Toast.LENGTH_SHORT).show()
                            )
                            .addOnFailureListener(e ->
                                Toast.makeText(ProfileActivity.this, "Error updating profile", Toast.LENGTH_SHORT).show()
                            );
                        // Sign out and redirect to login
                        FirebaseAuth.getInstance().signOut();
                        Intent intent = new Intent(ProfileActivity.this, LoginActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(intent);
                        finish();
                    } else {
                        Toast.makeText(ProfileActivity.this, "Failed to update email.", Toast.LENGTH_SHORT).show();
                    }
                });
            return;
        }

        // Email not changed, just update Firestore
        Map<String, Object> userData = new HashMap<>();
        userData.put("username", username);
        userData.put("email", email);
        userData.put("dietaryPreference", dietaryPreference);
        userData.put("allergy", allergy);

        db.collection("users").document(currentUser.getUid())
            .set(userData)
            .addOnSuccessListener(aVoid ->
                Toast.makeText(ProfileActivity.this, "Profile updated successfully", Toast.LENGTH_SHORT).show()
            )
            .addOnFailureListener(e ->
                Toast.makeText(ProfileActivity.this, "Error updating profile", Toast.LENGTH_SHORT).show()
            );
    }

    private void setupViews() {

        // Initialize DrawerLayout and NavigationView
        drawerLayout = findViewById(R.id.drawer_layout);
        NavigationView navigationView = findViewById(R.id.navigationView);
        // Set nav header if not set in XML
        if (navigationView.getHeaderCount() == 0) {
            navigationView.inflateHeaderView(R.layout.nav_header);
        }

        // Set up NavigationView item click listener
        navigationView.setNavigationItemSelectedListener(new NavigationView.OnNavigationItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                return onNavigationItemSelectedHandler(item);
            }
        });
    }

    private void setupClickListeners() {
        findViewById(R.id.btnMenu).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                drawerLayout.openDrawer(GravityCompat.END);//Open drawer
            }
        });
    }
    public boolean onNavigationItemSelectedHandler(@NonNull MenuItem item) {
        // Handle navigation view item clicks here
        int id = item.getItemId();

        if (id == R.id.nav_home) {
            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
        } else if (id == R.id.nav_meal_planner) {
            // Start MealPlannerActivity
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
        }else if (id == R.id.nav_logout) {
            // Handle logout
            getSharedPreferences("MyPrefs", MODE_PRIVATE)
                .edit()
                .putBoolean("isLoggedIn", false)
                .apply();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        }

        drawerLayout.closeDrawer(GravityCompat.END);
        return true;
    }
} 