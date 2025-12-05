package com.app1.makemedicalappointment;

import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.app1.makemedicalappointment.databinding.ActivityRequestPrescriptionBinding;
import com.app1.makemedicalappointment.model.AppointmentModel;
import com.app1.makemedicalappointment.util.DoctorNameFormatter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class RequestPrescriptionActivity extends AppCompatActivity {

    public static final String EXTRA_DOCTOR_ID = "EXTRA_DOCTOR_ID";
    public static final String EXTRA_DOCTOR_NAME = "EXTRA_DOCTOR_NAME";
    public static final String EXTRA_DOCTOR_SPECIALIZATION = "EXTRA_DOCTOR_SPECIALIZATION";
    public static final String EXTRA_DOCTOR_ADDRESS = "EXTRA_DOCTOR_ADDRESS";

    private static final String TAG = "RequestPrescription";
    
    private ActivityRequestPrescriptionBinding binding;
    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private String doctorId;
    private String doctorName;
    private String doctorSpecialization;
    private String doctorAddress;
    
    // Pharmacy selection result
    private String selectedPharmacyId = null;
    private String selectedPharmacyName = null;
    private String selectedPharmacyAddress = null;

    // Activity result launcher for pharmacy selection
    private final ActivityResultLauncher<Intent> pharmacySelectionLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    selectedPharmacyId = result.getData().getStringExtra(SelectPharmacyActivity.EXTRA_PHARMACY_ID);
                    selectedPharmacyName = result.getData().getStringExtra(SelectPharmacyActivity.EXTRA_PHARMACY_NAME);
                    selectedPharmacyAddress = result.getData().getStringExtra(SelectPharmacyActivity.EXTRA_PHARMACY_ADDRESS);

                    // Show selected pharmacy (for a brief moment if needed)
                    if (selectedPharmacyName != null) {
                        binding.tvSelectedPharmacy.setText("Selected: " + selectedPharmacyName);
                        binding.tvSelectedPharmacy.setVisibility(View.VISIBLE);
                    }

                    // Immediately submit the prescription-only request after pharmacy selection
                    // so the patient does not need to tap an extra button.
                    submitPrescriptionRequest();
                }
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRequestPrescriptionBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        doctorId = getIntent().getStringExtra(SelectDoctorActivity.EXTRA_DOCTOR_ID);
        doctorName = getIntent().getStringExtra(SelectDoctorActivity.EXTRA_DOCTOR_NAME);
        doctorSpecialization = getIntent().getStringExtra(SelectDoctorActivity.EXTRA_DOCTOR_SPECIALIZATION);
        doctorAddress = getIntent().getStringExtra(SelectDoctorActivity.EXTRA_DOCTOR_ADDRESS);

        if (TextUtils.isEmpty(doctorId)) {
            Toast.makeText(this, "Doctor info missing", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Format doctor name with verified badge
        String formattedDoctorName = doctorName;
        if (formattedDoctorName != null && !formattedDoctorName.startsWith("Dr.") && !formattedDoctorName.startsWith("Dr ")) {
            // Remove Mr./Mrs. prefix if present
            if (formattedDoctorName.startsWith("Mr. ")) {
                formattedDoctorName = formattedDoctorName.substring(4);
            } else if (formattedDoctorName.startsWith("Mrs. ")) {
                formattedDoctorName = formattedDoctorName.substring(5);
            }
            formattedDoctorName = "Dr. " + formattedDoctorName;
        }
        
        // Add specialist if available and not already in name
        if (doctorSpecialization != null && !doctorSpecialization.isEmpty() && !formattedDoctorName.contains("(")) {
            formattedDoctorName = formattedDoctorName + " (" + doctorSpecialization + ")";
        }
        
        SpannableString formattedName = DoctorNameFormatter.formatDoctorNameWithBadge(this, formattedDoctorName);
        binding.tvDoctorName.setText(formattedName);
        binding.tvDoctorSpecialization.setText(doctorSpecialization);

        // Choose pharmacy button
        binding.btnChoosePharmacy.setOnClickListener(v -> {
            // First validate reason
            String reason = binding.etReason.getText().toString().trim();
            if (TextUtils.isEmpty(reason)) {
                binding.etReason.setError("Please describe your reason for prescription");
                return;
            }
            
            // Navigate to SelectPharmacyActivity
            Intent intent = new Intent(this, SelectPharmacyActivity.class);
            intent.putExtra(EXTRA_DOCTOR_ID, doctorId);
            intent.putExtra(EXTRA_DOCTOR_NAME, doctorName);
            intent.putExtra(EXTRA_DOCTOR_SPECIALIZATION, doctorSpecialization);
            intent.putExtra(EXTRA_DOCTOR_ADDRESS, doctorAddress);
            intent.putExtra("EXTRA_REASON", reason);
            intent.putExtra("EXTRA_PRESCRIPTION_ONLY", true); // Flag to indicate this is prescription-only
            pharmacySelectionLauncher.launch(intent);
        });

        // Submit button (kept for safety, but normally not needed because we auto-submit
        // after pharmacy selection)
        binding.btnSubmit.setOnClickListener(v -> submitPrescriptionRequest());
    }

    private void submitPrescriptionRequest() {
        String reason = binding.etReason.getText().toString().trim();
        if (TextUtils.isEmpty(reason)) {
            binding.etReason.setError("Please describe your reason for prescription");
            return;
        }
        
        if (selectedPharmacyId == null || selectedPharmacyName == null) {
            Toast.makeText(this, "Please select a pharmacy", Toast.LENGTH_SHORT).show();
            return;
        }

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.btnSubmit.setEnabled(false);

        db.collection("users").document(currentUser.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    AppointmentModel model = new AppointmentModel();
                    model.patientId = currentUser.getUid();
                    model.patientName = snapshot.getString("name");
                    if (TextUtils.isEmpty(model.patientName)) {
                        model.patientName = currentUser.getEmail();
                    }
                    model.doctorId = doctorId;
                    model.doctorName = doctorName;
                    model.specialization = doctorSpecialization;
                    model.reason = reason;
                    model.reasonForVisit = reason; // Store detailed reason
                    model.status = "PENDING";
                    model.createdAt = System.currentTimeMillis();
                    model.scheduledTime = null; // No scheduled time for prescription-only
                    model.requestedAvailability = null; // No availability needed
                    model.requestedDay = null;
                    model.doctorAddress = doctorAddress != null ? doctorAddress : "";
                    
                    // Store selected pharmacy information
                    model.pharmacyId = selectedPharmacyId;
                    model.pharmacyName = selectedPharmacyName;
                    model.pharmacyAddress = selectedPharmacyAddress != null ? selectedPharmacyAddress : "";
                    
                    // Mark as prescription-only request
                    model.prescriptionOnly = true;

                    db.collection("appointments").add(model.toMap())
                            .addOnSuccessListener(ref -> {
                                Toast.makeText(this, "Prescription request sent", Toast.LENGTH_SHORT).show();
                                // Return patient to home dashboard
                                Intent intent = new Intent(this, PatientDashboardActivity.class);
                                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                                startActivity(intent);
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                binding.btnSubmit.setEnabled(true);
                                Toast.makeText(this, "Failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                            });
                })
                .addOnFailureListener(e -> {
                    binding.btnSubmit.setEnabled(true);
                    Toast.makeText(this, "Failed to load profile", Toast.LENGTH_SHORT).show();
                });
    }
}

