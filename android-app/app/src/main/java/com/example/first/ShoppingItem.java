package com.example.first;

public class ShoppingItem {
    private String id;
    private String name;
    private int quantity;
    private String unit;
    private boolean isCompleted;
    private String userId;
    private String displayText; // Added for Firestore mapping

    public ShoppingItem() {
        // Required empty constructor for Firebase
    }

    public ShoppingItem(String name, int quantity, String unit, String userId) {
        this.name = name;
        this.quantity = quantity;
        this.unit = unit;
        this.userId = userId;
        this.isCompleted = false;
        updateDisplayText(); // Initialize displayText
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
        updateDisplayText(); // Update displayText when name changes
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
        updateDisplayText(); // Update displayText when quantity changes
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
        updateDisplayText(); // Update displayText when unit changes
    }

    public boolean isCompleted() {
        return isCompleted;
    }

    public void setCompleted(boolean completed) {
        isCompleted = completed;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    // Added for Firestore mapping
    public String getDisplayText() {
        return displayText;
    }

    public void setDisplayText(String displayText) {
        this.displayText = displayText;
    }

    // Helper method to update displayText based on current values
    private void updateDisplayText() {
        if (unit != null && !unit.isEmpty()) {
            this.displayText = quantity + " " + unit + " " + name;
        } else {
            this.displayText = quantity + " " + name;
        }
    }

    // Legacy method for backward compatibility
    public String getDisplayTextLegacy() {
        if (unit != null && !unit.isEmpty()) {
            return quantity + " " + unit + " " + name;
        } else {
            return quantity + " " + name;
        }
    }
} 