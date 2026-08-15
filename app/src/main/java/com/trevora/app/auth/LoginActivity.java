package com.trevora.app.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.trevora.app.MainActivity;
import com.trevora.app.R;
import com.trevora.app.firebase.FirebaseManager;
import com.trevora.app.firebase.UserSyncManager;
import com.google.android.material.textfield.TextInputEditText;

public class LoginActivity extends AppCompatActivity {

    private TextInputEditText inputEmail, inputPassword;
    private Button btnLogin;
    private TextView textSignup, textForgotPassword;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        inputEmail = findViewById(R.id.input_email);
        inputPassword = findViewById(R.id.input_password);
        btnLogin = findViewById(R.id.btn_login);
        textSignup = findViewById(R.id.text_signup);
        textForgotPassword = findViewById(R.id.text_forgot_password);
        progressBar = findViewById(R.id.progress_bar);

        btnLogin.setOnClickListener(v -> loginUser());

        textSignup.setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, SignupActivity.class));
        });

        textForgotPassword.setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, ForgotPasswordActivity.class));
        });
    }

    private void loginUser() {
        String email = inputEmail.getText().toString().trim();
        String password = inputPassword.getText().toString().trim();

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            inputEmail.setError("Enter a valid email address");
            inputEmail.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password)) {
            inputPassword.setError("Enter a password");
            inputPassword.requestFocus();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnLogin.setEnabled(false);

        FirebaseManager.getInstance().getAuth().signIn(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        GuestSessionManager.clearGuestMode(getApplicationContext());
                        // Restore complete user data (Profile, Trips, Photos, Notes, Calendar, Favorites, Analytics, Settings)
                        UserSyncManager.getInstance().syncAndRestoreAllUserData(getApplicationContext(), new UserSyncManager.SyncCallback() {
                            @Override
                            public void onSuccess() {
                                progressBar.setVisibility(View.GONE);
                                btnLogin.setEnabled(true);
                                startActivity(new Intent(LoginActivity.this, MainActivity.class));
                                finishAffinity();
                            }

                            @Override
                            public void onError(Exception e) {
                                progressBar.setVisibility(View.GONE);
                                btnLogin.setEnabled(true);
                                startActivity(new Intent(LoginActivity.this, MainActivity.class));
                                finishAffinity();
                            }
                        });
                    } else {
                        progressBar.setVisibility(View.GONE);
                        btnLogin.setEnabled(true);
                        Toast.makeText(LoginActivity.this, "Login Failed: " + (task.getException() != null ? task.getException().getMessage() : "Authentication error"), Toast.LENGTH_LONG).show();
                    }
                });
    }
}
