package com.trevora.app.auth;

import android.content.Context;

import com.trevora.app.firebase.FirebaseManager;

/**
 * Centralized Guest Access Guard for Trevora.
 * Single authority for verifying authentication and intercepting account-only actions.
 */
public class GuestAccessGuard {

    /**
     * Verifies user authentication before allowing access to personal features.
     *
     * @param context Current context (Activity / Fragment context)
     * @param onAuthenticated Callback executed if the user is signed in
     * @return true if user is authenticated (action allowed); false if guest (action guarded & prompt shown)
     */
    public static boolean check(Context context, Runnable onAuthenticated) {
        if (context == null) return false;

        boolean isLoggedIn = false;
        try {
            isLoggedIn = FirebaseManager.getInstance().getAuth().isLoggedIn();
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (isLoggedIn) {
            if (onAuthenticated != null) {
                onAuthenticated.run();
            }
            return true;
        }

        // Guest user -> show centralized sign-in prompt
        GuestModePrompt.showGuestPromptBottomSheet(context);
        return false;
    }

    /**
     * Boolean check without a callback. Shows sign-in prompt if user is a guest.
     *
     * @return true if user is authenticated; false if guest
     */
    public static boolean check(Context context) {
        return check(context, null);
    }
}
