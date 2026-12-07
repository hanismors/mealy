from flask import Flask, request, jsonify
from flask_cors import CORS
import pandas as pd
import numpy as np
import joblib
import ast
import os
import warnings
from typing import Dict, List, Set, Any
import time
import firebase_admin
from firebase_admin import credentials, firestore
os.environ['TF_ENABLE_ONEDNN_OPTS'] = '0'
os.environ['TF_CPP_MIN_LOG_LEVEL'] = '2'
import tensorflow as tf
import logging

app = Flask(__name__)
CORS(app)
logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

# Initialize Firebase Admin
cred = credentials.Certificate('mealy-b3140-firebase-adminsdk-fbsvc-908d0d2b74.json')
firebase_admin.initialize_app(cred)
db = firestore.client()

# Constants
NUTRITION_COLS = ['calories', 'total_fat', 'sugar', 'sodium', 'protein', 'saturated_fat', 'carbohydrates']

# Dietary preferences and allergies
DIETARY_PREFERENCES = {
    "vegetarian": "is_vegetarian",
    "vegan": "is_vegan",
    "gluten_free": "is_gluten_free",
    "dairy_free": "is_dairy_free",
    "halal": "is_halal",
    "nut_free": "is_nut_free",
    "egg_free": "is_egg_free"
}

ALLERGY_MAPPING = {
    "peanut": ["peanut", "peanuts"],
    "tree_nut": ["almond", "walnut", "cashew", "pecan", "pistachio", "hazelnut"],
    "milk": ["milk", "dairy", "cheese", "butter", "cream"],
    "egg": ["egg", "eggs"],
    "wheat": ["wheat", "flour"],
    "soy": ["soy", "soya", "tofu"],
    "fish": ["fish", "salmon", "tuna"],
    "shellfish": ["shrimp", "prawn", "crab", "lobster", "shellfish"]
}

# Load model and data files
logger.info("Loading model and data files...")
start_time = time.time()

try:
    model = tf.keras.models.load_model('ncf_recipe_model_final.h5', compile=False)
    scaler = joblib.load('scaler.pkl')
    user_id_map = joblib.load('user_id_map.pkl')
    recipe_id_map = joblib.load('recipe_id_map.pkl')
    flag_columns = joblib.load('flag_columns.pkl')
    continuous_cols = joblib.load('continuous_cols.pkl')
    feature_columns = continuous_cols + flag_columns

    # Load and prepare recipe data
    recipes_df = pd.read_csv('recipes_flags.csv')
    logger.info(f"Loaded {len(recipes_df)} recipes from recipes_flags.csv")
    logger.info("Model and data files loaded successfully")
except Exception as e:
    logger.error(f"Error loading model or data files: {str(e)}")
    raise

# Initialize missing dietary columns
for col in DIETARY_PREFERENCES.values():
    if col not in recipes_df.columns:
        recipes_df[col] = False

# Process ingredients and nutrition
with warnings.catch_warnings():
    warnings.simplefilter("ignore")
    try:
        recipes_df['ingredients'] = recipes_df['ingredients'].apply(
            lambda x: ast.literal_eval(x) if isinstance(x, str) else (x if isinstance(x, list) else [])
        )
        recipes_df['nutrition'] = recipes_df['nutrition'].apply(
            lambda x: ast.literal_eval(x) if isinstance(x, str) else (x if isinstance(x, list) else [0]*7)
        )
        # Expand nutrition columns but keep the original nutrition column
        nutrition_df = pd.DataFrame(recipes_df['nutrition'].tolist(), columns=NUTRITION_COLS)
        recipes_df = pd.concat([recipes_df.reset_index(drop=True), nutrition_df.reset_index(drop=True)], axis=1)
    except Exception as e:
        logger.error(f"Error processing ingredients/nutrition: {str(e)}")
        raise

# Create optimized lookup structures
recipes_selected = recipes_df[['id', 'name', 'ingredients'] + feature_columns].copy()
recipes_selected['ingredients_set'] = recipes_df['ingredients'].apply(
    lambda x: set(ing.lower() for ing in x) if isinstance(x, list) else set()
)

# Add meal type categorization (simplified)
def categorize_recipe_by_meal_type(recipe_name, ingredients, minutes, calories):
    """Categorize a recipe into meal types."""
    recipe_name_lower = str(recipe_name).lower()
    ingredients_lower = [str(ing).lower() for ing in ingredients] if isinstance(ingredients, list) else []
    
    # Simple categorization based on keywords
    breakfast_keywords = ['breakfast', 'pancake', 'waffle', 'oatmeal', 'cereal', 'toast', 'eggs', 'bacon']
    lunch_keywords = ['sandwich', 'salad', 'soup', 'wrap', 'burger', 'pizza', 'pasta', 'rice']
    dinner_keywords = ['chicken', 'beef', 'pork', 'fish', 'salmon', 'steak', 'roast', 'casserole']
    snack_keywords = ['snack', 'cookie', 'cake', 'bar', 'chip', 'dip', 'nuts', 'fruit']

    # Prevent cake from being classified as breakfast
    if 'cake' in recipe_name_lower:
        for keyword in snack_keywords:
            if keyword in recipe_name_lower or any(keyword in ing for ing in ingredients_lower):
                return 'snacks'
    
    for keyword in breakfast_keywords:
        if keyword in recipe_name_lower or any(keyword in ing for ing in ingredients_lower):
            return 'breakfast'
    for keyword in lunch_keywords:
        if keyword in recipe_name_lower or any(keyword in ing for ing in ingredients_lower):
            return 'lunch'
    for keyword in dinner_keywords:
        if keyword in recipe_name_lower or any(keyword in ing for ing in ingredients_lower):
            return 'dinner'
    for keyword in snack_keywords:
        if keyword in recipe_name_lower or any(keyword in ing for ing in ingredients_lower):
            return 'snacks'
    
    return 'lunch'  # Default

recipes_selected['meal_type'] = recipes_selected.apply(
    lambda row: categorize_recipe_by_meal_type(
        row['name'], 
        row['ingredients'], 
        row.get('minutes', 0),
        row.get('calories', 300)
    ), axis=1
)

logger.info(f"Data loaded in {time.time() - start_time:.2f} seconds")

def map_user_id(firebase_user_id: str) -> int:
    """Map Firebase user ID to encoded user ID."""
    return user_id_map.get(firebase_user_id, 0)

def preprocess_ingredients(input_ingredients: List[str]) -> Set[str]:
    """Convert input ingredients to a normalized set."""
    return set(ing.strip().lower() for ing in input_ingredients if ing.strip())

def get_matching_recipes(input_ingredients_set: Set[str]) -> pd.DataFrame:
    """Find recipes containing any of the input ingredients."""
    if not input_ingredients_set:
        return pd.DataFrame()
    
    mask = recipes_selected['ingredients_set'].apply(
        lambda x: not x.isdisjoint(input_ingredients_set) if isinstance(x, set) else False
    )
    return recipes_selected[mask].copy()

def prepare_features(matching_recipes: pd.DataFrame) -> tuple:
    """Prepare features for model prediction."""
    if matching_recipes.empty:
        return np.array([])
    
    with warnings.catch_warnings():
        warnings.simplefilter("ignore")
        cont_features = matching_recipes[continuous_cols].values.astype(np.float32)
        scaled_cont = scaler.transform(cont_features)
        flag_features = matching_recipes[flag_columns].values.astype(np.float32)
        return np.hstack([scaled_cont, flag_features])

def format_results(preds: np.ndarray, valid_recipes: pd.DataFrame) -> List[Dict[str, Any]]:
    """Format prediction results."""
    if len(preds) == 0:
        return []
    
    preds_scaled = 1 + 4 * (1 / (1 + np.exp(-preds)))
    results = []
    
    for i, (_, row) in enumerate(valid_recipes.iterrows()):
        recipe_data = {
            'id': int(row['id']),
            'name': row['name'],
            'predicted_rating': float(preds_scaled[i]),
            'ingredients': row['ingredients'],
            'minutes': int(row.get('minutes', 0)),
            'dietary_info': {
                'vegetarian': bool(row.get('is_vegetarian', False)),
                'vegan': bool(row.get('is_vegan', False)),
                'gluten_free': bool(row.get('is_gluten_free', False)),
                'dairy_free': bool(row.get('is_dairy_free', False)),
                'halal': bool(row.get('is_halal', False)),
                'kosher': bool(row.get('is_kosher', False)),
                'nut_free': bool(row.get('is_nut_free', False)),
                'egg_free': bool(row.get('is_egg_free', False))
            }
        }
        
        # Add steps if available
        try:
            if 'steps' in row and pd.notna(row['steps']):
                recipe_data['steps'] = ast.literal_eval(row['steps']) if isinstance(row['steps'], str) else row['steps']
            else:
                recipe_data['steps'] = ["No steps available"]
        except:
            recipe_data['steps'] = ["No steps available"]
            
        results.append(recipe_data)
    
    return sorted(results, key=lambda x: x['predicted_rating'], reverse=True)[:3]

def normalize_list_input(value) -> List[str]:
    """Normalize a list or comma-separated string into cleaned tokens."""
    if not value:
        return []
    if isinstance(value, str):
        items = [v.strip() for v in value.split(',')]
    elif isinstance(value, list):
        items = [str(v).strip() for v in value]
    else:
        return []
    return [item for item in items if item and item.lower() != 'none']

def normalize_key(text: str) -> str:
    """Normalize user preference/allergy labels (e.g. 'Gluten-Free' -> 'gluten_free', 'Tree nuts' -> 'tree_nut')."""
    key = text.strip().lower().replace('-', '_').replace(' ', '_')
    aliases = {
        'tree_nuts': 'tree_nut',
        'peanuts': 'peanut',
        'eggs': 'egg',
        'dairy': 'milk',
    }
    return aliases.get(key, key)

def filter_allergies(recipes_df: pd.DataFrame, allergies: List[str]) -> pd.DataFrame:
    """Filter out recipes containing allergenic ingredients."""
    normalized_allergies = [normalize_key(a) for a in normalize_list_input(allergies)]
    if not normalized_allergies or recipes_df.empty:
        return recipes_df
        
    allergy_keywords = set()
    for allergy in normalized_allergies:
        if allergy in ALLERGY_MAPPING:
            allergy_keywords.update(ALLERGY_MAPPING[allergy])
    
    if not allergy_keywords:
        return recipes_df
    
    filtered_df = recipes_df.copy()
    
    if 'is_nut_free' in filtered_df.columns and any(allergy in ['peanut', 'tree_nut'] for allergy in normalized_allergies):
        filtered_df = filtered_df[filtered_df['is_nut_free'] == True]
    
    if 'is_egg_free' in filtered_df.columns and 'egg' in normalized_allergies:
        filtered_df = filtered_df[filtered_df['is_egg_free'] == True]
    
    if 'is_dairy_free' in filtered_df.columns and 'milk' in normalized_allergies:
        filtered_df = filtered_df[filtered_df['is_dairy_free'] == True]
    
    mask = ~filtered_df['ingredients'].apply(
        lambda ings: any(
            any(allergy_kw in str(ing).lower() for allergy_kw in allergy_keywords)
            for ing in ings
        ) if isinstance(ings, list) else False
    )
    
    return filtered_df[mask]

def filter_dietary_prefs(recipes_df: pd.DataFrame, preferences: List[str]) -> pd.DataFrame:
    """Filter recipes based on dietary preferences."""
    normalized_prefs = [normalize_key(p) for p in normalize_list_input(preferences)]
    if not normalized_prefs or recipes_df.empty:
        return recipes_df
        
    filtered_df = recipes_df.copy()
    
    for pref in normalized_prefs:
        if pref in DIETARY_PREFERENCES:
            col_name = DIETARY_PREFERENCES[pref]
            if col_name in filtered_df.columns:
                filtered_df = filtered_df[filtered_df[col_name] == True]
    
    return filtered_df

def determine_cuisine(recipe_name: str, ingredients: List[str]) -> str:
    """Determine cuisine type based on recipe name and ingredients."""
    name_lower = str(recipe_name).lower()
    ingredients_lower = [str(ing).lower() for ing in ingredients] if isinstance(ingredients, list) else []
    
    cuisine_keywords = {
        'Italian': ['pasta', 'pizza', 'risotto', 'bruschetta', 'tiramisu', 'gnocchi', 'parmesan', 'mozzarella', 'basil', 'oregano'],
        'Mexican': ['taco', 'burrito', 'enchilada', 'quesadilla', 'guacamole', 'salsa', 'cilantro', 'lime', 'jalapeno', 'tortilla'],
        'Chinese': ['soy sauce', 'ginger', 'sesame oil', 'bok choy', 'wonton', 'dumpling', 'stir fry', 'kung pao', 'sweet and sour'],
        'Indian': ['curry', 'masala', 'naan', 'tandoori', 'biryani', 'dal', 'chutney', 'cardamom', 'cumin', 'turmeric'],
        'Japanese': ['sushi', 'miso', 'wasabi', 'tempura', 'teriyaki', 'udon', 'ramen', 'sake', 'mirin'],
        'Thai': ['lemongrass', 'fish sauce', 'coconut milk', 'pad thai', 'tom yum', 'green curry', 'red curry'],
        'Mediterranean': ['olive oil', 'feta', 'hummus', 'falafel', 'tabbouleh', 'tzatziki', 'pita'],
        'French': ['brie', 'croissant', 'ratatouille', 'coq au vin', 'beef bourguignon', 'quiche'],
        'American': ['burger', 'hot dog', 'mac and cheese', 'apple pie', 'barbecue', 'buffalo wings'],
        'Greek': ['feta', 'olive', 'yogurt', 'moussaka', 'souvlaki', 'baklava'],
        'Korean': ['kimchi', 'gochujang', 'bulgogi', 'bibimbap', 'kimbap', 'soju'],
        'Vietnamese': ['pho', 'banh mi', 'spring roll', 'fish sauce', 'rice noodle'],
        'Spanish': ['paella', 'tapas', 'chorizo', 'saffron', 'gazpacho'],
        'Middle Eastern': ['falafel', 'hummus', 'shawarma', 'tabbouleh', 'pita'],
        'Caribbean': ['jerk', 'plantain', 'coconut', 'rum', 'allspice'],
        'African': ['berbere', 'injera', 'couscous', 'harissa', 'tagine']
    }
    
    cuisine_scores = {}
    for cuisine, keywords in cuisine_keywords.items():
        score = 0
        for keyword in keywords:
            if keyword in name_lower:
                score += 3
            for ing in ingredients_lower:
                if keyword in ing:
                    score += 1
        cuisine_scores[cuisine] = score
    
    max_score = max(cuisine_scores.values())
    if max_score > 0:
        return max(cuisine_scores.items(), key=lambda x: x[1])[0]
    else:
        return 'International'

def generate_weekly_meal_plan_simple(user_id: str, allergies: List[str], dietary_prefs: List[str]) -> List[Dict[str, Any]]:
    """Generate a fast, simple weekly meal plan."""
    days = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday']
    meal_types = ['breakfast', 'lunch', 'dinner', 'snacks']
    week_plan = []
    used_recipe_ids = set()

    filtered_recipes = filter_allergies(recipes_selected, allergies)
    filtered_recipes = filter_dietary_prefs(filtered_recipes, dietary_prefs)
    recipes_by_meal = {mt: filtered_recipes[filtered_recipes['meal_type'] == mt].copy() for mt in meal_types}

    for day in days:
        day_meals = []
        for meal_type in meal_types:
            num_recipes = 2 if meal_type == 'snacks' else 1
            available = recipes_by_meal[meal_type][~recipes_by_meal[meal_type]['id'].isin(used_recipe_ids)]
            if not available.empty:
                selected = available.sample(n=min(num_recipes, len(available)), random_state=None)
                for _, recipe in selected.iterrows():
                    used_recipe_ids.add(recipe['id'])
                    meal = {
                        'id': int(recipe['id']),
                        'type': meal_type,
                        'cuisine': determine_cuisine(recipe['name'], recipe['ingredients']),
                        'name': recipe['name'],
                        'imageUrl': recipe.get('image_url', ''),
                        'timeMinutes': recipe.get('minutes', 30)
                    }
                    day_meals.append(meal)
            else:
                day_meals.append({
                    'id': 0,
                    'type': meal_type,
                    'cuisine': 'International',
                    'name': f'Delicious {meal_type.title()}',
                    'imageUrl': '',
                    'timeMinutes': 30
                })
        week_plan.append({'day': day, 'meals': day_meals})
    return week_plan

@app.route("/", methods=["GET"])
def home():
    return "✅ Flask server is running!"

@app.route("/recommend", methods=["POST"])
def recommend():
    start_time = time.time()
    try:
        data = request.get_json()
        if not data:
            return jsonify({'error': 'No data received'}), 400

        user_id = data.get('user_id')
        input_ingredients = data.get('ingredients', [])
        user_allergies = normalize_list_input(data.get('allergies', []))
        dietary_prefs = normalize_list_input(data.get('dietary_preferences', []))
        
        if not user_id or not input_ingredients:
            return jsonify({'error': 'Missing user_id or ingredients'}), 400

        input_ingredients_set = preprocess_ingredients(input_ingredients)
        user_enc = map_user_id(user_id)
        matching_recipes = get_matching_recipes(input_ingredients_set)
        
        if matching_recipes.empty:
            return jsonify({'error': 'No matching recipes found'}), 404
        
        matching_recipes = filter_allergies(matching_recipes, user_allergies)
        matching_recipes = filter_dietary_prefs(matching_recipes, dietary_prefs)
        
        if matching_recipes.empty:
            return jsonify({'error': 'No matching recipes found after applying dietary filters'}), 404

        features = prepare_features(matching_recipes)
        if len(features) == 0:
            return jsonify({'error': 'No valid features could be prepared'}), 404
        
        recipe_ids = matching_recipes['id'].map(recipe_id_map).values
        valid_mask = ~pd.isna(recipe_ids)
        valid_recipes = matching_recipes[valid_mask]
        
        if not valid_recipes.empty:
            preds = model.predict(
                [
                    np.full(len(valid_recipes), user_enc),
                    recipe_ids[valid_mask],
                    features[valid_mask]
                ],
                batch_size=min(256, len(valid_recipes)),
                verbose=0
            ).flatten()
            
            print("DEBUG: Raw model predictions:", preds)  # Debug line to check raw predictions
            
            results = format_results(preds, valid_recipes)
        else:
            results = []

        logger.info(f"Processed request in {time.time() - start_time:.2f} seconds")
        return jsonify({'predictions': results})

    except Exception as e:
        logger.error(f"Recommendation error: {str(e)}", exc_info=True)
        return jsonify({'error': 'Internal server error'}), 500

@app.route("/meal-plan", methods=["POST"])
def create_meal_plan():
    """Generate a weekly meal plan for a user."""
    start_time = time.time()
    try:
        data = request.get_json()
        if not data:
            return jsonify({'error': 'No data received'}), 400

        user_id = data.get('user_id')
        user_allergies = normalize_list_input(data.get('allergies', ''))
        dietary_prefs = normalize_list_input(data.get('dietary_preferences', ''))
        
        if not user_id:
            return jsonify({'error': 'Missing user_id'}), 400

        week_plan = generate_weekly_meal_plan_simple(user_id, user_allergies, dietary_prefs)
        
        logger.info(f"Generated meal plan in {time.time() - start_time:.2f} seconds")
        return jsonify(week_plan)

    except Exception as e:
        logger.error(f"Meal plan generation error: {str(e)}", exc_info=True)
        return jsonify({'error': 'Internal server error'}), 500

@app.route("/recipe/<int:recipe_id>", methods=["GET"])
def get_recipe_by_id(recipe_id):
    recipe_row = recipes_df[recipes_df['id'] == int(recipe_id)]
    if recipe_row.empty:
        return jsonify({"error": "Recipe not found"}), 404
    recipe = recipe_row.iloc[0]

    print("DEBUG: Nutrition for id", recipe_id, "=", recipe_row['nutrition'].values)
    print("DEBUG: Ingredients for id", recipe_id, "=", recipe_row['ingredients'].values)


    # Parse steps
    steps = []
    try:
        if 'steps' in recipe and pd.notna(recipe['steps']):
            if isinstance(recipe['steps'], str):
                steps = ast.literal_eval(recipe['steps'])
            else:
                steps = recipe['steps']
    except:
        steps = ["No steps available"]
    steps = [str(x) for x in steps] if isinstance(steps, list) else []

    # Parse ingredients
    ingredients = []
    try:
        val = recipe['ingredients']
        # If it's a list inside a list (e.g., [list([...])]), flatten it
        if isinstance(val, list) and len(val) == 1 and isinstance(val[0], list):
            ingredients = val[0]
        elif isinstance(val, list):
            ingredients = val
        elif isinstance(val, str):
            ingredients = ast.literal_eval(val)
        else:
            ingredients = []
    except Exception as e:
        print("Ingredients parse error:", e)
        ingredients = []
    ingredients = [str(x) for x in ingredients] if isinstance(ingredients, list) else []

    # Parse nutrition
    nutrition = []
    try:
        val = recipe['nutrition']
        if isinstance(val, str):
            val = val.strip()
            if val.startswith('[') and val.endswith(']'):
                nutrition = ast.literal_eval(val)
            else:
                nutrition = []
        elif isinstance(val, (list, tuple)):
            nutrition = list(val)
        else:
            nutrition = [float(val)] * 7  # fallback
    except Exception as e:
        print("Nutrition parse error:", e)
        nutrition = []
    nutrition = [float(x) for x in nutrition] if isinstance(nutrition, list) else []

    return jsonify({
        "id": int(recipe['id']),
        "name": str(recipe['name']),
        "minutes": int(recipe.get('minutes', 0)),
        "contributor_id": str(recipe.get('contributor_id', '')),
        "submitted": str(recipe.get('submitted', '')),
        "tags": str(recipe.get('tags', '')),
        "nutrition": nutrition,
        "n_steps": int(recipe.get('n_steps', 0)),
        "steps": steps,
        "description": str(recipe.get('description', '')),
        "ingredients": ingredients,
        "cuisine": determine_cuisine(str(recipe['name']), ingredients),
    })

if __name__ == "__main__":
    app.run(host="0.0.0.0", port=5000, debug=False)