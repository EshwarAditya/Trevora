package com.trevora.app.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.trevora.app.MainActivity;
import com.trevora.app.R;

public class OnboardingActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        com.trevora.app.util.ThemeManager.applyStoredTheme(this);
        setContentView(R.layout.activity_onboarding);

        TextView btnSkip = findViewById(R.id.btn_skip);
        Button btnExploreTrevora = findViewById(R.id.btn_explore_trevora);
        Button btnSignInCreateAccount = findViewById(R.id.btn_signin_create_account);

        View.OnClickListener openGuestMode = v -> {
            GuestSessionManager.setGuestMode(OnboardingActivity.this, true);
            Intent intent = new Intent(OnboardingActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
        };

        if (btnSkip != null) {
            btnSkip.setOnClickListener(openGuestMode);
        }

        if (btnExploreTrevora != null) {
            btnExploreTrevora.setOnClickListener(openGuestMode);
        }

        if (btnSignInCreateAccount != null) {
            btnSignInCreateAccount.setOnClickListener(v -> {
                Intent intent = new Intent(OnboardingActivity.this, LoginActivity.class);
                startActivity(intent);
            });
        }
    }
}
