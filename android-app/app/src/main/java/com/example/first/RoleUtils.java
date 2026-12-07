package com.example.first;

import android.app.Activity;
import android.content.Intent;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

public class RoleUtils {
    public static void checkUserRoleAndRedirect(final Activity activity, String uid) {
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
            .addOnSuccessListener(new OnSuccessListener<DocumentSnapshot>() {
                @Override
                public void onSuccess(DocumentSnapshot documentSnapshot) {
                    if (documentSnapshot.exists()) {
                        String role = documentSnapshot.getString("role");
                        if (role != null) {
                            activity.getSharedPreferences("MyPrefs", Activity.MODE_PRIVATE)
                                    .edit()
                                    .putString("user_role", role)
                                    .apply();
                            if (role.equals("admin")) {
                                Toast.makeText(activity, "Welcome, Admin!", Toast.LENGTH_SHORT).show();
                                Intent intent = new Intent(activity, AdminActivity.class);
                                activity.startActivity(intent);
                                activity.finish();
                            } else {
                                Toast.makeText(activity, "Login successful!", Toast.LENGTH_SHORT).show();
                                Intent intent = new Intent(activity, MainActivity.class);
                                activity.startActivity(intent);
                                activity.finish();
                            }
                        }
                    }
                }
            })
            .addOnFailureListener(new OnFailureListener() {
                @Override
                public void onFailure(@NonNull Exception e) {
                    Toast.makeText(activity, "Failed to fetch user role.", Toast.LENGTH_SHORT).show();
                }
            });
    }

    public static void restrictAdminAccess(final Activity activity, String uid) {
        // Prevent redirect loop: do not redirect if already in AdminActivity
        if (activity instanceof AdminActivity) return;
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
            .addOnSuccessListener(new OnSuccessListener<DocumentSnapshot>() {
                @Override
                public void onSuccess(DocumentSnapshot documentSnapshot) {
                    if (documentSnapshot.exists()) {
                        String role = documentSnapshot.getString("role");
                        if ("admin".equals(role)) {
                            Intent intent = new Intent(activity, AdminActivity.class);
                            activity.startActivity(intent);
                            activity.finish();
                        }
                    }
                }
            });
    }
} 