package com.example.first;

/**
 * Central configuration for the Mealy Flask AI backend URL.
 *
 * - For Android Emulator: use "http://10.0.2.2:5000" (maps to your PC's localhost:5000).
 * - For a physical Android device on the same Wi-Fi/hotspot: replace with your PC's IPv4
 *   address from `ipconfig`, e.g., "http://192.168.1.10:5000".
 */
public final class ApiConfig {
    public static final String BASE_URL = "http://10.0.2.2:5000";

    private ApiConfig() {
        // Utility class
    }
}
