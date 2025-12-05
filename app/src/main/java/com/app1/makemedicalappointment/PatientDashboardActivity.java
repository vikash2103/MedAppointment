package com.app1.makemedicalappointment;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintJob;
import android.print.PrintManager;
import android.text.SpannableString;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.app1.makemedicalappointment.util.DoctorNameFormatter;
import com.bumptech.glide.Glide;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.app1.makemedicalappointment.adapter.PatientAppointmentAdapter;
import com.app1.makemedicalappointment.adapter.PatientPrescriptionAdapter;
import com.app1.makemedicalappointment.databinding.ActivityPatientDashboardBinding;
import com.app1.makemedicalappointment.model.AppointmentModel;
import com.app1.makemedicalappointment.model.PrescriptionModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class PatientDashboardActivity extends AppCompatActivity {

    private static final String TAG = "PatientDashboard";
    private static final int PERMISSION_REQUEST_WRITE_STORAGE = 100;
    private ActivityPatientDashboardBinding binding;
    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private final SimpleDateFormat nextAppointmentFormat =
            new SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault());

    private PatientAppointmentAdapter appointmentAdapter;
    private PatientPrescriptionAdapter prescriptionAdapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            binding = ActivityPatientDashboardBinding.inflate(getLayoutInflater());
            setContentView(binding.getRoot());

            auth = FirebaseAuth.getInstance();
            db = FirebaseFirestore.getInstance();

            setupRecyclerViews();
            setupClicks();
        } catch (Exception e) {
            android.util.Log.e(TAG, "Error in onCreate", e);
            Toast.makeText(this, "Error initializing app", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Set time-based greeting when activity starts
        updateGreeting();
        loadDashboardData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Update greeting when returning to dashboard (time may have changed)
        updateGreeting();
        // Reload profile data when returning from EditProfileActivity
        FirebaseUser user = auth.getCurrentUser();
        if (user != null) {
            loadProfileData(user);
        }
    }
    
    /**
     * Updates the greeting text based on current time of day
     * Good Morning: 5:00 AM - 11:59 AM (5 AM – 12 PM, exclusive of 12 PM)
     * Good Afternoon: 12:00 PM - 4:59 PM (12 PM – 5 PM, exclusive of 5 PM)
     * Good Evening: 5:00 PM - 9:59 PM (5 PM – 10 PM, exclusive of 10 PM)
     * Good Night: 10:00 PM - 4:59 AM (10 PM – 5 AM, exclusive of 5 AM)
     */
    private void updateGreeting() {
        if (binding.tvHi == null) {
            return;
        }
        
        java.util.Calendar calendar = java.util.Calendar.getInstance();
        int hourOfDay = calendar.get(java.util.Calendar.HOUR_OF_DAY);
        
        String greeting;
        // Good Morning: 5 AM – 12 PM (hour 5 to 11, 12 PM starts Afternoon)
        if (hourOfDay >= 5 && hourOfDay < 12) {
            greeting = "Good Morning ☕";
        } 
        // Good Afternoon: 12 PM – 5 PM (hour 12 to 16, 5 PM starts Evening)
        else if (hourOfDay >= 12 && hourOfDay < 17) {
            greeting = "Good Afternoon";
        } 
        // Good Evening: 5 PM – 10 PM (hour 17 to 21, 10 PM starts Night)
        else if (hourOfDay >= 17 && hourOfDay < 22) {
            greeting = "Good Evening 🥱";
        } 
        // Good Night: 10 PM – 5 AM (hour 22, 23, and 0-4)
        else {
            greeting = "Good Night 😴";
        }
        
        binding.tvHi.setText(greeting);
    }

    private void loadProfileData(FirebaseUser user) {
        // Set time-based greeting
        updateGreeting();
        
        // Load patient name and profile photo from Firestore
        db.collection("users").document(user.getUid())
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot != null && documentSnapshot.exists()) {
                        String patientName = documentSnapshot.getString("name");
                        if (patientName == null || patientName.isEmpty()) {
                            patientName = user.getEmail();
                        }
                        // Update patient name
                        if (binding.tvPatientName != null) {
                            binding.tvPatientName.setText(patientName);
                        }
                        
                        // Load Cloudinary profile image URL from Firestore
                        String profileImageUrl = documentSnapshot.getString("profileImageUrl");
                        if (!TextUtils.isEmpty(profileImageUrl) && binding.ivProfilePhoto != null) {
                            // Load image from Cloudinary URL using Glide
                            Glide.with(PatientDashboardActivity.this)
                                    .load(profileImageUrl)
                                    .placeholder(R.mipmap.ic_launcher_round)
                                    .error(R.mipmap.ic_launcher_round)
                                    .circleCrop()
                                    .into(binding.ivProfilePhoto);
                        } else {
                            // No photo - show default placeholder
                            if (binding.ivProfilePhoto != null) {
                                binding.ivProfilePhoto.setImageResource(R.mipmap.ic_launcher_round);
                            }
                        }
                    } else {
                        // Fallback if document doesn't exist
                        if (binding.tvPatientName != null) {
                            binding.tvPatientName.setText(user.getEmail());
                        }
                        if (binding.ivProfilePhoto != null) {
                            binding.ivProfilePhoto.setImageResource(R.mipmap.ic_launcher_round);
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    // Fallback on error
                    if (binding.tvPatientName != null) {
                        binding.tvPatientName.setText(user.getEmail());
                    }
                    if (binding.ivProfilePhoto != null) {
                        binding.ivProfilePhoto.setImageResource(R.mipmap.ic_launcher_round);
                    }
                });
    }

    private void setupRecyclerViews() {
        try {
            if (binding.rvAppointments != null) {
                appointmentAdapter = new PatientAppointmentAdapter();
                binding.rvAppointments.setLayoutManager(new LinearLayoutManager(this));
                binding.rvAppointments.setAdapter(appointmentAdapter);
                
                // Set delete click listener
                appointmentAdapter.setOnDeleteClickListener(appointment -> {
                    showDeleteConfirmation(appointment);
                });
            }

            if (binding.rvPrescriptions != null) {
                prescriptionAdapter = new PatientPrescriptionAdapter();
                binding.rvPrescriptions.setLayoutManager(new LinearLayoutManager(this));
                binding.rvPrescriptions.setAdapter(prescriptionAdapter);
                
                // Set click listener to show prescription details
                prescriptionAdapter.setOnPrescriptionClickListener(prescription -> {
                    showPrescriptionDetailsDialog(prescription);
                });
                
                // Set delete click listener
                prescriptionAdapter.setOnDeleteClickListener(prescription -> {
                    showDeletePrescriptionConfirmation(prescription);
                });
            }
        } catch (Exception e) {
            android.util.Log.e(TAG, "Error setting up RecyclerViews", e);
        }
    }

    private void setupClicks() {
        // See All next visit button
        if (binding.tvSeeAllNextVisit != null) {
            binding.tvSeeAllNextVisit.setOnClickListener(v -> {
                Intent intent = new Intent(this, PatientAllAppointmentsActivity.class);
                startActivity(intent);
            });
        }
        // Profile image click - opens edit profile
        binding.ivProfilePhoto.setOnClickListener(v ->
                startActivity(new Intent(this, EditProfileActivity.class)));

        // Bottom navigation
        android.view.View btnNavHome = findViewById(R.id.btnNavHome);
        android.view.View btnNavBookAppointment = findViewById(R.id.btnNavBookAppointment);
        android.view.View btnNavActivity = findViewById(R.id.btnNavActivity);
        
        if (btnNavHome != null) {
            btnNavHome.setOnClickListener(v -> {
                // Already on home, do nothing or refresh
                loadDashboardData();
            });
        }
        
        if (btnNavBookAppointment != null) {
            btnNavBookAppointment.setOnClickListener(v -> {
                startActivity(new Intent(this, SelectDoctorActivity.class));
            });
        }
        
        if (btnNavActivity != null) {
            btnNavActivity.setOnClickListener(v -> {
                Intent intent = new Intent(this, PatientActivityHistoryActivity.class);
                startActivity(intent);
            });
        }
        
        // Logout button
        binding.btnLogout.setOnClickListener(v -> {
            auth.signOut();
            NavUtil.goToWelcomeClearingBackstack(this);
            finish();
        });
    }

    private void loadDashboardData() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Load patient name and profile photo
        loadProfileData(user);

        loadAppointments(user.getUid());
        loadPrescriptions(user.getUid());
    }

    private void loadAppointments(String uid) {
        // Load all appointments and filter in memory to avoid index requirements
        db.collection("appointments")
                .addSnapshotListener(this, (snapshot, error) -> {
                    if (error != null) {
                        Toast.makeText(this, "Failed to load appointments", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    List<AppointmentModel> appointments = new ArrayList<>();
                    AppointmentModel nextApproved = null;

                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            AppointmentModel model = AppointmentModel.fromMap(doc.getData(), doc.getId());

                            // Only show appointments for this patient
                            if (model == null || model.patientId == null || !uid.equals(model.patientId)) {
                                continue;
                            }
                            
                            // Show appointments even if deleted by doctor (with message)
                            // Only filter out if patient chose to hide it from their dashboard
                            if (!model.deletedFromPatientDashboard) {
                                appointments.add(model);
                            }

                            if ("APPROVED".equalsIgnoreCase(model.status)) {
                                long time = model.scheduledTime != null ? model.scheduledTime : model.createdAt;
                                if (time >= System.currentTimeMillis()) {
                                    if (nextApproved == null || time < (nextApproved.scheduledTime != null ? nextApproved.scheduledTime : nextApproved.createdAt)) {
                                        nextApproved = model;
                                    }
                                }
                            }
                        }
                    }

                    // Sort newest first
                    appointments.sort((a, b) -> Long.compare(b.createdAt, a.createdAt));

                    appointmentAdapter.submitList(appointments);
                    binding.tvAppointmentsEmpty.setVisibility(appointments.isEmpty() ? View.VISIBLE : View.GONE);

                    if (nextApproved != null) {
                        long time = nextApproved.scheduledTime != null ? nextApproved.scheduledTime : nextApproved.createdAt;
                        // Format doctor name with verified badge
                        String doctorName = nextApproved.doctorName != null ? nextApproved.doctorName : "Unknown Doctor";
                        // Ensure doctor name has Dr. prefix if not already present
                        if (!doctorName.startsWith("Dr.") && !doctorName.startsWith("Dr ")) {
                            // Remove Mr./Mrs. prefix if present
                            if (doctorName.startsWith("Mr. ")) {
                                doctorName = doctorName.substring(4);
                            } else if (doctorName.startsWith("Mrs. ")) {
                                doctorName = doctorName.substring(5);
                            }
                            doctorName = "Dr. " + doctorName;
                        }
                        // Format with verified badge
                        SpannableString formattedDoctorName = DoctorNameFormatter.formatDoctorNameWithBadge(PatientDashboardActivity.this, doctorName);
                        // Build full text: [formatted name with badge] + " • " + date
                        String dateStr = nextAppointmentFormat.format(new Date(time));
                        String fullTextStr = doctorName + " • " + dateStr;
                        SpannableString fullText = new SpannableString(fullTextStr);
                        // Copy all spans (including the badge ImageSpan) from formattedDoctorName
                        Object[] spans = formattedDoctorName.getSpans(0, formattedDoctorName.length(), Object.class);
                        for (Object span : spans) {
                            int spanStart = formattedDoctorName.getSpanStart(span);
                            int spanEnd = formattedDoctorName.getSpanEnd(span);
                            int flags = formattedDoctorName.getSpanFlags(span);
                            fullText.setSpan(span, spanStart, spanEnd, flags);
                        }
                        binding.tvNextAppointmentValue.setText(fullText);
                    } else {
                        binding.tvNextAppointmentValue.setText("None Scheduled");
                    }
                });
    }

    private void loadPrescriptions(String uid) {
        // Load all prescriptions and filter in memory to avoid Firestore index requirements
        db.collection("prescriptions")
                .addSnapshotListener(this, (snapshot, error) -> {
                    if (error != null) {
                        Toast.makeText(this, "Failed to load prescriptions", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    List<PrescriptionModel> prescriptions = new ArrayList<>();
                    int fulfilledCount = 0;

                    if (snapshot != null && !snapshot.isEmpty()) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            PrescriptionModel model = PrescriptionModel.fromMap(doc.getData(), doc.getId());
                            if (model == null || model.patientId == null || !uid.equals(model.patientId)) {
                                continue;
                            }

                            // Hide prescriptions that patient removed from their dashboard
                            if (model.deletedFromPatientDashboard) {
                                continue;
                            }

                            prescriptions.add(model);

                            // Count fulfilled prescriptions
                            if ("FULFILLED".equalsIgnoreCase(model.status)) {
                                fulfilledCount++;
                            }
                        }
                    }
                    // If snapshot is null or empty, fulfilledCount remains 0, which is correct

                    // Sort newest prescriptions first by issuedAt
                    prescriptions.sort((a, b) -> Long.compare(b.issuedAt, a.issuedAt));

                    prescriptionAdapter.submitList(prescriptions);
                    binding.tvPrescriptionsEmpty.setVisibility(prescriptions.isEmpty() ? View.VISIBLE : View.GONE);
                    
                    // Always update progress bar with current fulfilled count
                    // This ensures the progress bar updates correctly when prescriptions are deleted
                    updateActivePrescriptionsProgress(fulfilledCount);
                });
    }
    
    /**
     * Updates the Active Prescriptions progress bar with fulfilled count
     * Progress bar always has max of 15 and wraps around after 15
     * Text shows the actual count of fulfilled prescriptions
     */
    private void updateActivePrescriptionsProgress(int fulfilledCount) {
        // Progress bar max is always 15
        final int PROGRESS_MAX = 15;
        
        // Calculate wrapped progress value
        // If count is 0-15: show 0-15
        // If count is 16-30: show 1-15 (wrapped)
        // If count is 31-45: show 1-15 (wrapped again), etc.
        int progressValue;
        if (fulfilledCount == 0) {
            progressValue = 0;
        } else if (fulfilledCount <= PROGRESS_MAX) {
            progressValue = fulfilledCount;
        } else {
            // Wrap around: 16 -> 1, 17 -> 2, 30 -> 15, 31 -> 1, etc.
            progressValue = ((fulfilledCount - 1) % PROGRESS_MAX) + 1;
        }
        
        // Update text to show only the actual count (no "/15")
        if (binding.tvActivePrescriptionsValue != null) {
            binding.tvActivePrescriptionsValue.setText(String.valueOf(fulfilledCount));
        }
        
        // Update progress bar (always max 15, with wrapped value)
        if (binding.progressActivePrescriptions != null) {
            binding.progressActivePrescriptions.setMax(PROGRESS_MAX);
            binding.progressActivePrescriptions.setProgress(progressValue);
        }
    }

    private void showDeleteConfirmation(AppointmentModel appointment) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Delete Appointment");
        builder.setMessage("Are you sure you want to delete this appointment?\n\nDoctor: " + 
                (appointment.doctorName != null ? appointment.doctorName : "Unknown") + 
                "\nDate: " + new SimpleDateFormat("MMM dd, yyyy 'at' hh:mm a", Locale.getDefault())
                        .format(new Date(appointment.scheduledTime != null ? appointment.scheduledTime : appointment.createdAt)));
        
        builder.setPositiveButton("Delete", (dialog, which) -> {
            deleteAppointment(appointment);
        });
        
        builder.setNegativeButton("Cancel", (dialog, which) -> {
            dialog.dismiss();
        });
        
        builder.show();
    }

    private void deleteAppointment(AppointmentModel appointment) {
        if (appointment.id == null || appointment.id.isEmpty()) {
            Toast.makeText(this, "Error: Appointment ID is missing", Toast.LENGTH_SHORT).show();
            return;
        }

        // Soft-delete from patient side:
        // - Hide from patient dashboard
        // - Keep visible for doctor with a clear message
        java.util.Map<String, Object> updates = new java.util.HashMap<>();
        updates.put("deletedFromPatientDashboard", true);
        updates.put("deletedAt", System.currentTimeMillis());

        String status = appointment.status != null ? appointment.status.toUpperCase() : "PENDING";
        if ("PENDING".equals(status)) {
            // Doctor has not taken any action yet
            updates.put("deletedByPatient", true);
            updates.put("deletionMessage", "Deleted by patient. No action needed.");
        } else {
            // Doctor already took some action; patient is just hiding it
            updates.put("deletionMessage", "Patient removed this from their dashboard.");
        }

        db.collection("appointments")
                .document(appointment.id)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Appointment removed from your dashboard", Toast.LENGTH_SHORT).show();
                    // The list will automatically refresh via the snapshot listener
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error updating appointment as deletedByPatient", e);
                    Toast.makeText(this, "Failed to delete appointment: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void showDeletePrescriptionConfirmation(PrescriptionModel prescription) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Delete Prescription");
        
        String doctorName = prescription.doctorName != null ? prescription.doctorName : "Unknown Doctor";
        String issuedDate = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                .format(new Date(prescription.issuedAt));
        
        builder.setMessage("Are you sure you want to delete this prescription?\n\nDoctor: " + doctorName + 
                "\nIssued on: " + issuedDate);
        
        builder.setPositiveButton("Delete", (dialog, which) -> {
            deletePrescription(prescription);
        });
        
        builder.setNegativeButton("Cancel", (dialog, which) -> {
            dialog.dismiss();
        });
        
        builder.show();
    }

    /**
     * Shows prescription details dialog with download and print options
     */
    private void showPrescriptionDetailsDialog(PrescriptionModel prescription) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_prescription_details, null);
        
        TextView tvPatientInfo = dialogView.findViewById(R.id.tvPatientInfo);
        TextView tvDoctorInfo = dialogView.findViewById(R.id.tvDoctorInfo);
        TextView tvIssuedOn = dialogView.findViewById(R.id.tvIssuedOn);
        TextView tvStatus = dialogView.findViewById(R.id.tvStatus);
        TextView tvMedications = dialogView.findViewById(R.id.tvMedications);
        Button btnPrint = dialogView.findViewById(R.id.btnPrint);
        ImageButton btnDownload = dialogView.findViewById(R.id.btnDownload);
        Button btnMarkFulfilled = dialogView.findViewById(R.id.btnMarkFulfilled);
        TextView btnClose = dialogView.findViewById(R.id.btnClose);
        
        // Hide "Mark as Fulfilled" button for patients
        if (btnMarkFulfilled != null) {
            btnMarkFulfilled.setVisibility(View.GONE);
        }
        
        // Set patient and doctor info
        String patientName = prescription.patientName != null ? prescription.patientName : "Unknown";
        String doctorName = prescription.doctorName != null ? prescription.doctorName : "Unknown";
        tvPatientInfo.setText("Patient: " + patientName + " (Patient)");
        
        // Format doctor name with verified badge
        // Ensure doctor name has proper format
        String formattedDoctorNameStr = doctorName;
        if (formattedDoctorNameStr != null && !formattedDoctorNameStr.startsWith("Dr.") && !formattedDoctorNameStr.startsWith("Dr ")) {
            // Remove Mr./Mrs. prefix if present
            if (formattedDoctorNameStr.startsWith("Mr. ")) {
                formattedDoctorNameStr = formattedDoctorNameStr.substring(4);
            } else if (formattedDoctorNameStr.startsWith("Mrs. ")) {
                formattedDoctorNameStr = formattedDoctorNameStr.substring(5);
            }
            formattedDoctorNameStr = "Dr. " + formattedDoctorNameStr;
        }
        
        // Format with verified badge - this returns a SpannableString with the badge
        SpannableString formattedDoctorName = DoctorNameFormatter.formatDoctorNameWithBadge(this, formattedDoctorNameStr);
        
        // Build the full text: "Doctor: " + [formatted name with badge] + " (Doctor)"
        // We need to preserve the badge span from formattedDoctorName
        String prefix = "Doctor: ";
        String suffix = " (Doctor)";
        String fullTextStr = prefix + formattedDoctorNameStr + suffix;
        SpannableString fullText = new SpannableString(fullTextStr);
        
        // Copy all spans (including the badge ImageSpan) from formattedDoctorName to the correct position
        Object[] spans = formattedDoctorName.getSpans(0, formattedDoctorName.length(), Object.class);
        for (Object span : spans) {
            int spanStart = formattedDoctorName.getSpanStart(span);
            int spanEnd = formattedDoctorName.getSpanEnd(span);
            int flags = formattedDoctorName.getSpanFlags(span);
            // Adjust positions to account for the "Doctor: " prefix
            fullText.setSpan(span, prefix.length() + spanStart, prefix.length() + spanEnd, flags);
        }
        
        tvDoctorInfo.setText(fullText);
        // TextView should render ImageSpan automatically
        
        // Set issued date
        SimpleDateFormat dateFormat = new SimpleDateFormat("MM/dd/yyyy", Locale.getDefault());
        tvIssuedOn.setText("Issued On: " + dateFormat.format(new Date(prescription.issuedAt)));
        
        // Set status
        String status = prescription.status != null ? prescription.status : "PENDING";
        tvStatus.setText(status);
        if ("FULFILLED".equalsIgnoreCase(status)) {
            tvStatus.setTextColor(getResources().getColor(R.color.ml_green_600, getTheme()));
        } else {
            tvStatus.setTextColor(getResources().getColor(R.color.ml_orange_600, getTheme()));
        }
        
        // Set patient message (if shown to pharmacy, patients can also see it)
        LinearLayout layoutPatientMessage = dialogView.findViewById(R.id.layoutPatientMessage);
        TextView tvPatientMessage = dialogView.findViewById(R.id.tvPatientMessage);
        if (layoutPatientMessage != null && tvPatientMessage != null) {
            if (prescription.patientMessage != null && !prescription.patientMessage.trim().isEmpty()) {
                layoutPatientMessage.setVisibility(View.VISIBLE);
                tvPatientMessage.setText(prescription.patientMessage);
            } else {
                layoutPatientMessage.setVisibility(View.GONE);
            }
        }
        
        // Set medications
        StringBuilder medsText = new StringBuilder();
        if (prescription.medications != null && !prescription.medications.isEmpty()) {
            for (PrescriptionModel.Medication med : prescription.medications) {
                if (medsText.length() > 0) medsText.append("\n");
                medsText.append(med.name);
                if (med.dosage != null && !med.dosage.isEmpty()) {
                    medsText.append(" - ").append(med.dosage);
                }
                if (med.duration != null && !med.duration.isEmpty()) {
                    medsText.append(" (").append(med.duration).append(")");
                }
            }
        } else {
            medsText.append("No medications");
        }
        tvMedications.setText(medsText.toString());
        
        // Download button
        if (btnDownload != null) {
            btnDownload.setOnClickListener(v -> {
                downloadPrescription(prescription);
            });
        }
        
        // Print button
        if (btnPrint != null) {
            btnPrint.setOnClickListener(v -> {
                printPrescription(prescription);
            });
        }
        
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(true)
                .create();
        
        // Close button
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }
        
        dialog.show();
    }
    
    /**
     * Generates prescription text content for printing/downloading
     */
    private String generatePrescriptionText(PrescriptionModel prescription) {
        StringBuilder text = new StringBuilder();
        text.append("═══════════════════════════════════════\n");
        text.append("    Med-Appointment Prescription\n");
        text.append("═══════════════════════════════════════\n\n");
        
        text.append("Patient: ").append(prescription.patientName != null ? prescription.patientName : "Unknown").append("\n");
        text.append("Doctor: ").append(prescription.doctorName != null ? prescription.doctorName : "Unknown").append("\n");
        
        SimpleDateFormat dateFormat = new SimpleDateFormat("MM/dd/yyyy", Locale.getDefault());
        text.append("Issued On: ").append(dateFormat.format(new Date(prescription.issuedAt))).append("\n");
        text.append("Status: ").append(prescription.status != null ? prescription.status : "PENDING").append("\n\n");
        
        // Add patient message if available
        if (prescription.patientMessage != null && !prescription.patientMessage.trim().isEmpty()) {
            text.append("Doctor's Instructions:\n");
            text.append(prescription.patientMessage).append("\n\n");
        }
        
        text.append("Medications:\n");
        if (prescription.medications != null && !prescription.medications.isEmpty()) {
            for (PrescriptionModel.Medication med : prescription.medications) {
                text.append("• ").append(med.name);
                if (med.dosage != null && !med.dosage.isEmpty()) {
                    text.append(" - ").append(med.dosage);
                }
                if (med.duration != null && !med.duration.isEmpty()) {
                    text.append(" (").append(med.duration).append(")");
                }
                text.append("\n");
            }
        } else {
            text.append("No medications\n");
        }
        
        if ("FULFILLED".equalsIgnoreCase(prescription.status) && prescription.pharmacyAddress != null && !prescription.pharmacyAddress.isEmpty()) {
            text.append("\nPharmacy Address: ").append(prescription.pharmacyAddress).append("\n");
        }
        
        text.append("\n═══════════════════════════════════════\n");
        return text.toString();
    }
    
    /**
     * Downloads prescription as text file to device storage
     */
    private void downloadPrescription(PrescriptionModel prescription) {
        // Check storage permission for Android 10 and below
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) 
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, 
                    new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 
                    PERMISSION_REQUEST_WRITE_STORAGE);
                return;
            }
        }
        
        try {
            String prescriptionText = generatePrescriptionText(prescription);
            String fileName = "Prescription_" + prescription.patientName.replaceAll("[^a-zA-Z0-9]", "_") + "_" + 
                             new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date(prescription.issuedAt)) + ".txt";
            
            java.io.File downloadsDir;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Use scoped storage for Android 10+
                downloadsDir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            } else {
                downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            }
            
            if (downloadsDir != null && !downloadsDir.exists()) {
                downloadsDir.mkdirs();
            }
            
            java.io.File file = new java.io.File(downloadsDir, fileName);
            java.io.FileWriter writer = new java.io.FileWriter(file);
            writer.write(prescriptionText);
            writer.flush();
            writer.close();

            // Notify media scanner so it appears in "Downloads" / gallery-like apps
            android.net.Uri fileUri = android.net.Uri.fromFile(file);
            android.content.Intent mediaScanIntent =
                    new android.content.Intent(android.content.Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, fileUri);
            sendBroadcast(mediaScanIntent);

            // Launch system chooser so user can open immediately in any app (Files, Google Drive, etc.)
            android.content.Intent viewIntent = new android.content.Intent(android.content.Intent.ACTION_VIEW);
            // Use FileProvider for content:// URI so external apps can read it safely
            android.net.Uri contentUri = FileProvider.getUriForFile(
                    this,
                    getApplicationContext().getPackageName() + ".fileprovider",
                    file);
            viewIntent.setDataAndType(contentUri, "text/plain");
            viewIntent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);

            android.content.Intent chooser = android.content.Intent.createChooser(
                    viewIntent, "Open prescription with");
            try {
                startActivity(chooser);
            } catch (android.content.ActivityNotFoundException ex) {
                // No app can handle it; just show a toast and rely on Downloads app
                String message = "Prescription downloaded: " + fileName;
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                return;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error downloading prescription", e);
            Toast.makeText(this, "Error downloading: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    /**
     * Prints prescription using Android PrintManager
     */
    private void printPrescription(PrescriptionModel prescription) {
        try {
            String prescriptionText = generatePrescriptionText(prescription);
            
            // Create WebView for printing
            WebView webView = new WebView(this);
            webView.setWebViewClient(new WebViewClient() {
                @Override
                public void onPageFinished(WebView view, String url) {
                    createPrintJob(webView, prescription.patientName);
                }
            });
            
            // Format text as HTML for better printing
            String htmlContent = "<html><body><pre style='font-family: monospace; font-size: 12px;'>" + 
                                prescriptionText.replace("\n", "<br>") + "</pre></body></html>";
            webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null);
        } catch (Exception e) {
            Log.e(TAG, "Error printing prescription", e);
            Toast.makeText(this, "Error printing: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    /**
     * Creates print job from WebView
     */
    private void createPrintJob(WebView webView, String jobName) {
        PrintManager printManager = (PrintManager) getSystemService(PRINT_SERVICE);
        if (printManager != null) {
            PrintDocumentAdapter printAdapter = webView.createPrintDocumentAdapter(jobName != null ? jobName : "Prescription");
            PrintAttributes.Builder builder = new PrintAttributes.Builder();
            builder.setMediaSize(PrintAttributes.MediaSize.ISO_A4);
            builder.setResolution(new PrintAttributes.Resolution("pdf", "pdf", 600, 600));
            builder.setMinMargins(PrintAttributes.Margins.NO_MARGINS);
            
            PrintJob printJob = printManager.print("Prescription_" + System.currentTimeMillis(), 
                    printAdapter, builder.build());
            
            if (printJob.isCompleted()) {
                Toast.makeText(this, "Print job completed", Toast.LENGTH_SHORT).show();
            } else if (printJob.isFailed()) {
                Toast.makeText(this, "Print job failed", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Print job started", Toast.LENGTH_SHORT).show();
            }
        }
    }
    
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_WRITE_STORAGE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Permission granted. Please try downloading again.", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Storage permission is required to download prescriptions", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void deletePrescription(PrescriptionModel prescription) {
        if (prescription.id == null || prescription.id.isEmpty()) {
            Toast.makeText(this, "Error: Prescription ID is missing", Toast.LENGTH_SHORT).show();
            return;
        }

        // Soft delete from patient side: hide from dashboard but keep in history
        java.util.Map<String, Object> updates = new java.util.HashMap<>();
        updates.put("deletedFromPatientDashboard", true);
        updates.put("deletedAt", System.currentTimeMillis());

        db.collection("prescriptions")
                .document(prescription.id)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Prescription deleted from dashboard", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error deleting prescription", e);
                    Toast.makeText(this, "Failed to delete prescription: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
}
