package com.example.first;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.navigation.NavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import java.util.ArrayList;
import java.util.List;
import com.example.first.RoleUtils;

public class ShoppingListActivity extends AppCompatActivity implements ShoppingListAdapter.OnItemClickListener {

    private RecyclerView recyclerViewShoppingList;
    private ShoppingListAdapter adapter;
    private List<ShoppingItem> shoppingItems;
    private LinearLayout emptyStateLayout;
    private FloatingActionButton fabAddItem;
    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private ImageButton btnMenu;

    private FirebaseFirestore firestore;
    private FirebaseAuth auth;
    private FirebaseUser user;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_shopping_list);
        // Restrict admin access
        String uid = getSharedPreferences("MyPrefs", MODE_PRIVATE).getString("user_id", null);
        if (uid != null) {
            RoleUtils.restrictAdminAccess(this, uid);
        }

        // Initialize Firebase
        firestore = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        user = auth.getCurrentUser(); // Still get user for data, but do not redirect if null

        // Initialize views
        recyclerViewShoppingList = findViewById(R.id.recyclerViewShoppingList);
        emptyStateLayout = findViewById(R.id.emptyStateLayout);
        fabAddItem = findViewById(R.id.fabAddItem);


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
            getSupportActionBar().setTitle("Shopping List");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        // Setup navigation drawer
        setupNavigationDrawer();

        // Setup RecyclerView
        shoppingItems = new ArrayList<>();
        adapter = new ShoppingListAdapter(shoppingItems, this);
        recyclerViewShoppingList.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewShoppingList.setAdapter(adapter);

        // Setup FAB
        if (fabAddItem != null) {
            fabAddItem.setOnClickListener(v -> showAddItemDialog());
        }

        // Load data
        loadShoppingList();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.shopping_list_menu, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem deleteItem = menu.findItem(R.id.action_delete_selected);
        if (deleteItem != null) {
            deleteItem.setVisible(adapter.hasSelectedItems());
        }
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_delete_selected) {
            deleteSelectedItems();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void deleteSelectedItems() {
        if (!adapter.hasSelectedItems()) {
            Toast.makeText(this, "No items selected", Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Delete Selected Items")
                .setMessage("Are you sure you want to delete all selected items?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    // Get selected items before removing them
                    List<ShoppingItem> selectedItems = new ArrayList<>();
                    for (ShoppingItem item : shoppingItems) {
                        if (item.isCompleted()) {
                            selectedItems.add(item);
                        }
                    }

                    // Delete from Firestore
                    for (ShoppingItem item : selectedItems) {
                        firestore.collection("shopping_lists")
                                .document(item.getId())
                                .delete();
                    }

                    // Remove from adapter
                    adapter.removeSelectedItems();
                    updateEmptyState();
                    invalidateOptionsMenu(); // Update menu visibility
                    Toast.makeText(this, "Selected items deleted", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void loadShoppingList() {
        if (user == null) return;

        firestore.collection("shopping_lists")
                .whereEqualTo("userId", user.getUid())
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    shoppingItems.clear();
                    for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                        ShoppingItem item = document.toObject(ShoppingItem.class);
                        if (item != null) {
                            item.setId(document.getId());
                            shoppingItems.add(item);
                        }
                    }
                    adapter.notifyDataSetChanged();
                    updateEmptyState();
                    invalidateOptionsMenu(); // Update menu visibility
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Failed to load shopping list", Toast.LENGTH_SHORT).show();
                });
    }

    private void updateEmptyState() {
        if (recyclerViewShoppingList == null || emptyStateLayout == null) {
            return;
        }
        
        if (shoppingItems.isEmpty()) {
            recyclerViewShoppingList.setVisibility(View.GONE);
            emptyStateLayout.setVisibility(View.VISIBLE);
        } else {
            recyclerViewShoppingList.setVisibility(View.VISIBLE);
            emptyStateLayout.setVisibility(View.GONE);
        }
    }

    private void showAddItemDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        LayoutInflater inflater = getLayoutInflater();
        View dialogView = inflater.inflate(R.layout.dialog_add_shopping_item, null);
        builder.setView(dialogView);

        EditText editTextItemName = dialogView.findViewById(R.id.editTextItemName);
        EditText editTextQuantity = dialogView.findViewById(R.id.editTextQuantity);
        EditText editTextUnit = dialogView.findViewById(R.id.editTextUnit);

        AlertDialog dialog = builder.create();

        dialogView.findViewById(R.id.buttonCancel).setOnClickListener(v -> dialog.dismiss());
        dialogView.findViewById(R.id.buttonAdd).setOnClickListener(v -> {
            String itemName = editTextItemName.getText().toString().trim();
            String quantityStr = editTextQuantity.getText().toString().trim();
            String unit = editTextUnit.getText().toString().trim();

            if (itemName.isEmpty()) {
                editTextItemName.setError("Item name is required");
                return;
            }

            if (quantityStr.isEmpty()) {
                editTextQuantity.setError("Quantity is required");
                return;
            }

            try {
                int quantity = Integer.parseInt(quantityStr);
                addShoppingItem(itemName, quantity, unit);
                dialog.dismiss();
            } catch (NumberFormatException e) {
                editTextQuantity.setError("Please enter a valid number");
            }
        });

        dialog.show();
    }

    private void addShoppingItem(String name, int quantity, String unit) {
        if (user == null) return;

        ShoppingItem newItem = new ShoppingItem(name, quantity, unit, user.getUid());

        firestore.collection("shopping_lists")
                .add(newItem)
                .addOnSuccessListener(documentReference -> {
                    newItem.setId(documentReference.getId());
                    shoppingItems.add(newItem);
                    adapter.notifyItemInserted(shoppingItems.size() - 1);
                    updateEmptyState();
                    Toast.makeText(this, "Item added to shopping list", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Failed to add item", Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public void onItemCheckedChanged(ShoppingItem item, boolean isChecked) {
        item.setCompleted(isChecked);
        
        DocumentReference itemRef = firestore.collection("shopping_lists").document(item.getId());
        itemRef.update("completed", isChecked)
                .addOnSuccessListener(aVoid -> {
                    adapter.notifyDataSetChanged();
                    invalidateOptionsMenu(); // Update menu visibility
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Failed to update item", Toast.LENGTH_SHORT).show();
                    // Revert the checkbox state
                    item.setCompleted(!isChecked);
                    adapter.notifyDataSetChanged();
                });
    }

    private void setupNavigationDrawer() {
        // Setup menu button to open drawer
        btnMenu = findViewById(R.id.btnMenu);
        if (btnMenu != null) {
            btnMenu.setOnClickListener(v -> drawerLayout.openDrawer(navigationView));
        }

        // Setup navigation item selection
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
                Intent intent = new Intent(this, AvailableIngredientsActivity.class);
                startActivity(intent);
                finish();
            } else if (id == R.id.nav_shopping) {
                // Already in shopping list, do nothing
            } else if (id == R.id.nav_profile) {
                Intent intent = new Intent(this, ProfileActivity.class);
                startActivity(intent);
                finish();
            } else if (id == R.id.nav_saved_recipes) {
                Intent intent = new Intent(this, SavedRecipeActivity.class);
                startActivity(intent);
                finish();
            }
            else if (id == R.id.nav_logout) {
                // Handle logout
                auth.signOut();
                Intent intent = new Intent(this, LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
            
            drawerLayout.closeDrawer(navigationView);
            return true;
        });
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
} 