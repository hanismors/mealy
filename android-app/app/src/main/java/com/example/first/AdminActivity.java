package com.example.first;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.navigation.NavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import java.util.ArrayList;
import java.util.List;
import android.app.AlertDialog;
import android.text.InputType;
import android.widget.EditText;
import android.view.ViewGroup;
import androidx.appcompat.widget.Toolbar;

public class AdminActivity extends AppCompatActivity {
    private RecyclerView recyclerViewUsers;
    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private UserAdapter userAdapter;
    private List<User> userList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);

        Toolbar toolbar = findViewById(R.id.adminToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        recyclerViewUsers = findViewById(R.id.recyclerViewUsers);
        recyclerViewUsers.setLayoutManager(new LinearLayoutManager(this));
        userAdapter = new UserAdapter(userList);
        recyclerViewUsers.setAdapter(userAdapter);
        fetchAllUsers();

        drawerLayout = findViewById(R.id.drawerLayout);
        navigationView = findViewById(R.id.navigationView);

        // Set nav header if not set in XML
        if (navigationView.getHeaderCount() == 0) {
            navigationView.inflateHeaderView(R.layout.nav_header);
        }
        // Set up navigation drawer menu click listener
        navigationView.setNavigationItemSelectedListener(item -> setupNavigation(item));

        // --- Ensure menu button opens drawer ---
        View btnMenu = findViewById(R.id.btnMenu);
        if (btnMenu != null && drawerLayout != null) {
            btnMenu.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    drawerLayout.openDrawer(GravityCompat.END);
                }
            });
        } else {
            Toast.makeText(this, "Menu button or drawer not found", Toast.LENGTH_SHORT).show();
        }

        // Check if user is admin, otherwise redirect
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            FirebaseFirestore.getInstance().collection("users").document(user.getUid()).get()
                .addOnSuccessListener(documentSnapshot -> {
                    String role = documentSnapshot.getString("role");
                    if (!"admin".equals(role)) {
                        Toast.makeText(AdminActivity.this, "Access denied.", Toast.LENGTH_SHORT).show();
                        Intent intent = new Intent(AdminActivity.this, MainActivity.class);
                        startActivity(intent);
                        finish();
                    }
                });
        }

        // Hide all menu items except admin panel and Account (with Logout) for admin
        if (navigationView != null) {
            android.view.Menu menu = navigationView.getMenu();
            for (int i = 0; i < menu.size(); i++) {
                android.view.MenuItem item = menu.getItem(i);
                int id = item.getItemId();
                // Show only admin panel and Account (which contains logout)
                if (id != R.id.nav_admin_panel && !item.hasSubMenu()) {
                    item.setVisible(false);
                } else {
                    item.setVisible(true);
                }
                // If the item has a submenu (like Account), check its children
                if (item.hasSubMenu()) {
                    android.view.SubMenu subMenu = item.getSubMenu();
                    for (int j = 0; j < subMenu.size(); j++) {
                        android.view.MenuItem subItem = subMenu.getItem(j);
                        if (subItem.getItemId() != R.id.nav_logout) {
                            subItem.setVisible(false);
                        } else {
                            subItem.setVisible(true);
                        }
                    }
                }
            }
        }
    }


    private void fetchAllUsers() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("users").get().addOnCompleteListener(task -> {
            if (task.isSuccessful() && task.getResult() != null) {
                userList.clear();
                for (DocumentSnapshot document : task.getResult()) {
                    String username = document.getString("username");
                    String email = document.getString("email");
                    String userId = document.getId();
                    userList.add(new User(userId, username, email));
                }
                userAdapter.notifyDataSetChanged();
            } else {
                Toast.makeText(AdminActivity.this, "Failed to fetch users", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showUserOptionsDialog(User user) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("User Details");
        builder.setMessage("Username: " + user.username + "\nEmail: " + user.email);
        builder.setPositiveButton("Edit", (dialog, which) -> showEditUserDialog(user));
        builder.setNegativeButton("Delete", (dialog, which) -> confirmDeleteUser(user));
        builder.setNeutralButton("Reset Password", (dialog, which) -> sendPasswordReset(user.email));
        builder.show();
    }

    private void showEditUserDialog(User user) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Edit User");

        EditText usernameInput = new EditText(this);
        usernameInput.setInputType(InputType.TYPE_CLASS_TEXT);
        usernameInput.setHint("Username");
        usernameInput.setText(user.username);

        EditText emailInput = new EditText(this);
        emailInput.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        emailInput.setHint("Email");
        emailInput.setText(user.email);

        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.addView(usernameInput);
        layout.addView(emailInput);
        builder.setView(layout);

        builder.setPositiveButton("Save", (dialog, which) -> {
            String newUsername = usernameInput.getText().toString().trim();
            String newEmail = emailInput.getText().toString().trim();
            if (!newUsername.isEmpty() && !newEmail.isEmpty()) {
                FirebaseFirestore db = FirebaseFirestore.getInstance();
                db.collection("users").document(user.userId)
                        .update("username", newUsername, "email", newEmail)
                        .addOnSuccessListener(aVoid -> {
                            Toast.makeText(this, "User updated", Toast.LENGTH_SHORT).show();
                            fetchAllUsers();
                        })
                        .addOnFailureListener(e -> Toast.makeText(this, "Update failed", Toast.LENGTH_SHORT).show());
            } else {
                Toast.makeText(this, "Fields cannot be empty", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void confirmDeleteUser(User user) {
        new AlertDialog.Builder(this)
                .setTitle("Delete User")
                .setMessage("Are you sure you want to delete this user?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    FirebaseFirestore db = FirebaseFirestore.getInstance();
                    db.collection("users").document(user.userId).delete()
                            .addOnSuccessListener(aVoid -> {
                                Toast.makeText(this, "User deleted", Toast.LENGTH_SHORT).show();
                                fetchAllUsers();
                            })
                            .addOnFailureListener(e -> Toast.makeText(this, "Delete failed", Toast.LENGTH_SHORT).show());
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void sendPasswordReset(String email) {
        if (email == null || email.isEmpty()) {
            Toast.makeText(this, "No email for this user", Toast.LENGTH_SHORT).show();
            return;
        }
        FirebaseAuth.getInstance().sendPasswordResetEmail(email)
                .addOnSuccessListener(aVoid -> Toast.makeText(this, "Password reset email sent", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e -> Toast.makeText(this, "Failed to send reset email", Toast.LENGTH_SHORT).show());
    }

    // User data class
    static class User {
        String userId;
        String username;
        String email;
        User(String userId, String username, String email) {
            this.userId = userId;
            this.username = username;
            this.email = email;
        }
    }

    // RecyclerView Adapter
    class UserAdapter extends RecyclerView.Adapter<UserAdapter.UserViewHolder> {
        private List<User> users;
        UserAdapter(List<User> users) { this.users = users; }

        @NonNull
        @Override
        public UserViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_user_admin, parent, false);
            return new UserViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull UserViewHolder holder, int position) {
            User user = users.get(position);
            holder.tvUsername.setText(user.username);
            holder.tvEmail.setText(user.email);
            holder.btnUserActions.setOnClickListener(v -> showUserPopupMenu(v, user));
        }

        @Override
        public int getItemCount() { return users.size(); }

        class UserViewHolder extends RecyclerView.ViewHolder {
            TextView tvUsername, tvEmail;
            View btnUserActions;
            UserViewHolder(@NonNull View itemView) {
                super(itemView);
                tvUsername = itemView.findViewById(R.id.tvUsername);
                tvEmail = itemView.findViewById(R.id.tvEmail);
                btnUserActions = itemView.findViewById(R.id.btnUserActions);
            }
        }
    }

    private void showUserPopupMenu(View anchor, User user) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add("Edit");
        popup.getMenu().add("Delete");
        popup.getMenu().add("Reset Password");
        popup.setOnMenuItemClickListener(item -> {
            String title = item.getTitle().toString();
            if (title.equals("Edit")) showEditUserDialog(user);
            else if (title.equals("Delete")) confirmDeleteUser(user);
            else if (title.equals("Reset Password")) sendPasswordReset(user.email);
            return true;
        });
        popup.show();
    }

    private void setupClickListeners() {


        findViewById(R.id.btnMenu).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                drawerLayout.openDrawer(GravityCompat.END);//Open drawer
            }
        });
    }
    public boolean setupNavigation(@NonNull MenuItem item) {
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
            FirebaseAuth.getInstance().signOut();
            getSharedPreferences("MyPrefs", MODE_PRIVATE)
                .edit()
                .clear()
                .apply();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        } else if (id == R.id.nav_admin_panel) {
            // Do nothing
        }

        drawerLayout.closeDrawer(GravityCompat.END);
        return true;
    }
} 