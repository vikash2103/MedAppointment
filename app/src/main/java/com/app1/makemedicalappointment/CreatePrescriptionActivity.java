package com.app1.makemedicalappointment;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.app1.makemedicalappointment.model.PrescriptionModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class CreatePrescriptionActivity extends AppCompatActivity {

    private static final String TAG = "CreatePrescription";
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    
    private TextView tvPatientName;
    private TextView tvReason;
    private TextView tvUpdateBanner;
    private com.google.android.material.card.MaterialCardView cardPharmacy;
    private TextView tvPharmacyName;
    private TextView tvPharmacyAddress;
    private LinearLayout layoutMedications;
    private EditText etPatientMessage;
    private com.google.android.material.checkbox.MaterialCheckBox cbShowMessageToPharmacy;
    private Button btnAddMedicine;
    private Button btnIssuePrescription;
    private Button btnNoNeedPrescription;
    private Button btnNoNeedPrescriptionAlt;
    
    private String appointmentId;
    private String patientId;
    private String patientName;
    private String reason;
    private String pharmacyId;
    private String pharmacyName;
    private String pharmacyAddress;
    // Controls whether the "NO NEED PRESCRIPTION" button is visible.
    // For example, when opening from an upcoming/completed visit we hide it.
    private boolean showNoNeedButton = true;
    // True when this screen was opened from a COMPLETED visit (doctor tapped "Completed")
    private boolean isCompletedFlow = false;
    // True when this appointment already has at least one prescription (so this one is an update)
    private boolean isUpdatingExisting = false;
    // True when this screen was opened for a prescription-only request (no visit scheduling)
    // In this flow we hide the secondary button and use a single primary button to make prescription.
    private boolean isPrescriptionOnlyFlow = false;
    
    private final List<MedicineItem> medicineItems = new ArrayList<>();
    
    // Duration options
    private static final String[] DURATION_OPTIONS = {
        "1 day", "2 days", "3 days", "4 days", "5 days", "6 days", "7 days",
        "1 week", "2 weeks", "3 weeks", "4 weeks",
        "1 month", "2 months", "3 months", "6 months",
        "1 year"
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_prescription);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        // Get appointment data and options from intent
        appointmentId = getIntent().getStringExtra("appointmentId");
        patientId = getIntent().getStringExtra("patientId");
        patientName = getIntent().getStringExtra("patientName");
        reason = getIntent().getStringExtra("reason");
        pharmacyId = getIntent().getStringExtra("pharmacyId");
        pharmacyName = getIntent().getStringExtra("pharmacyName");
        pharmacyAddress = getIntent().getStringExtra("pharmacyAddress");
        // whether to show the "NO NEED PRESCRIPTION" button (default true)
        showNoNeedButton = getIntent().getBooleanExtra("allowNoNeed", true);
        // whether this screen was opened from a COMPLETED visit
        isCompletedFlow = getIntent().getBooleanExtra("isCompletedFlow", false);
        // whether this screen was opened for a prescription-only appointment (no visit)
        isPrescriptionOnlyFlow = getIntent().getBooleanExtra("isPrescriptionOnlyFlow", false);

        if (appointmentId == null || patientId == null) {
            Toast.makeText(this, "Missing appointment information", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initializeViews();
        setupClickListeners();
        displayPatientInfo();
    }

    private void initializeViews() {
        tvPatientName = findViewById(R.id.tvPatientName);
        tvReason = findViewById(R.id.tvReason);
        tvUpdateBanner = findViewById(R.id.tvUpdateBanner);
        cardPharmacy = findViewById(R.id.cardPharmacy);
        tvPharmacyName = findViewById(R.id.tvPharmacyName);
        tvPharmacyAddress = findViewById(R.id.tvPharmacyAddress);
        layoutMedications = findViewById(R.id.layoutMedications);
        etPatientMessage = findViewById(R.id.etPatientMessage);
        cbShowMessageToPharmacy = findViewById(R.id.cbShowMessageToPharmacy);
        btnAddMedicine = findViewById(R.id.btnAddMedicine);
        btnIssuePrescription = findViewById(R.id.btnIssuePrescription);
        btnNoNeedPrescription = findViewById(R.id.btnNoNeedPrescription);
        btnNoNeedPrescriptionAlt = findViewById(R.id.btnNoNeedPrescriptionAlt);

        // Configure buttons based on how this screen was opened.
        if (isPrescriptionOnlyFlow) {
            // Prescription-only request from doctor dashboard:
            // - Main button: make prescription
            // - Secondary button: cancel this prescription request
            if (btnIssuePrescription != null) {
                btnIssuePrescription.setText("Make Prescription");
            }
            if (btnNoNeedPrescription != null) {
                btnNoNeedPrescription.setText("Cancel Prescription Request");
                btnNoNeedPrescription.setVisibility(View.VISIBLE);
            }
            if (btnNoNeedPrescriptionAlt != null) {
                btnNoNeedPrescriptionAlt.setVisibility(View.GONE);
            }
        } else {
            // Secondary button behavior depends on flow:
            // - From APPROVED (requests tab): show "NO NEED PRESCRIPTION"
            // - From COMPLETED (upcoming visit): show "ALREADY DONE" so doctor can exit without changes
            if (btnNoNeedPrescription != null) {
                if (showNoNeedButton && !isCompletedFlow) {
                    // Approved flow – main secondary button is "NO NEED PRESCRIPTION"
                    btnNoNeedPrescription.setText("NO NEED PRESCRIPTION");
                    btnNoNeedPrescription.setVisibility(View.VISIBLE);
                } else if (isCompletedFlow) {
                    // Completed flow – top button is "ALREADY DONE"
                    btnNoNeedPrescription.setText("ALREADY DONE");
                    btnNoNeedPrescription.setVisibility(View.VISIBLE);
                } else {
                    btnNoNeedPrescription.setVisibility(View.GONE);
                }
            }
            if (btnNoNeedPrescriptionAlt != null) {
                if (isCompletedFlow) {
                    // Show extra "NO NEED PRESCRIPTION" button under "ALREADY DONE"
                    btnNoNeedPrescriptionAlt.setText("NO NEED PRESCRIPTION");
                    btnNoNeedPrescriptionAlt.setVisibility(View.VISIBLE);
                } else {
                    btnNoNeedPrescriptionAlt.setVisibility(View.GONE);
                }
            }
        }

        // If doctor opened this screen from COMPLETED flow AND this appointment already
        // has at least one prescription, highlight that they are updating it.
        if (tvUpdateBanner != null) {
            tvUpdateBanner.setVisibility(View.GONE); // default
        }
        if (isCompletedFlow) {
            checkIfUpdatingExistingPrescription();
        }
        
        // Show/hide pharmacy card based on whether pharmacy is selected
        if (cardPharmacy != null) {
            if (pharmacyName != null && !pharmacyName.isEmpty()) {
                cardPharmacy.setVisibility(View.VISIBLE);
            } else {
                cardPharmacy.setVisibility(View.GONE);
            }
        }
        
        Button btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) {
            // Back button - just go back, don't approve appointment
            btnBack.setOnClickListener(v -> finish());
        }
    }

    /**
     * Checks Firestore to see if this appointment already has at least one prescription.
     * If yes, and this screen was opened from a COMPLETED flow, we show an
     * \"UPDATE THIS PRESCRIPTION\" banner so the doctor knows they are updating.
     */
    private void checkIfUpdatingExistingPrescription() {
        if (appointmentId == null || db == null) return;

        db.collection("prescriptions")
                .whereEqualTo("appointmentId", appointmentId)
                .limit(1)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot != null && !snapshot.isEmpty()) {
                        isUpdatingExisting = true;
                        if (tvUpdateBanner != null) {
                            tvUpdateBanner.setVisibility(View.VISIBLE);
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error checking existing prescriptions", e);
                });
    }

    private void setupClickListeners() {
        btnAddMedicine.setOnClickListener(v -> addMedicineItem());
        btnIssuePrescription.setOnClickListener(v -> issuePrescription());
        if (isPrescriptionOnlyFlow) {
            // For prescription-only flow, secondary button cancels the request
            if (btnNoNeedPrescription != null) {
                btnNoNeedPrescription.setOnClickListener(v -> cancelPrescriptionRequest());
            }
        } else {
            // Normal / completed visit flows
            if (btnNoNeedPrescription != null) {
                btnNoNeedPrescription.setOnClickListener(v -> approveWithoutPrescription());
            }
            if (btnNoNeedPrescriptionAlt != null && isCompletedFlow) {
                // Extra "No Need Prescription" button in completed visit flow
                btnNoNeedPrescriptionAlt.setOnClickListener(v -> approveWithoutPrescription());
            }
        }
    }

    private void displayPatientInfo() {
        if (tvPatientName != null) {
            tvPatientName.setText("Patient: " + (patientName != null ? patientName : "Unknown"));
        }
        if (tvReason != null) {
            tvReason.setText("Reason: " + (reason != null ? reason : "Not specified"));
        }
        
        // Display pharmacy information
        if (tvPharmacyName != null && pharmacyName != null && !pharmacyName.isEmpty()) {
            tvPharmacyName.setText("Pharmacy: " + pharmacyName);
        }
        if (tvPharmacyAddress != null && pharmacyAddress != null && !pharmacyAddress.isEmpty()) {
            tvPharmacyAddress.setText("Address: " + pharmacyAddress);
        }
    }

    private void addMedicineItem() {
        View medicineView = LayoutInflater.from(this).inflate(R.layout.item_medicine_input, layoutMedications, false);
        
        EditText etMedicineName = medicineView.findViewById(R.id.etMedicineName);
        EditText etDosage = medicineView.findViewById(R.id.etDosage);
        Spinner spinnerDuration = medicineView.findViewById(R.id.spinnerDuration);
        Button btnRemove = medicineView.findViewById(R.id.btnRemove);
        
        // Setup duration spinner
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(
            this, android.R.layout.simple_spinner_item, DURATION_OPTIONS);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerDuration.setAdapter(adapter);
        
        MedicineItem item = new MedicineItem(medicineView, etMedicineName, etDosage, spinnerDuration);
        medicineItems.add(item);
        
        btnRemove.setOnClickListener(v -> {
            layoutMedications.removeView(medicineView);
            medicineItems.remove(item);
        });
        
        layoutMedications.addView(medicineView);
    }

    private void issuePrescription() {
        if (medicineItems.isEmpty()) {
            Toast.makeText(this, "Please add at least one medicine", Toast.LENGTH_SHORT).show();
            return;
        }

        // Validate all medicines
        List<PrescriptionModel.Medication> medications = new ArrayList<>();
        for (MedicineItem item : medicineItems) {
            String name = item.etName.getText().toString().trim();
            String dosage = item.etDosage.getText().toString().trim();
            String duration = (String) item.spinnerDuration.getSelectedItem();

            if (TextUtils.isEmpty(name)) {
                Toast.makeText(this, "Please enter medicine name for all items", Toast.LENGTH_SHORT).show();
                return;
            }
            if (TextUtils.isEmpty(dosage)) {
                Toast.makeText(this, "Please enter dosage for all medicines", Toast.LENGTH_SHORT).show();
                return;
            }

            medications.add(new PrescriptionModel.Medication(name, dosage, duration != null ? duration : "1 day"));
        }

        // Get current user (doctor)
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        // Get doctor name
        db.collection("users").document(currentUser.getUid())
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    String doctorName = documentSnapshot.getString("name");
                    if (doctorName == null) {
                        doctorName = currentUser.getEmail();
                    }

                    // Create prescription
                    PrescriptionModel prescription = new PrescriptionModel();
                    prescription.patientId = patientId;
                    prescription.patientName = patientName != null ? patientName : "Unknown";
                    prescription.doctorId = currentUser.getUid();
                    prescription.doctorName = doctorName;
                    prescription.appointmentId = appointmentId;
                    prescription.reason = reason != null ? reason : "Not specified";
                    prescription.status = "PENDING";
                    prescription.issuedAt = System.currentTimeMillis();
                    prescription.medications = medications;
                    // Mark as updated ONLY when this comes from COMPLETED flow AND
                    // there is already at least one prescription for this appointment
                    prescription.updated = isCompletedFlow && isUpdatingExisting;
                    
                    // Store pharmacy information
                    prescription.pharmacyId = pharmacyId;
                    prescription.pharmacyName = pharmacyName;
                    prescription.pharmacyAddress = pharmacyAddress;
                    
                    // Get patient message and show to pharmacy option
                    String patientMessage = etPatientMessage != null ? etPatientMessage.getText().toString().trim() : "";
                    prescription.patientMessage = patientMessage;
                    prescription.showMessageToPharmacy = cbShowMessageToPharmacy != null && cbShowMessageToPharmacy.isChecked();

                    // Save to Firestore
                    db.collection("prescriptions")
                            .add(prescription.toMap())
                            .addOnSuccessListener(documentReference -> {
                                // For completed visits, mark the appointment as COMPLETED now
                                markAppointmentCompletedIfNeeded();
                                Toast.makeText(this, "Prescription issued successfully", Toast.LENGTH_SHORT).show();
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                Log.e(TAG, "Error creating prescription", e);
                                Toast.makeText(this, "Failed to issue prescription: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading doctor info", e);
                    // Continue with email as doctor name
                    String doctorName = currentUser.getEmail();
                    
                    PrescriptionModel prescription = new PrescriptionModel();
                    prescription.patientId = patientId;
                    prescription.patientName = patientName != null ? patientName : "Unknown";
                    prescription.doctorId = currentUser.getUid();
                    prescription.doctorName = doctorName;
                    prescription.appointmentId = appointmentId;
                    prescription.reason = reason != null ? reason : "Not specified";
                    prescription.status = "PENDING";
                    prescription.issuedAt = System.currentTimeMillis();
                    prescription.medications = medications;
                    // Mark as updated ONLY when this comes from COMPLETED flow AND
                    // there is already at least one prescription for this appointment
                    prescription.updated = isCompletedFlow && isUpdatingExisting;
                    
                    // Store pharmacy information
                    prescription.pharmacyId = pharmacyId;
                    prescription.pharmacyName = pharmacyName;
                    prescription.pharmacyAddress = pharmacyAddress;
                    
                    // Get patient message and show to pharmacy option
                    String patientMessage = etPatientMessage != null ? etPatientMessage.getText().toString().trim() : "";
                    prescription.patientMessage = patientMessage;
                    prescription.showMessageToPharmacy = cbShowMessageToPharmacy != null && cbShowMessageToPharmacy.isChecked();

                    db.collection("prescriptions")
                            .add(prescription.toMap())
                            .addOnSuccessListener(documentReference -> {
                                // For completed visits, mark the appointment as COMPLETED now
                                markAppointmentCompletedIfNeeded();
                                Toast.makeText(this, "Prescription issued successfully", Toast.LENGTH_SHORT).show();
                                finish();
                            })
                            .addOnFailureListener(err -> {
                                Log.e(TAG, "Error creating prescription", err);
                                Toast.makeText(this, "Failed to issue prescription: " + err.getMessage(), Toast.LENGTH_SHORT).show();
                            });
                });
    }

    private void approveWithoutPrescription() {
        // Close without creating prescription.
        // If this came from COMPLETED flow, mark appointment as COMPLETED now.
        if (isCompletedFlow) {
            markAppointmentCompletedIfNeeded();
            Toast.makeText(this, "Visit marked as completed", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Appointment approved without prescription", Toast.LENGTH_SHORT).show();
        }
        finish();
    }

    /**
     * Cancels a prescription-only appointment request from the doctor side.
     * The appointment document is updated so the patient can see that it was
     * cancelled by the doctor.
     */
    private void cancelPrescriptionRequest() {
        if (appointmentId == null || db == null) {
            Toast.makeText(this, "Error: Appointment information is missing", Toast.LENGTH_SHORT).show();
            return;
        }

        HashMap<String, Object> updates = new HashMap<>();
        updates.put("status", "CANCELLED");
        updates.put("deletedByDoctor", true);
        updates.put("deletedAt", System.currentTimeMillis());
        updates.put("deletionMessage", "Doctor cancelled this prescription request");

        db.collection("appointments")
                .document(appointmentId)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Prescription request cancelled", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error cancelling prescription request", e);
                    Toast.makeText(this, "Failed to cancel request: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    /**
     * For COMPLETED visits (opened from Upcoming → Completed), mark the underlying
     * appointment document as COMPLETED once the doctor has either issued a prescription
     * or tapped "ALREADY DONE". Until this is called, the appointment stays in Upcoming.
     */
    private void markAppointmentCompletedIfNeeded() {
        if (!isCompletedFlow || appointmentId == null || db == null) return;

        java.util.Map<String, Object> updates = new java.util.HashMap<>();
        updates.put("status", "COMPLETED");
        updates.put("approvedAt", System.currentTimeMillis());

        db.collection("appointments")
                .document(appointmentId)
                .update(updates)
                .addOnFailureListener(e -> Log.e(TAG, "Error marking appointment as completed", e));
    }
    
    private static class MedicineItem {
        View view;
        EditText etName;
        EditText etDosage;
        Spinner spinnerDuration;

        MedicineItem(View view, EditText etName, EditText etDosage, Spinner spinnerDuration) {
            this.view = view;
            this.etName = etName;
            this.etDosage = etDosage;
            this.spinnerDuration = spinnerDuration;
        }
    }
}

