package com.app1.makemedicalappointment;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.adapter.PharmacyPrescriptionAdapter;
import com.app1.makemedicalappointment.model.PrescriptionModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

/**
 * Simple activity log screen for pharmacies.
 * Shows all prescriptions handled by this pharmacy (pending + fulfilled),
 * ordered by issued date (newest first).
 */
public class PharmacyActivityActivity extends AppCompatActivity {

    private RecyclerView rvActivityPrescriptions;
    private TextView tvEmptyActivity;

    private PharmacyPrescriptionAdapter adapter;
    private final List<PrescriptionModel> activityList = new ArrayList<>();

    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private String currentPharmacyId;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pharmacy_activity);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        // Determine which pharmacy to show (normal or admin view)
        String adminViewPharmacyId = getIntent().getStringExtra("adminViewPharmacyId");
        if (adminViewPharmacyId != null && !adminViewPharmacyId.isEmpty()) {
            currentPharmacyId = adminViewPharmacyId;
        } else {
            FirebaseUser currentUser = auth.getCurrentUser();
            if (currentUser != null) {
                currentPharmacyId = currentUser.getUid();
            }
        }

        rvActivityPrescriptions = findViewById(R.id.rvActivityPrescriptions);
        tvEmptyActivity = findViewById(R.id.tvEmptyActivity);

        adapter = new PharmacyPrescriptionAdapter();
        rvActivityPrescriptions.setLayoutManager(new LinearLayoutManager(this));
        rvActivityPrescriptions.setAdapter(adapter);

        // Reuse the same details dialog used on the main pharmacy dashboard
        adapter.setOnPrescriptionClickListener(this::showPrescriptionDetailsDialog);
        // Enable per-item delete in Activity screen
        adapter.setOnDeleteClickListener(this::confirmDeletePrescription);

        loadActivityPrescriptions();

        // Bottom navigation
        View btnNavHome = findViewById(R.id.btnNavHome);
        View btnNavQueue = findViewById(R.id.btnNavQueue);
        View btnNavActivity = findViewById(R.id.btnNavActivity);

        if (btnNavHome != null) {
            btnNavHome.setOnClickListener(v -> {
                Intent intent = new Intent(this, PharmacyDashboardActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                if (adminViewPharmacyId != null && currentPharmacyId != null) {
                    intent.putExtra("adminViewPharmacyId", currentPharmacyId);
                }
                startActivity(intent);
                finish();
            });
        }

        if (btnNavQueue != null) {
            btnNavQueue.setOnClickListener(v -> {
                Intent intent = new Intent(this, PharmacyDashboardActivity.class);
                if (adminViewPharmacyId != null && currentPharmacyId != null) {
                    intent.putExtra("adminViewPharmacyId", currentPharmacyId);
                }
                startActivity(intent);
                finish();
            });
        }

        if (btnNavActivity != null) {
            // Already on Activity page
            btnNavActivity.setOnClickListener(v -> {});
        }
    }

    private void loadActivityPrescriptions() {
        if (currentPharmacyId == null) {
            updateEmptyState();
            return;
        }

        // Load all prescriptions for this pharmacy to build a full activity history.
        // We filter in memory to avoid Firestore index issues with multiple where+orderBy clauses.
        db.collection("prescriptions")
                .whereEqualTo("pharmacyId", currentPharmacyId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    activityList.clear();
                    if (snapshot != null && !snapshot.isEmpty()) {
                        for (QueryDocumentSnapshot doc : snapshot) {
                            try {
                                java.util.Map<String, Object> data = doc.getData();
                                PrescriptionModel model = PrescriptionModel.fromMap(data, doc.getId());
                                if (model != null) {
                                    activityList.add(model);
                                }
                            } catch (Exception e) {
                                android.util.Log.e("PharmacyActivity", "Error parsing prescription " + doc.getId(), e);
                            }
                        }
                    }

                    // Sort updated prescriptions by issuedAt (newest first)
                    activityList.sort((a, b) -> Long.compare(b.issuedAt, a.issuedAt));

                    adapter.submitList(new ArrayList<>(activityList));
                    updateEmptyState();
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("PharmacyActivity", "Error loading activity prescriptions", e);
                    updateEmptyState();
                });
    }

    private void confirmDeletePrescription(PrescriptionModel prescription) {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Delete Activity")
                .setMessage("Are you sure you want to delete this prescription from activity history?\n\nPatient: "
                        + (prescription.patientName != null ? prescription.patientName : "Unknown"))
                .setPositiveButton("Delete", (dialog, which) -> deletePrescription(prescription))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deletePrescription(PrescriptionModel prescription) {
        if (prescription.id == null || prescription.id.isEmpty()) return;

        db.collection("prescriptions")
                .document(prescription.id)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    android.widget.Toast.makeText(this, "Activity deleted", android.widget.Toast.LENGTH_SHORT).show();
                    loadActivityPrescriptions();
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("PharmacyActivity", "Error deleting prescription", e);
                    android.widget.Toast.makeText(this, "Failed to delete: " + e.getMessage(), android.widget.Toast.LENGTH_SHORT).show();
                });
    }

    private void updateEmptyState() {
        if (tvEmptyActivity == null) return;
        if (activityList.isEmpty()) {
            tvEmptyActivity.setVisibility(View.VISIBLE);
        } else {
            tvEmptyActivity.setVisibility(View.GONE);
        }
    }

    // Reuse the dashboard's prescription details dialog behavior for Activity screen
    private void showPrescriptionDetailsDialog(PrescriptionModel prescription) {
        // Delegate to PharmacyDashboardActivity's dialog via a helper-style instance
        // To avoid duplicating a huge method, we can open the dashboard-style dialog
        // by starting PharmacyDashboardActivity with an extra, but user asked for inline
        // behavior, so we keep a small wrapper that forwards to a shared utility later
        new PharmacyDashboardActivityHelper(this, db, auth)
                .showPrescriptionDetailsDialog(prescription);
    }
}


