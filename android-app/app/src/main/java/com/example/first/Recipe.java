package com.example.first;

import java.util.List;
import java.util.Map;

public class Recipe {
    public int id;
    public String name;
    public String description;
    public List<String> ingredients;
    public List<String> steps;
    public String instructions;
    public float score;
    public int minutes;
    public int n_ingredients;
    public int n_steps;
    public boolean is_vegan;
    public boolean is_vegetarian;
    public boolean is_halal;
    public boolean is_dairy_free;
    public boolean is_egg_free;
    public boolean is_nut_free;
    public boolean is_gluten_free;
    public Map<String, Double> nutrition;
    public List<String> tags;

    // Empty constructor
    public Recipe() {}

    public Recipe(String name, List<String> ingredients, String instructions, float score) {
        this.name = name;
        this.ingredients = ingredients;
        this.instructions = instructions;
        this.score = score;
    }

    // Getters
    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public float getScore() {
        return score;
    }

    public String getDescription() {
        return description != null ? description : "";
    }

    public String getInstructions() {
        return instructions;
    }

    public List<String> getIngredients() {
        return ingredients;
    }

    // Setters
    public void setId(int id) {
        this.id = id;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setScore(float score) {
        this.score = score;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setInstructions(String instructions) {
        this.instructions = instructions;
    }

    public void setIngredients(List<String> ingredients) {
        this.ingredients = ingredients;
    }
}