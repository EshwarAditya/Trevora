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

import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.trevora.app.MainActivity;
import com.trevora.app.R;
import com.trevora.app.firebase.FirebaseManager;
import com.trevora.app.firebase.UserSyncManager;

public class SignupActivity extends AppCompatActivity {

    private TextInputEditText inputFullName, inputEmail, inputPassword, inputConfirmPassword;
    private Button btnSignup;
    private TextView textLogin;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);

        inputFullName = findViewById(R.id.input_full_name);
        inputEmail = findViewById(R.id.input_email);
        inputPassword = findViewById(R.id.input_password);
        inputConfirmPassword = findViewById(R.id.input_confirm_password);
        btnSignup = findViewById(R.id.btn_signup);
        textLogin = findViewById(R.id.text_login);
        progressBar = findViewById(R.id.progress_bar);

        btnSignup.setOnClickListener(v -> signupUser());
        textLogin.setOnClickListener(v -> finish());
    }

    private void signupUser() {
        String fullName = inputFullName != null && inputFullName.getText() != null ? inputFullName.getText().toString().trim() : "";
        String email = inputEmail.getText().toString().trim();
        String password = inputPassword.getText().toString().trim();
        String confirmPassword = inputConfirmPassword.getText().toString().trim();

        if (TextUtils.isEmpty(fullName)) {
            inputFullName.setError("Enter your full name");
            inputFullName.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            inputEmail.setError("Enter a valid email address");
            inputEmail.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password) || password.length() < 6) {
            inputPassword.setError("Password must be at least 6 characters");
            inputPassword.requestFocus();
            return;
        }

        if (!password.equals(confirmPassword)) {
            inputConfirmPassword.setError("Passwords do not match");
            inputConfirmPassword.requestFocus();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnSignup.setEnabled(false);

        FirebaseManager.getInstance().getAuth().signUp(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        GuestSessionManager.clearGuestMode(getApplicationContext());
                        FirebaseUser user = FirebaseManager.getInstance().getAuth().getCurrentUser();
                        if (user != null && !TextUtils.isEmpty(fullName)) {
                            UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                                    .setDisplayName(fullName)
                                    .build();
                            user.updateProfile(profileUpdates);
                        }

                        UserSyncManager.getInstance().syncAndRestoreAllUserData(getApplicationContext(), new UserSyncManager.SyncCallback() {
                            @Override
                            public void onSuccess() {
                                progressBar.setVisibility(View.GONE);
                                btnSignup.setEnabled(true);
                                navigateToHome();
                            }

                            @Override
                            public void onError(Exception e) {
                                progressBar.setVisibility(View.GONE);
                                btnSignup.setEnabled(true);
                                navigateToHome();
                            }
                        });
                    } else {
                        progressBar.setVisibility(View.GONE);
                        btnSignup.setEnabled(true);
                        String errorMsg = task.getException() != null ? task.getException().getMessage() : "Registration error";
                        Toast.makeText(SignupActivity.this, "Sign Up Failed: " + errorMsg, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void navigateToHome() {
        Intent intent = new Intent(SignupActivity.this, MainActivity.class);
        startActivity(intent);
        finishAffinity();
    }
}
