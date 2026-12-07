package com.example.finalsgroupblasting;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;

public class AdminVerification extends AppCompatActivity {
    private final ArrayList<String> applicantLabels = new ArrayList<>();
    private final ArrayList<String> applicantUids = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private DatabaseReference usersRef;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_verification);

        ListView applicantList = findViewById(R.id.pendingLawyerList);
        Button logoutButton = findViewById(R.id.adminLogoutButton);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, applicantLabels);
        applicantList.setAdapter(adapter);
        usersRef = FirebaseDatabase.getInstance().getReference("users");

        applicantList.setOnItemClickListener((parent, view, position, id) -> showDecisionDialog(position));
        logoutButton.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(this, MainActivity.class));
            finish();
        });

        verifyAdministrator();
    }

    private void verifyAdministrator() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            finish();
            return;
        }

        usersRef.child(currentUser.getUid()).child("role")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (!"admin".equals(snapshot.getValue(String.class))) {
                            Toast.makeText(AdminVerification.this, "Administrator access is required.", Toast.LENGTH_LONG).show();
                            FirebaseAuth.getInstance().signOut();
                            finish();
                            return;
                        }
                        loadPendingLawyers();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Toast.makeText(AdminVerification.this, "Could not verify administrator: " +
                                error.getMessage(), Toast.LENGTH_LONG).show();
                        finish();
                    }
                });
    }

    private void loadPendingLawyers() {
        usersRef.orderByChild("verificationStatus").equalTo("pending")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        applicantLabels.clear();
                        applicantUids.clear();

                        for (DataSnapshot applicant : snapshot.getChildren()) {
                            String uid = applicant.getKey();
                            String name = applicant.child("displayName").getValue(String.class);
                            String email = applicant.child("email").getValue(String.class);
                            if (uid == null || !"lawyer".equals(applicant.child("role").getValue(String.class))) {
                                continue;
                            }

                            applicantUids.add(uid);
                            applicantLabels.add((name == null || name.isEmpty() ? "Lawyer applicant" : name)
                                    + "\n" + (email == null ? "" : email));
                        }
                        adapter.notifyDataSetChanged();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Toast.makeText(AdminVerification.this, "Could not load lawyer applications: " +
                                error.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void showDecisionDialog(int position) {
        if (position < 0 || position >= applicantUids.size()) {
            return;
        }

        String uid = applicantUids.get(position);
        new AlertDialog.Builder(this)
                .setTitle("Review lawyer application")
                .setMessage(applicantLabels.get(position))
                .setPositiveButton("Approve", (dialog, which) -> updateStatus(uid, "approved"))
                .setNegativeButton("Reject", (dialog, which) -> updateStatus(uid, "rejected"))
                .setNeutralButton("Cancel", null)
                .show();
    }

    private void updateStatus(String uid, String status) {
        usersRef.child(uid).child("verificationStatus").setValue(status)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Lawyer application " + status + ".", Toast.LENGTH_SHORT).show();
                    loadPendingLawyers();
                })
                .addOnFailureListener(error ->
                        Toast.makeText(this, "Could not update application: " + error.getMessage(), Toast.LENGTH_LONG).show()
                );
    }
}
