package com.trevora.app.ui.favorite;

import android.content.Context;
import android.content.Intent;

/**
 * Backward-compatibility subclass extending FavoriteDestinationsActivity.
 * Ensures legacy intents or deep links opening FavoritePlacesActivity cleanly launch
 * the unified Favourite Destinations screen without crashes or NullPointerExceptions.
 */
public class FavoritePlacesActivity extends FavoriteDestinationsActivity {

    public static Intent newIntent(Context context) {
        return new Intent(context, FavoriteDestinationsActivity.class);
    }
}
