package com.app1.makemedicalappointment;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.adapter.PatientAppointmentAdapter;
import com.app1.makemedicalappointment.adapter.PatientPrescriptionAdapter;
import com.app1.makemedicalappointment.model.AppointmentModel;
import com.app1.makemedicalappointment.model.PrescriptionModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class PatientActivityHistoryActivity extends AppCompatActivity {

    private static final String TAG = "PatientActivityHistory";
    
    private RecyclerView recyclerViewHistory;
    private TextView tvTabAppointments;
    private TextView tvTabPrescriptions;
    private View viewTabIndicator;
    private LinearLayout layoutEmptyState;
    private TextView tvEmptyState;
    
    private PatientAppointmentAdapter appointmentAdapter;
    private PatientPrescriptionAdapter prescriptionAdapter;
    
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private FirebaseUser currentUser;
    
    private String currentTab = "APPOINTMENTS"; // "APPOINTMENTS" or "PRESCRIPTIONS"
    private final List<AppointmentModel> appointmentList = new ArrayList<>();
    private final List<PrescriptionModel> prescriptionList = new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_patient_history);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        currentUser = auth.getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Initialize views
        recyclerViewHistory = findViewById(R.id.rvHistory);
        tvTabAppointments = findViewById(R.id.tvTabAppointments);
        tvTabPrescriptions = findViewById(R.id.tvTabPrescriptions);
        viewTabIndicator = findViewById(R.id.viewTabIndicator);
        layoutEmptyState = findViewById(R.id.layoutEmptyState);
        tvEmptyState = findViewById(R.id.tvEmptyState);
        ImageButton btnBack = findViewById(R.id.btnBack);

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        // Setup RecyclerViews
        appointmentAdapter = new PatientAppointmentAdapter();
        prescriptionAdapter = new PatientPrescriptionAdapter();
        
        recyclerViewHistory.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewHistory.setAdapter(appointmentAdapter);

        // Setup appointment adapter delete listener
        appointmentAdapter.setOnDeleteClickListener(appointment -> {
            showDeleteAppointmentConfirmation(appointment);
        });

        // Setup prescription adapter delete listener
        prescriptionAdapter.setOnDeleteClickListener(prescription -> {
            showDeletePrescriptionConfirmation(prescription);
        });

        // Tab click listeners
        if (tvTabAppointments != null) {
            tvTabAppointments.setOnClickListener(v -> switchTab("APPOINTMENTS"));
        }
        if (tvTabPrescriptions != null) {
            tvTabPrescriptions.setOnClickListener(v -> switchTab("PRESCRIPTIONS"));
        }

        // Initialize tab UI
        updateTabUI();
        
        // Load data
        loadAppointments();
        loadPrescriptions();
    }

    private void switchTab(String tab) {
        currentTab = tab;
        updateTabUI();
        
        // Switch adapter based on tab
        if ("APPOINTMENTS".equals(currentTab)) {
            recyclerViewHistory.setAdapter(appointmentAdapter);
            updateEmptyState(appointmentList.isEmpty());
        } else {
            recyclerViewHistory.setAdapter(prescriptionAdapter);
            updateEmptyState(prescriptionList.isEmpty());
        }
    }

    private void updateTabUI() {
        if (tvTabAppointments == null || tvTabPrescriptions == null || viewTabIndicator == null) {
            return;
        }

        if ("APPOINTMENTS".equals(currentTab)) {
            tvTabAppointments.setTextColor(getResources().getColor(R.color.ml_orange_600, getTheme()));
            tvTabAppointments.setTypeface(null, android.graphics.Typeface.BOLD);
            tvTabPrescriptions.setTextColor(getResources().getColor(R.color.ml_text_secondary, getTheme()));
            tvTabPrescriptions.setTypeface(null, android.graphics.Typeface.NORMAL);
        } else {
            tvTabPrescriptions.setTextColor(getResources().getColor(R.color.ml_orange_600, getTheme()));
            tvTabPrescriptions.setTypeface(null, android.graphics.Typeface.BOLD);
            tvTabAppointments.setTextColor(getResources().getColor(R.color.ml_text_secondary, getTheme()));
            tvTabAppointments.setTypeface(null, android.graphics.Typeface.NORMAL);
        }
    }

    private void loadAppointments() {
        if (currentUser == null) return;

        db.collection("appointments")
                .addSnapshotListener(this, (snapshot, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Error loading appointments", error);
                        return;
                    }

                    appointmentList.clear();
                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            AppointmentModel model = AppointmentModel.fromMap(doc.getData(), doc.getId());
                            if (model != null && model.patientId != null && currentUser.getUid().equals(model.patientId)) {
                                // Show all appointments, including ones hidden from dashboard
                                appointmentList.add(model);
                            }
                        }
                    }

                    // Sort by creation date (newest first)
                    appointmentList.sort((a, b) -> Long.compare(b.createdAt, a.createdAt));

                    appointmentAdapter.submitList(new ArrayList<>(appointmentList));
                    
                    if ("APPOINTMENTS".equals(currentTab)) {
                        updateEmptyState(appointmentList.isEmpty());
                    }
                });
    }

    private void loadPrescriptions() {
        if (currentUser == null) return;

        db.collection("prescriptions")
                .addSnapshotListener(this, (snapshot, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Error loading prescriptions", error);
                        return;
                    }

                    prescriptionList.clear();
                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            PrescriptionModel model = PrescriptionModel.fromMap(doc.getData(), doc.getId());
                            if (model != null && model.patientId != null && currentUser.getUid().equals(model.patientId)) {
                                prescriptionList.add(model);
                            }
                        }
                    }

                    // Sort by issued date (newest first)
                    prescriptionList.sort((a, b) -> Long.compare(b.issuedAt, a.issuedAt));

                    prescriptionAdapter.submitList(new ArrayList<>(prescriptionList));
                    
                    if ("PRESCRIPTIONS".equals(currentTab)) {
                        updateEmptyState(prescriptionList.isEmpty());
                    }
                });
    }

    private void updateEmptyState(boolean isEmpty) {
        if (layoutEmptyState != null && recyclerViewHistory != null) {
            if (isEmpty) {
                layoutEmptyState.setVisibility(View.VISIBLE);
                recyclerViewHistory.setVisibility(View.GONE);
                if (tvEmptyState != null) {
                    String message = "APPOINTMENTS".equals(currentTab) 
                            ? "No appointments found" 
                            : "No prescriptions found";
                    tvEmptyState.setText(message);
                }
            } else {
                layoutEmptyState.setVisibility(View.GONE);
                recyclerViewHistory.setVisibility(View.VISIBLE);
            }
        }
    }

    private void showDeleteAppointmentConfirmation(AppointmentModel appointment) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Appointment")
                .setMessage("Are you sure you want to delete this appointment?\n\nDoctor: " + 
                        (appointment.doctorName != null ? appointment.doctorName : "Unknown") + 
                        "\nDate: " + new SimpleDateFormat("MMM dd, yyyy 'at' hh:mm a", Locale.getDefault())
                                .format(new Date(appointment.scheduledTime != null ? appointment.scheduledTime : appointment.createdAt)))
                .setPositiveButton("Delete", (dialog, which) -> deleteAppointment(appointment))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteAppointment(AppointmentModel appointment) {
        if (appointment.id == null || appointment.id.isEmpty()) {
            Toast.makeText(this, "Error: Appointment ID is missing", Toast.LENGTH_SHORT).show();
            return;
        }

        // Hard delete from history: remove appointment completely
        db.collection("appointments")
                .document(appointment.id)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Appointment deleted permanently", Toast.LENGTH_SHORT).show();
                    // List will automatically refresh via snapshot listener
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error deleting appointment", e);
                    Toast.makeText(this, "Failed to delete appointment: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void showDeletePrescriptionConfirmation(PrescriptionModel prescription) {
        String doctorName = prescription.doctorName != null ? prescription.doctorName : "Unknown Doctor";
        String issuedDate = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                .format(new Date(prescription.issuedAt));
        
        new AlertDialog.Builder(this)
                .setTitle("Delete Prescription")
                .setMessage("Are you sure you want to delete this prescription?\n\nDoctor: " + doctorName + 
                        "\nIssued on: " + issuedDate)
                .setPositiveButton("Delete", (dialog, which) -> deletePrescription(prescription))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deletePrescription(PrescriptionModel prescription) {
        if (prescription.id == null || prescription.id.isEmpty()) {
            Toast.makeText(this, "Error: Prescription ID is missing", Toast.LENGTH_SHORT).show();
            return;
        }

        // Hard delete from history: remove prescription completely
        db.collection("prescriptions")
                .document(prescription.id)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Prescription deleted permanently", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error deleting prescription", e);
                    Toast.makeText(this, "Failed to delete prescription: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
}

