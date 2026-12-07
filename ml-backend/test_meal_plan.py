import requests
import json

def test_meal_plan():
    """Test the meal plan endpoint."""
    url = "http://localhost:5000/meal-plan"
    
    # Test data
    test_data = {
        "user_id": "test_user_123",
        "allergies": "peanut, dairy",
        "dietary_preferences": "vegetarian"
    }
    
    try:
        print("Sending request to meal plan endpoint...")
        response = requests.post(url, json=test_data, headers={'Content-Type': 'application/json'})
        
        print(f"Response status code: {response.status_code}")
        print(f"Response headers: {response.headers}")
        
        if response.status_code == 200:
            result = response.json()
            print(f"Success! Generated meal plan with {len(result)} days")
            
            # Print first day as example
            if result:
                first_day = result[0]
                print(f"\nFirst day: {first_day['day']}")
                print(f"Number of meals: {len(first_day['meals'])}")
                
                for meal in first_day['meals']:
                    meal_id = meal.get('id', 'No ID')
                    print(f"  - {meal['type']}: {meal['name']} (ID: {meal_id}) ({meal['cuisine']}) - {meal['timeMinutes']} min")
        else:
            print(f"Error: {response.text}")
            
    except Exception as e:
        print(f"Exception occurred: {e}")

def test_recipe_endpoint():
    """Test the recipe endpoint with a real recipe ID from meal plan."""
    url = "http://localhost:5000/recipe/137739"  # Use a different real ID from meal plan
    
    try:
        print("\nTesting recipe endpoint with ID 137739...")
        response = requests.get(url, headers={'Accept': 'application/json'})
        
        print(f"Response status code: {response.status_code}")
        
        if response.status_code == 200:
            result = response.json()
            print(f"Recipe found: {result.get('name', 'Unknown')}")
            print(f"Recipe ID: {result.get('id', 'No ID')}")
            print(f"Number of ingredients: {len(result.get('ingredients', []))}")
            print(f"Number of instructions: {len(result.get('instructions', []))}")
        else:
            print(f"Error: {response.text}")
            
    except Exception as e:
        print(f"Exception occurred: {e}")

def test_meal_plan_and_recipe():
    meal_plan_url = "http://localhost:5000/meal-plan"
    test_data = {
        "user_id": "test_user_123",
        "allergies": "peanut, dairy",
        "dietary_preferences": "vegetarian"
    }

    try:
        print("Sending request to meal plan endpoint...")
        response = requests.post(meal_plan_url, json=test_data)
        print(f"Meal plan response status: {response.status_code}")

        if response.status_code == 200:
            meal_plan = response.json()
            print(f"Generated {len(meal_plan)} days")

            # Grab first recipe ID from first day
            first_day = meal_plan[0]
            first_meal = first_day['meals'][0]
            recipe_id = first_meal['id']

            print(f"\nTesting recipe endpoint with ID {recipe_id}...")
            recipe_response = requests.get(f"http://localhost:5000/recipe?id={recipe_id}")
            print(f"Recipe status: {recipe_response.status_code}")

            if recipe_response.status_code == 200:
                recipe = recipe_response.json()
                print(f"Recipe name: {recipe.get('name', 'Unknown')}")
            else:
                print(f"Recipe error: {recipe_response.text}")
        else:
            print(f"Meal plan error: {response.text}")

    except Exception as e:
        print(f"Exception: {e}")


if __name__ == "__main__":
    test_meal_plan()
    test_recipe_endpoint() 