package com.example.first;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.first.databinding.ActivityLoginBinding;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class LoginActivity extends AppCompatActivity {
    private static final String TAG = "LoginActivity";
    private ActivityLoginBinding binding;
    FirebaseAuth mAuth;
    ProgressBar progressBar;
    TextView textView;



    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        mAuth = FirebaseAuth.getInstance();
        progressBar = findViewById(R.id.progressBar);

        // Hide error message initially
        TextView tvLoginError = findViewById(R.id.tvLoginError);
        tvLoginError.setVisibility(View.GONE);

        Log.d(TAG, "onCreate: LoginActivity started");
        setupClickListeners();
    }

    private void setupClickListeners() {
        binding.btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String email = binding.etEmail.getText().toString();
                String password = binding.etPassword.getText().toString();
                TextView tvLoginError = findViewById(R.id.tvLoginError);
                tvLoginError.setVisibility(View.GONE);

                Log.d(TAG, "Login button clicked. Email: " + email);
                Toast.makeText(LoginActivity.this, "Attempting login...", Toast.LENGTH_SHORT).show();

                if (TextUtils.isEmpty(email) || TextUtils.isEmpty(password)) {
                    String msg = "Please fill all fields";
                    Toast.makeText(LoginActivity.this, msg, Toast.LENGTH_SHORT).show();
                    tvLoginError.setText(msg);
                    tvLoginError.setVisibility(View.VISIBLE);
                    Log.w(TAG, "Login failed: empty fields");
                    return;
                }

                mAuth.signInWithEmailAndPassword(email, password)
                        .addOnCompleteListener(new OnCompleteListener<AuthResult>() {
                            @Override
                            public void onComplete(@NonNull Task<AuthResult> task) {
                                progressBar.setVisibility(View.VISIBLE);
                                if (task.isSuccessful()) {
                                    tvLoginError.setVisibility(View.GONE);
                                    FirebaseUser user = mAuth.getCurrentUser();
                                    Log.d(TAG, "Login successful for user: " + (user != null ? user.getUid() : "null"));
                                    Toast.makeText(LoginActivity.this, "Login successful!", Toast.LENGTH_SHORT).show();
                                    if (user != null) {
                                        // Save user ID in SharedPreferences
                                        getSharedPreferences("MyPrefs", MODE_PRIVATE)
                                                .edit()
                                                .putString("user_id", user.getUid())
                                                .putBoolean("isLoggedIn", true)
                                                .apply();

                                        // Fetch user role from Firestore and redirect accordingly
                                        RoleUtils.checkUserRoleAndRedirect(LoginActivity.this, user.getUid());
                                    }
                                } else {
                                    Exception e = task.getException();
                                    String msg;
                                    if (e != null) {
                                        Log.e(TAG, "Login failed: " + e.getMessage(), e);
                                        if (e instanceof com.google.firebase.auth.FirebaseAuthInvalidUserException) {
                                            msg = "Email not found. Please check your email.";
                                        } else if (e instanceof com.google.firebase.auth.FirebaseAuthInvalidCredentialsException) {
                                            msg = "Incorrect password. Please try again.";
                                        } else {
                                            msg = "Authentication failed: " + e.getLocalizedMessage();
                                        }
                                    } else {
                                        msg = "Authentication failed.";
                                        Log.e(TAG, "Login failed: unknown error");
                                    }
                                    Toast.makeText(LoginActivity.this, msg, Toast.LENGTH_SHORT).show();
                                    tvLoginError.setText(msg);
                                    tvLoginError.setVisibility(View.VISIBLE);
                                }
                            }
                        });
            }
        });

        binding.btnRegister.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
                startActivity(intent);
            }
        });
    }

    private boolean isValidCredentials(String email, String password) {
        // For testing purposes, accept any non-empty email/password
        // In a real app, you would check against a database or API
        return !TextUtils.isEmpty(email) && !TextUtils.isEmpty(password);
    }
} 