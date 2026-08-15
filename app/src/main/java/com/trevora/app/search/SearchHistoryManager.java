package com.trevora.app.search;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

/**
 * Manager for saving, retrieving, and managing recent search query history.
 */
public class SearchHistoryManager {

    private static final String PREF_NAME = "trevora_search_history_prefs";
    private static final String KEY_HISTORY = "search_history_json";
    private static final int MAX_HISTORY_SIZE = 10;

    public static void saveSearchQuery(Context context, String query) {
        if (context == null || query == null || query.trim().isEmpty()) return;

        query = query.trim();
        List<String> history = getSearchHistory(context);

        history.remove(query);
        history.add(0, query);

        if (history.size() > MAX_HISTORY_SIZE) {
            history = history.subList(0, MAX_HISTORY_SIZE);
        }

        JSONArray array = new JSONArray();
        for (String item : history) {
            array.put(item);
        }

        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_HISTORY, array.toString()).apply();
    }

    public static List<String> getSearchHistory(Context context) {
        List<String> history = new ArrayList<>();
        if (context == null) return history;

        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String jsonStr = prefs.getString(KEY_HISTORY, "[]");

        try {
            JSONArray array = new JSONArray(jsonStr);
            for (int i = 0; i < array.length(); i++) {
                history.add(array.getString(i));
            }
        } catch (Exception ignored) {}

        return history;
    }

    public static void clearSearchHistory(Context context) {
        if (context == null) return;
        SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().remove(KEY_HISTORY).apply();
    }
}
