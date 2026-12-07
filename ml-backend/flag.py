import pandas as pd
import re
import ast

# Load your dataset
recipes = pd.read_csv('RAW_recipes.csv')

# Convert string list of ingredients to actual list
recipes['ingredients'] = recipes['ingredients'].apply(ast.literal_eval)

# Ingredient classification dictionaries
non_halal_ingredients = [
    'pork', 'bacon', 'ham', 'lard', 'gelatin',
    'wine', 'beer', 'rum', 'vodka', 'alcohol', 'whiskey'
]

non_vegan_ingredients = [
    'chicken', 'beef', 'lamb', 'pork', 'fish', 'shrimp', 'crab',
    'egg', 'milk', 'cheese', 'butter', 'yogurt', 'honey', 'gelatin'
]

non_vegetarian_ingredients = [
    'chicken', 'beef', 'lamb', 'pork', 'fish', 'shrimp', 'crab'
]

gluten_ingredients = [
    'wheat', 'barley', 'rye', 'malt', 'brewer\'s yeast', 'triticale', 'semolina', 'farina', 'durum', 'spelt'
]

nut_ingredients = [
    'peanut', 'almond', 'walnut', 'cashew', 'pecan', 'pistachio', 'hazelnut', 'macadamia', 'brazil nut', 'nut'
]

dairy_ingredients = [
    'milk', 'cheese', 'butter', 'yogurt', 'cream', 'casein', 'whey', 'lactose'
]

egg_ingredients = [
    'egg', 'mayonnaise', 'albumin', 'meringue'
]

# Cleaning function (same as before)
def clean_ingredient(ingredient):
    ingredient = ingredient.lower()
    ingredient = re.sub(r'\(.*?\)', '', ingredient)  # remove text in parentheses
    ingredient = re.sub(r'[^a-z\s]', '', ingredient)  # remove special characters
    return ingredient.strip()

# Generic checker function
def contains_any(ingredients, keywords):
    return any(any(k in ing for k in keywords) for ing in ingredients)

# Classification functions
def classify_halal(ingredients):
    return int(not contains_any(ingredients, non_halal_ingredients))

def classify_vegan(ingredients):
    return int(not contains_any(ingredients, non_vegan_ingredients))

def classify_vegetarian(ingredients):
    return int(not contains_any(ingredients, non_vegetarian_ingredients))

def classify_gluten_free(ingredients):
    return int(not contains_any(ingredients, gluten_ingredients))

def classify_nut_free(ingredients):
    return int(not contains_any(ingredients, nut_ingredients))

def classify_dairy_free(ingredients):
    return int(not contains_any(ingredients, dairy_ingredients))

def classify_egg_free(ingredients):
    return int(not contains_any(ingredients, egg_ingredients))


recipes['clean_ingredients'] = recipes['ingredients'].apply(lambda ings: [clean_ingredient(i) for i in ings])

recipes['is_halal'] = recipes['clean_ingredients'].apply(classify_halal)
recipes['is_vegan'] = recipes['clean_ingredients'].apply(classify_vegan)
recipes['is_vegetarian'] = recipes['clean_ingredients'].apply(classify_vegetarian)
recipes['is_gluten_free'] = recipes['clean_ingredients'].apply(classify_gluten_free)
recipes['is_nut_free'] = recipes['clean_ingredients'].apply(classify_nut_free)
recipes['is_dairy_free'] = recipes['clean_ingredients'].apply(classify_dairy_free)
recipes['is_egg_free'] = recipes['clean_ingredients'].apply(classify_egg_free)

print(recipes[['name', 'is_halal', 'is_vegan', 'is_vegetarian', 'is_gluten_free', 'is_nut_free', 'is_dairy_free', 'is_egg_free']].head())
# Optional: Save to CSV
recipes.to_csv('recipes_flags.csv', index=False)
