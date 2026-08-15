package com.trevora.app.auth;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.trevora.app.R;

public class GuestModePrompt {

    /**
     * Delegates check to Centralized GuestAccessGuard.
     * Returns true if prompt was shown to guest (blocking guest action); false if user is authenticated.
     */
    public static boolean showIfGuest(Context context, Runnable onAuthenticated) {
        return !GuestAccessGuard.check(context, onAuthenticated);
    }

    public static void showGuestPromptBottomSheet(Context context) {
        if (context == null) return;

        BottomSheetDialog dialog = new BottomSheetDialog(context, R.style.Widget_Trevora_BottomSheetDialog);
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_guest_prompt, null);
        dialog.setContentView(view);

        Button btnSignIn = view.findViewById(R.id.btn_guest_signin);
        Button btnContinue = view.findViewById(R.id.btn_guest_continue);

        if (btnSignIn != null) {
            btnSignIn.setOnClickListener(v -> {
                dialog.dismiss();
                Intent intent = new Intent(context, LoginActivity.class);
                context.startActivity(intent);
            });
        }

        if (btnContinue != null) {
            btnContinue.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }
}
