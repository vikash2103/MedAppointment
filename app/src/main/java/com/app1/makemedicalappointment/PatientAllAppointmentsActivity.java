package com.app1.makemedicalappointment;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.adapter.PatientAppointmentAdapter;
import com.app1.makemedicalappointment.model.AppointmentModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

public class PatientAllAppointmentsActivity extends AppCompatActivity {

    private RecyclerView recyclerViewAllAppointments;
    private PatientAppointmentAdapter adapter;
    private LinearLayout layoutEmptyState;
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private FirebaseUser currentUser;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_patient_all_appointments);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        currentUser = auth.getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Initialize views
        recyclerViewAllAppointments = findViewById(R.id.rvAllAppointments);
        layoutEmptyState = findViewById(R.id.layoutEmptyState);
        ImageButton btnBack = findViewById(R.id.btnBack);

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        // Setup RecyclerView
        if (recyclerViewAllAppointments != null) {
            adapter = new PatientAppointmentAdapter();
            adapter.setOnDeleteClickListener(appointment -> {
                // Show delete confirmation
                new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle("Delete Appointment")
                        .setMessage("Are you sure you want to delete this appointment?")
                        .setPositiveButton("Delete", (dialog, which) -> deleteAppointment(appointment))
                        .setNegativeButton("Cancel", null)
                        .show();
            });
            recyclerViewAllAppointments.setLayoutManager(new LinearLayoutManager(this));
            recyclerViewAllAppointments.setAdapter(adapter);
        }

        // Load all upcoming appointments
        loadAllAppointments();
    }

    private void loadAllAppointments() {
        if (currentUser == null) return;

        // Remove orderBy to avoid index requirement - we'll sort in memory instead
        db.collection("appointments")
                .whereEqualTo("patientId", currentUser.getUid())
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<AppointmentModel> appointments = new ArrayList<>();
                    long currentTime = System.currentTimeMillis();

                    if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                        for (DocumentSnapshot doc : queryDocumentSnapshots) {
                            AppointmentModel model = AppointmentModel.fromMap(doc.getData(), doc.getId());
                            long appointmentTime = model.scheduledTime != null ? model.scheduledTime : model.createdAt;
                            
                            // Show ALL future approved appointments (including the one shown in Next Appointment card)
                            if ("APPROVED".equalsIgnoreCase(model.status) && appointmentTime >= currentTime) {
                                appointments.add(model);
                            }
                        }
                        
                        // Sort by appointment time (ascending - earliest first)
                        appointments.sort((a, b) -> {
                            long timeA = a.scheduledTime != null ? a.scheduledTime : a.createdAt;
                            long timeB = b.scheduledTime != null ? b.scheduledTime : b.createdAt;
                            return Long.compare(timeA, timeB);
                        });
                    }

                    if (adapter != null) {
                        adapter.submitList(appointments);
                    }

                    // Update empty state
                    if (layoutEmptyState != null && recyclerViewAllAppointments != null) {
                        if (appointments.isEmpty()) {
                            layoutEmptyState.setVisibility(View.VISIBLE);
                            recyclerViewAllAppointments.setVisibility(View.GONE);
                        } else {
                            layoutEmptyState.setVisibility(View.GONE);
                            recyclerViewAllAppointments.setVisibility(View.VISIBLE);
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("PatientAllAppointments", "Error loading appointments", e);
                    Toast.makeText(this, "Error loading appointments: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void deleteAppointment(AppointmentModel appointment) {
        if (appointment.id == null || appointment.id.isEmpty()) {
            Toast.makeText(this, "Error: Appointment ID is missing", Toast.LENGTH_SHORT).show();
            return;
        }

        db.collection("appointments")
                .document(appointment.id)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Appointment deleted", Toast.LENGTH_SHORT).show();
                    loadAllAppointments();
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("PatientAllAppointments", "Error deleting appointment", e);
                    Toast.makeText(this, "Failed to delete: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
}

