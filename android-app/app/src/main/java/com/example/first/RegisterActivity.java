package com.example.first;

import static android.content.ContentValues.TAG;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import com.example.first.databinding.ActivityRegisterBinding;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import android.widget.EditText;
import android.app.AlertDialog;


public class RegisterActivity extends AppCompatActivity {
    private ActivityRegisterBinding binding;
    FirebaseAuth mAuth;
    ProgressBar progressBar;
    TextView textView;

    FirebaseFirestore db;
    String userID;
    private List<String> allergyList = new ArrayList<>();
    private String[] allergyOptions = {
            "None", "Peanut", "Tree nuts", "Milk", "Egg", "Wheat", "Soy", "Fish", "Shellfish"
    };

    private List<String> dietaryPreferenceList = new ArrayList<>();
    private String[] dietaryOptions = {
            "None", "Vegetarian", "Vegan", "Gluten-Free", "Dairy-Free", "Halal", "Kosher"
    };




    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(R.layout.activity_register);

        setContentView(binding.getRoot());
        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        progressBar = findViewById(R.id.progressBar);
        textView = findViewById(R.id.loginNow);

        textView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(getApplicationContext(), LoginActivity.class);
                startActivity(intent);
                finish();
            }
        });

        setupClickListeners();
    }

    // Method to show the allergy selection dialog
    private void showAllergyDialog() {
        boolean[] selected = new boolean[allergyOptions.length];
        List<String> selectedItems = new ArrayList<>();

        new AlertDialog.Builder(this)
                .setTitle("Select Allergies / Dislikes")
                .setMultiChoiceItems(allergyOptions, selected, (dialog, which, isChecked) -> {
                    if (isChecked) {
                        selectedItems.add(allergyOptions[which]);
                    } else {
                        selectedItems.remove(allergyOptions[which]);
                    }
                })
                .setPositiveButton("OK", (dialog, which) -> {
                    allergyList.clear();
                    allergyList.addAll(selectedItems);
                    binding.etAllergy.setText(TextUtils.join(", ", allergyList));
                })
                .setNeutralButton("Add Custom", (dialog, which) -> {
                    showAddCustomAllergyDialog();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // Method to show the add custom allergy dialog
    private void showAddCustomAllergyDialog() {
        final EditText input = new EditText(this);
        input.setHint("Enter custom allergy/dislike");

        new AlertDialog.Builder(this)
                .setTitle("Add Custom Allergy")
                .setView(input)
                .setPositiveButton("Add", (dialog, which) -> {
                    String customItem = input.getText().toString().trim();
                    if (!customItem.isEmpty()) {
                        allergyList.add(customItem);
                        binding.etAllergy.setText(TextUtils.join(", ", allergyList));
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showDietaryPreferenceDialog() {
        boolean[] selected = new boolean[dietaryOptions.length];
        List<String> selectedItems = new ArrayList<>();

        new AlertDialog.Builder(this)
                .setTitle("Select Dietary Preferences")
                .setMultiChoiceItems(dietaryOptions, selected, (dialog, which, isChecked) -> {
                    if (isChecked) {
                        selectedItems.add(dietaryOptions[which]);
                    } else {
                        selectedItems.remove(dietaryOptions[which]);
                    }
                })
                .setPositiveButton("OK", (dialog, which) -> {
                    dietaryPreferenceList.clear();
                    dietaryPreferenceList.addAll(selectedItems);
                    binding.etDietaryPreference.setText(TextUtils.join(", ", dietaryPreferenceList));
                })
                .setNeutralButton("Add Custom", (dialog, which) -> {
                    showAddCustomDietaryPreferenceDialog();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showAddCustomDietaryPreferenceDialog() {
        final EditText input = new EditText(this);
        input.setHint("Enter custom dietary preference");

        new AlertDialog.Builder(this)
                .setTitle("Add Custom Dietary Preference")
                .setView(input)
                .setPositiveButton("Add", (dialog, which) -> {
                    String customItem = input.getText().toString().trim();
                    if (!customItem.isEmpty()) {
                        dietaryPreferenceList.add(customItem);
                        binding.etDietaryPreference.setText(TextUtils.join(", ", dietaryPreferenceList));
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }





    private void setupClickListeners() {

        binding.etAllergy.setOnClickListener(v -> showAllergyDialog());
        binding.etDietaryPreference.setOnClickListener(v -> showDietaryPreferenceDialog());


        binding.btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        binding.btnRegister.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                progressBar.setVisibility(View.VISIBLE);
                String username = Objects.requireNonNull(binding.etUsername.getText()).toString();
                String email = Objects.requireNonNull(binding.etEmail.getText()).toString();
                String password = Objects.requireNonNull(binding.etPassword).getText().toString();
                String dietaryPreference = binding.etDietaryPreference.getText().toString();
                String allergy = binding.etAllergy.getText().toString();

                // Validate inputs before proceeding
                if (!validateInputs(username, email, password, dietaryPreference, allergy)) {
                    progressBar.setVisibility(View.GONE);
                    return;
                }

                mAuth.createUserWithEmailAndPassword(email, password)
                        .addOnCompleteListener(new OnCompleteListener<AuthResult>() {
                            @Override
                            public void onComplete(@NonNull Task<AuthResult> task) {
                                progressBar.setVisibility(View.GONE);
                                if (task.isSuccessful()) {
                                    Toast.makeText(RegisterActivity.this, "Registration successful!",
                                            Toast.LENGTH_SHORT).show();
                                    userID = Objects.requireNonNull(mAuth.getCurrentUser()).getUid();
                                    DocumentReference documentReference = db.collection("users").document(userID);

                                    // Convert allergy list to a comma-separated string
                                    String allergies = TextUtils.join(", ", allergyList);

                                    Map<String, Object> user = new HashMap<>();
                                    user.put("username", username);
                                    user.put("email", email);
                                    user.put("dietaryPreference", TextUtils.join(", ", dietaryPreferenceList));  // Save dietary preference
                                    user.put("allergy", TextUtils.join(", ", allergyList));  // Save allergy list
                                    user.put("role", "user"); // Add role field

                                    documentReference.set(user).addOnSuccessListener(new OnSuccessListener<Void>() {
                                        @Override
                                        public void onSuccess(Void aVoid) {
                                            Log.d(TAG, "onSuccess: user profile is created for " + userID);
                                        }
                                    });
                                } else {
                                    Toast.makeText(RegisterActivity.this, "Authentication failed.",
                                            Toast.LENGTH_SHORT).show();
                                }
                            }
                        });

            }
        });
    }


    private boolean validateInputs(String username, String email, String password, String dietaryPreference, String allergy) {

        // Join the allergy list into a comma-separated string for storage in Firestore
        String allergies = TextUtils.join(", ", allergyList);

        if (TextUtils.isEmpty(username)) {
            binding.tilUsername.setError("Username is required");
            return false;
        } else {
            binding.tilUsername.setError(null);
        }

        if (TextUtils.isEmpty(email)) {
            binding.tilEmail.setError("Email is required");
            return false;
        }
        binding.tilEmail.setError(null);

        if (TextUtils.isEmpty(password)) {
            binding.tilPassword.setError("Password is required");
            return false;
        }
        if (password.length() < 6) {
            binding.tilPassword.setError("Password must be at least 6 characters");
            return false;
        }
        binding.tilPassword.setError(null);

        if (TextUtils.isEmpty(dietaryPreference)) {
            binding.tilDietaryPreference.setError("Please select a dietary preference");
            return false;
        } else {
            binding.tilDietaryPreference.setError(null);
        }

        if (TextUtils.isEmpty(allergies)) {
            binding.tilAllergy.setError("Please select an allergy option");
            return false;
        } else {
            binding.tilAllergy.setError(null);
        }

        return true;
    }

} 