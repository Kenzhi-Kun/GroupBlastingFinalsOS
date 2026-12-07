package com.example.finalsgroupblasting;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class LogIn extends AppCompatActivity {
    private EditText emailInput;
    private EditText passwordInput;
    private Button loginButton;
    private ProgressBar progressBar;
    private Button backButton;

    private TextView forgotPassword;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        this.getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getSupportActionBar().hide();
        setContentView(R.layout.log_in);

        mAuth = FirebaseAuth.getInstance();

        emailInput = findViewById(R.id.email_input);
        passwordInput = findViewById(R.id.password_input);
        loginButton = findViewById(R.id.login_button);
        progressBar = findViewById(R.id.login_progress_bar);
        backButton = findViewById(R.id.back2);
        forgotPassword = findViewById(R.id.forgot_Password);


        loginButton.setOnClickListener(v -> {
            validateAndLogin();
        });

        backButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(LogIn.this, MainActivity.class);
                startActivity(intent);
            }
        });
        forgotPassword.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(LogIn.this, ForgotPassword.class);
                startActivity(intent);
            }
        });

    }



    private void validateAndLogin() {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();


        if (email.isEmpty()) {
            emailInput.setError("Email is required");
            emailInput.requestFocus();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Please enter a valid email");
            emailInput.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            passwordInput.setError("Password is required");
            passwordInput.requestFocus();
            return;
        }

        loginUser(email, password);
    }

    private void loginUser(String email, String password) {
        progressBar.setVisibility(View.VISIBLE);
        loginButton.setEnabled(false);

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    progressBar.setVisibility(View.GONE);
                    loginButton.setEnabled(true);

                    if (task.isSuccessful()) {
                        loadUserProfile();
                    } else {
                        Toast.makeText(LogIn.this, "Authentication Failed: " + Objects.requireNonNull(task.getException()).getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void loadUserProfile() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            mAuth.signOut();
            Toast.makeText(this, "Unable to load account profile.", Toast.LENGTH_LONG).show();
            return;
        }

        DatabaseReference profileRef = FirebaseDatabase.getInstance()
                .getReference("users")
                .child(user.getUid());
        profileRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                if (!snapshot.exists()) {
                    createLegacyClientProfile(user, profileRef);
                    return;
                }

                routeByRole(
                        snapshot.child("role").getValue(String.class),
                        snapshot.child("verificationStatus").getValue(String.class)
                );
            }

            @Override
            public void onCancelled(DatabaseError error) {
                mAuth.signOut();
                Toast.makeText(LogIn.this, "Failed to load account profile: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void createLegacyClientProfile(FirebaseUser user, DatabaseReference profileRef) {
        Map<String, Object> profile = new HashMap<>();
        profile.put("uid", user.getUid());
        profile.put("email", user.getEmail() == null ? "" : user.getEmail());
        profile.put("displayName", user.getDisplayName() == null ? "" : user.getDisplayName());
        profile.put("role", "client");

        profileRef.setValue(profile).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                routeByRole("client", null);
            } else {
                mAuth.signOut();
                Toast.makeText(LogIn.this, "Account profile is missing and could not be created: " +
                        Objects.requireNonNull(task.getException()).getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void routeByRole(String role, String verificationStatus) {
        Intent intent;
        if ("admin".equals(role)) {
            intent = new Intent(this, AdminVerification.class);
        } else if ("lawyer".equals(role) && "approved".equals(verificationStatus)) {
            intent = new Intent(this, MainMenuLawyer.class);
        } else if ("lawyer".equals(role)) {
            mAuth.signOut();
            String message = "rejected".equals(verificationStatus)
                    ? "This lawyer account was not approved."
                    : "This lawyer account is awaiting administrator approval.";
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            return;
        } else if ("client".equals(role)) {
            intent = new Intent(this, HomeActivity.class);
        } else {
            mAuth.signOut();
            Toast.makeText(this, "Account role is invalid. Contact an administrator.", Toast.LENGTH_LONG).show();
            return;
        }

        Toast.makeText(this, "Login successful.", Toast.LENGTH_SHORT).show();
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }
}
