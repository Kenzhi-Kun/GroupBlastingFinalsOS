package com.example.finalsgroupblasting;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class SignUp extends AppCompatActivity {

    private EditText editTextUsername;
    private EditText editTextEmail;
    private EditText editTextPassword;
    private Spinner accountTypeInput;
    private Button signUpButton;
    private Button backButton;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        this.getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getSupportActionBar().hide();
        setContentView(R.layout.sign_up_ui);

        editTextUsername = findViewById(R.id.userNameSignUpInput);
        editTextEmail = findViewById(R.id.emailSignUpInput);
        editTextPassword = findViewById(R.id.passwordSignUpInput);
        accountTypeInput = findViewById(R.id.accountTypeInput);
        signUpButton = findViewById(R.id.button);
        backButton = findViewById(R.id.back1);
        mAuth = FirebaseAuth.getInstance();

        ArrayAdapter<String> accountTypeAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                new String[]{"Client", "Lawyer"}
        );
        accountTypeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        accountTypeInput.setAdapter(accountTypeAdapter);

        signUpButton.setOnClickListener(v -> registerUser());

        backButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(SignUp.this, MainActivity.class);
                startActivity(intent);
            }
        });
    }

    private void registerUser() {
        String userName = editTextUsername.getText().toString().trim();
        String email = editTextEmail.getText().toString().trim();
        String password = editTextPassword.getText().toString();

        if (userName.isEmpty()) {
            editTextUsername.setError("Username is required");
            editTextUsername.requestFocus();
            return;
        }

        if (userName.length() < 4) {
            editTextUsername.setError("Username must be at least 4 characters");
            editTextUsername.requestFocus();
            return;
        }

        if (email.isEmpty()) {
            editTextEmail.setError("Email is required");
            editTextEmail.requestFocus();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            editTextEmail.setError("Please enter a valid email");
            editTextEmail.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            editTextPassword.setError("Password is required");
            editTextPassword.requestFocus();
            return;
        }

        if (password.length() < 8) {
            editTextPassword.setError("Password must be at least 8 characters");
            editTextPassword.requestFocus();
            return;
        }

        signUpButton.setEnabled(false);
        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user == null) {
                            signUpButton.setEnabled(true);
                            Toast.makeText(SignUp.this, "Sign up succeeded, but no user session was available.", Toast.LENGTH_LONG).show();
                            return;
                        }

                        String role = "Lawyer".equals(accountTypeInput.getSelectedItem().toString())
                                ? "lawyer"
                                : "client";
                        String verificationStatus = role.equals("lawyer") ? "pending" : null;
                        UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                                .setDisplayName(userName)
                                .build();
                        user.updateProfile(profileUpdates)
                                .addOnCompleteListener(profileTask -> {
                                    if (!profileTask.isSuccessful()) {
                                        signUpButton.setEnabled(true);
                                        mAuth.signOut();
                                        Toast.makeText(SignUp.this, "Failed to save profile: " +
                                                Objects.requireNonNull(profileTask.getException()).getMessage(), Toast.LENGTH_LONG).show();
                                        return;
                                    }

                                    Map<String, Object> profile = new HashMap<>();
                                    profile.put("uid", user.getUid());
                                    profile.put("email", email);
                                    profile.put("displayName", userName);
                                    profile.put("role", role);
                                    if (verificationStatus != null) {
                                        profile.put("verificationStatus", verificationStatus);
                                    }

                                    FirebaseDatabase.getInstance().getReference("users").child(user.getUid())
                                            .setValue(profile)
                                            .addOnCompleteListener(profileWriteTask -> {
                                                signUpButton.setEnabled(true);
                                                if (profileWriteTask.isSuccessful()) {
                                                    String message = role.equals("lawyer")
                                                            ? "Account created. A lawyer must be approved by an administrator before signing in."
                                                            : "Account created successfully.";
                                                    Toast.makeText(SignUp.this, message, Toast.LENGTH_LONG).show();
                                                    mAuth.signOut();
                                                    Intent intent = new Intent(SignUp.this, MainActivity.class);
                                                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                                                    startActivity(intent);
                                                    finish();
                                                } else {
                                                    mAuth.signOut();
                                                    Toast.makeText(SignUp.this, "Account created, but profile setup failed: " +
                                                            Objects.requireNonNull(profileWriteTask.getException()).getMessage(), Toast.LENGTH_LONG).show();
                                                }
                                            });
                                });
                    } else {
                        signUpButton.setEnabled(true);
                        Toast.makeText(SignUp.this, "Authentication failed: " + Objects.requireNonNull(task.getException()).getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }
}
