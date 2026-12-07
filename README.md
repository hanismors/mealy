# Mealy — Personalized Recipe Recommender & Meal Planner

**Mealy** is a Final Year Project combining a native **Android (Java)** mobile app with a **Machine Learning (Neural Collaborative Filtering)** Flask backend and **Firebase** cloud storage. It recommends personalized recipes based on ingredients you already have at home while respecting your dietary preferences and allergies, and generates 7-day weekly meal plans.

---

## Architecture

```text
mealy/
├── android-app/    # Android Studio project (Java, Firebase Auth & Firestore, MPAndroidChart)
└── ml-backend/     # Python Flask API + TensorFlow/Keras NCF model & training notebook
```

### Key Features
- **Ingredient-Based AI Recommendations (`POST /recommend`)**: Select available ingredients from your pantry and get top-ranked personalized recipe recommendations predicted by a TensorFlow/Keras Neural Collaborative Filtering (NCF) model.
- **7-Day Weekly Meal Planner (`POST /meal-plan`)**: Generates daily breakfast, lunch, dinner, and snack plans filtered by dietary preferences (`Halal`, `Vegetarian`, `Vegan`, `Gluten-Free`, `Dairy-Free`, etc.) and allergies (`Peanut`, `Tree nuts`, `Milk`, `Egg`, `Wheat`, `Soy`, `Fish`, `Shellfish`).
- **Recipe Details & Nutrition Chart (`GET /recipe/<id>`)**: Displays ingredients, step-by-step instructions, cooking time, cuisine classification, and an interactive nutrition pie chart.
- **Saved Recipes & Shopping List**: Synced to Cloud Firestore per user.
- **Role-Based Admin Panel**: Admin users (`role: "admin"` in Firestore) can view users and send password reset emails.

---

## Getting Started

### 1. Set Up the ML Backend (`ml-backend/`)

> **Note on large files & secrets:** Datasets (`recipes_flags.csv`, `RAW_recipes.csv`), trained models (`ncf_recipe_model_final.h5`, `*.pkl`), and Firebase Admin service account JSON keys are excluded from Git for file-size and security reasons.

1. Place the required runtime files inside `ml-backend/`:
   - `ncf_recipe_model_final.h5` (trained using `this.ipynb`)
   - `recipes_flags.csv` (generated from `RAW_recipes.csv` using `flag.py`)
   - `scaler.pkl`, `user_id_map.pkl`, `recipe_id_map.pkl`, `flag_columns.pkl`, `continuous_cols.pkl`
   - Your Firebase Admin SDK JSON key (`mealy-b3140-firebase-adminsdk-*.json`)
2. Install Python dependencies (Python 3.12 recommended):
   ```bash
   cd ml-backend
   pip install -r requirements.txt
   ```
3. Run the Flask server:
   ```bash
   python app.py
   ```
   Wait ~1 minute for the dataset and Keras model to load. Open `http://localhost:5000/` to verify (`✅ Flask server is running!`).

### 2. Set Up the Android App (`android-app/`)

1. Open `android-app/` in **Android Studio**.
2. Add your Firebase config file at `android-app/app/google-services.json` (see `android-app/app/google-services.json.example`).
3. Configure the backend URL in `android-app/app/src/main/java/com/example/first/ApiConfig.java`:
   - **Android Emulator**: keep `http://10.0.2.2:5000`
   - **Physical Android Device**: change to your PC's local IPv4 address (e.g., `http://192.168.1.10:5000`) on the same Wi-Fi/hotspot.
4. Sync Gradle and run the app.

---

## Tech Stack
- **Mobile**: Android (Java), ViewBinding, Material Components, Glide, MPAndroidChart
- **Cloud / Auth**: Firebase Authentication, Cloud Firestore
- **Backend / ML**: Python, Flask, Flask-CORS, TensorFlow / Keras (NCF), Pandas, NumPy, Scikit-learn, Joblib
