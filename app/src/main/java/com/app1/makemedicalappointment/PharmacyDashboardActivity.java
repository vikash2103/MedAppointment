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
import android.text.TextWatcher;
import android.text.Editable;
import com.app1.makemedicalappointment.util.DoctorNameFormatter;
import android.view.LayoutInflater;
import android.view.View;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.app1.makemedicalappointment.util.DoctorNameFormatter;
import com.bumptech.glide.Glide;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.adapter.PharmacyPrescriptionAdapter;
import com.app1.makemedicalappointment.model.PrescriptionModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class PharmacyDashboardActivity extends AppCompatActivity {
    
    private static final String TAG = "PharmacyDashboard";
    private static final int PERMISSION_REQUEST_WRITE_STORAGE = 100;
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private RecyclerView recyclerViewPrescriptions;
    private PharmacyPrescriptionAdapter adapter;
    private final List<PrescriptionModel> allPrescriptions = new ArrayList<>();
    private final List<PrescriptionModel> filteredPrescriptions = new ArrayList<>();
    
    private TextView tvToFulfillCount;
    private TextView tvTodayTarget;
    private TextView tvPendingFulfillCount;
    private TextView tvMarkToFulfillMessage;
    private TextView tvFulfilledCount;
    private TextView tvPharmacyName;
    private android.widget.ImageView ivProfilePhoto;
    private EditText etSearch;
    private CheckBox cbShowFulfilled;
    private TextView tvEmpty;
    private android.widget.ProgressBar progressToFulfill;
    private android.widget.ProgressBar progressPendingFulfill;
    private Button btnResetAllTime;
    
    private String currentPharmacyId;
    private boolean isAdminView = false; // true when admin is viewing a pharmacy dashboard
    private long allTimeFulfilledCount = 0;
    // Availability card views
    private TextView tvAvailabilitySummary;
    private TextView tvAvailabilityToday;
    
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pharmacy_dashboard);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        // Initialize views
        recyclerViewPrescriptions = findViewById(R.id.rvPrescriptions);
        tvToFulfillCount = findViewById(R.id.tvToFulfillCount);
        tvTodayTarget = findViewById(R.id.tvTodayTarget);
        tvPendingFulfillCount = findViewById(R.id.tvPendingFulfillCount);
        tvMarkToFulfillMessage = findViewById(R.id.tvMarkToFulfillMessage);
        tvFulfilledCount = findViewById(R.id.tvFulfilledCount);
        tvPharmacyName = findViewById(R.id.tvPharmacyName);
        ivProfilePhoto = findViewById(R.id.ivProfilePhoto);
        etSearch = findViewById(R.id.etSearch);
        cbShowFulfilled = findViewById(R.id.cbShowFulfilled);
        tvEmpty = findViewById(R.id.tvEmpty);
        progressToFulfill = findViewById(R.id.progressToFulfill);
        progressPendingFulfill = findViewById(R.id.progressPendingFulfill);
        btnResetAllTime = findViewById(R.id.btnResetAllTime);
        tvAvailabilitySummary = findViewById(R.id.tvAvailabilitySummary);
        tvAvailabilityToday = findViewById(R.id.tvAvailabilityToday);
        
        // Reset all-time fulfilled button
        if (btnResetAllTime != null) {
            btnResetAllTime.setOnClickListener(v -> showResetConfirmation());
        }
        
        // Profile image click - opens edit profile
        if (ivProfilePhoto != null) {
            ivProfilePhoto.setOnClickListener(v -> {
                startActivity(new android.content.Intent(this, EditProfileActivity.class));
            });
        }
        
        // Pharmacy name click - opens edit profile
        if (tvPharmacyName != null) {
            tvPharmacyName.setOnClickListener(v -> {
                startActivity(new android.content.Intent(this, EditProfileActivity.class));
            });
        }
        
        // Setup RecyclerView
        if (recyclerViewPrescriptions != null) {
            adapter = new PharmacyPrescriptionAdapter();
            recyclerViewPrescriptions.setLayoutManager(new LinearLayoutManager(this));
            recyclerViewPrescriptions.setAdapter(adapter);
            
            // Set click listener for prescription items
            adapter.setOnPrescriptionClickListener(prescription -> {
                showPrescriptionDetailsDialog(prescription);
            });
        }

        // Search functionality
        if (etSearch != null) {
            etSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filterPrescriptions();
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }

        // Show Fulfilled checkbox
        if (cbShowFulfilled != null) {
            cbShowFulfilled.setOnCheckedChangeListener((buttonView, isChecked) -> {
                filterPrescriptions();
            });
        }

        // Load pharmacy profile (name/photo/availability/fulfill stats)
        // Check if admin is opening this dashboard for a specific pharmacy
        String adminViewPharmacyId = getIntent().getStringExtra("adminViewPharmacyId");
        if (adminViewPharmacyId != null && !adminViewPharmacyId.isEmpty()) {
            isAdminView = true;
            currentPharmacyId = adminViewPharmacyId;
            loadPharmacyProfile();
        } else {
            com.google.firebase.auth.FirebaseUser currentUser = auth.getCurrentUser();
            if (currentUser != null) {
                currentPharmacyId = currentUser.getUid();
                loadPharmacyProfile();
            }
        }

        // Bottom navigation (4 buttons)
        View btnNavHome = findViewById(R.id.btnNavHome);
        View btnNavQueue = findViewById(R.id.btnNavQueue);
        View btnNavActivity = findViewById(R.id.btnNavActivity);
        View btnNavMessages = findViewById(R.id.btnNavMessages);

        if (btnNavHome != null) {
            btnNavHome.setOnClickListener(v -> {
                // Already on home, just reload current data
                loadPrescriptions();
            });
        }

        if (btnNavQueue != null) {
            // "Updated" button keeps current behavior for now (reload dashboard data)
            btnNavQueue.setOnClickListener(v -> loadPrescriptions());
        }

        if (btnNavActivity != null) {
            // Open full activity history screen
            btnNavActivity.setOnClickListener(v -> {
                Intent intent = new Intent(this, PharmacyActivityActivity.class);
                if (isAdminView && currentPharmacyId != null) {
                    intent.putExtra("adminViewPharmacyId", currentPharmacyId);
                }
                startActivity(intent);
            });
        }

        if (btnNavMessages != null) {
            btnNavMessages.setOnClickListener(v -> {
                Intent intent = new Intent(this, PharmacyMessagesActivity.class);
                startActivity(intent);
            });
        }

        // Logout button
        Button btnLogout = findViewById(R.id.btnLogout);
        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                FirebaseAuth.getInstance().signOut();
                NavUtil.goToWelcomeClearingBackstack(this);
                finish();
            });
        }

        // Load all prescriptions
        loadPrescriptions();
    }

    private void loadPrescriptions() {
        // Load ALL prescriptions - all pharmacies can see all prescriptions
        db.collection("prescriptions")
                .orderBy("issuedAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        Toast.makeText(this, "Error loading prescriptions: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        allPrescriptions.clear();
                        filteredPrescriptions.clear();
                        updateUI();
                        return;
                    }

                    allPrescriptions.clear();

                    if (snapshot != null && !snapshot.isEmpty()) {
                        for (QueryDocumentSnapshot doc : snapshot) {
                            Map<String, Object> data = doc.getData();
                            PrescriptionModel prescription = PrescriptionModel.fromMap(data, doc.getId());
                            // Only add prescriptions assigned to this pharmacy
                            if (currentPharmacyId != null && prescription.pharmacyId != null) {
                                if (currentPharmacyId.equals(prescription.pharmacyId)) {
                            allPrescriptions.add(prescription);
                                }
                            } else if (currentPharmacyId == null) {
                                // If pharmacyId is not set yet, add all (will be filtered later)
                                allPrescriptions.add(prescription);
                            }
                        }
                    }

                    // Update counts
                    updateCounts();
                    
                    // Filter and update UI
                    filterPrescriptions();
                });
    }

    private void updateCounts() {
        int fulfilledTodayCount = 0;
        int totalFulfilledToday = 0;
        int pendingFulfillCount = 0;
        int totalPendingFulfill = 0;
        
        // Calculate today's date range (start and end of today)
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0);
        cal.set(java.util.Calendar.MINUTE, 0);
        cal.set(java.util.Calendar.SECOND, 0);
        cal.set(java.util.Calendar.MILLISECOND, 0);
        long todayStart = cal.getTimeInMillis();
        
        cal.set(java.util.Calendar.HOUR_OF_DAY, 23);
        cal.set(java.util.Calendar.MINUTE, 59);
        cal.set(java.util.Calendar.SECOND, 59);
        long todayEnd = cal.getTimeInMillis();
        
        for (PrescriptionModel prescription : allPrescriptions) {
            String status = prescription.status != null ? prescription.status.toUpperCase() : "PENDING";
            if ("FULFILLED".equals(status)) {
                totalFulfilledToday++;
                // Check if fulfilled today
                if (prescription.fulfilledAt != null && prescription.fulfilledAt >= todayStart && prescription.fulfilledAt <= todayEnd) {
                    fulfilledTodayCount++;
                }
            } else {
                // Pending to fulfill
                pendingFulfillCount++;
                totalPendingFulfill++;
            }
        }
        
        // Calculate dynamic target (multiples of 15) - automatically increases when achieved
        int currentTarget = calculateCurrentTarget(fulfilledTodayCount);
        int dynamicTotalPendingFulfill = calculateNextMultipleOf15(pendingFulfillCount);
        
        // Update to fulfill today (fulfilled today)
        if (tvTodayTarget != null) {
            tvTodayTarget.setText("Today Target: " + currentTarget);
        }
        if (tvToFulfillCount != null) {
            tvToFulfillCount.setText(fulfilledTodayCount + " done");
        }
        if (progressToFulfill != null) {
            progressToFulfill.setMax(currentTarget);
            progressToFulfill.setProgress(fulfilledTodayCount);
        }
        
        // Update pending to fulfill - show only number, slow progress bar
        if (tvPendingFulfillCount != null) {
            tvPendingFulfillCount.setText(String.valueOf(pendingFulfillCount));
        }
        
        // Show "Mark these to fulfill" message if pending count is 10 or more
        if (tvMarkToFulfillMessage != null) {
            if (pendingFulfillCount >= 10) {
                tvMarkToFulfillMessage.setVisibility(View.VISIBLE);
            } else {
                tvMarkToFulfillMessage.setVisibility(View.GONE);
            }
        }
        
        // Progress bar increases slowly - max is 10, progress based on count (capped at 10)
        if (progressPendingFulfill != null) {
            progressPendingFulfill.setMax(10);
            // Progress increases slowly: 1 pending = 10%, 2 = 20%, etc., up to 10 = 100%
            int progress = Math.min(pendingFulfillCount, 10);
            progressPendingFulfill.setProgress(progress);
        }
    }
    
    /**
     * Calculates the current target based on the count
     * If count is 0-14, target is 15. If count is 15, target becomes 30, etc.
     * Automatically increases when target is achieved
     */
    private int calculateCurrentTarget(int count) {
        if (count == 0) {
            return 15;
        }
        // If count is exactly a multiple of 15, move to next target (achieved current target)
        if (count % 15 == 0) {
            return count + 15;
        }
        // Otherwise, calculate the next multiple of 15 as target
        return ((count / 15) + 1) * 15;
    }
    
    /**
     * Calculates the next multiple of 15 based on the current count
     * If count is 0, returns 15. If count is 15, returns 30, etc.
     */
    private int calculateNextMultipleOf15(int count) {
        if (count == 0) {
            return 15;
        }
        // Calculate the next multiple of 15
        int nextMultiple = ((count / 15) + 1) * 15;
        // If count is exactly a multiple of 15, return the next one
        if (count % 15 == 0) {
            return nextMultiple;
        }
        return nextMultiple;
    }
    
    /**
     * Updates the all-time fulfilled count display
     */
    private void updateAllTimeDisplay() {
        if (tvFulfilledCount != null) {
            tvFulfilledCount.setText(String.valueOf(allTimeFulfilledCount));
        }
    }

    /**
     * Updates pharmacy availability summary and today's status based on days list
     * and optional schedule map. If schedule is missing, uses same default hours
     * as doctors:
     *  - Sunday: 11:00 AM - 5:00 PM
     *  - Mon–Sat: 9:00 AM - 5:30 PM
     */
    private void updateAvailabilityCard(java.util.List<String> availabilityDays,
                                        java.util.Map<String, String> availabilitySchedule) {
        if (tvAvailabilitySummary == null || tvAvailabilityToday == null) return;

        if (availabilityDays == null || availabilityDays.isEmpty()) {
            tvAvailabilitySummary.setText("Availability not set. Please contact admin.");
            tvAvailabilityToday.setText("Today: -");
            return;
        }

        java.util.Set<String> daysSet = new java.util.HashSet<>(availabilityDays);
        StringBuilder summary = new StringBuilder();

        if (availabilitySchedule != null && !availabilitySchedule.isEmpty()) {
            String[] order = {"MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"};
            String[] labels = {"Mon","Tue","Wed","Thu","Fri","Sat","Sun"};
            for (int i = 0; i < order.length; i++) {
                String key = order[i];
                if (!daysSet.contains(key)) continue;
                String time = availabilitySchedule.get(key);
                if (time == null || time.trim().isEmpty()) {
                    boolean sunday = "SUNDAY".equals(key);
                    time = sunday ? "11:00 AM - 5:00 PM" : "9:00 AM - 5:30 PM";
                }
                if (summary.length() > 0) summary.append("\n");
                summary.append(labels[i]).append(": ").append(time);
            }
        } else {
            if (daysSet.contains("MONDAY") || daysSet.contains("TUESDAY") || daysSet.contains("WEDNESDAY")
                    || daysSet.contains("THURSDAY") || daysSet.contains("FRIDAY") || daysSet.contains("SATURDAY")) {
                summary.append("Mon–Sat: 9:00 AM - 5:30 PM");
            }
            if (daysSet.contains("SUNDAY")) {
                if (summary.length() > 0) summary.append("\n");
                summary.append("Sun: 11:00 AM - 5:00 PM");
            }
        }

        // Off days line
        java.util.List<String> all = java.util.Arrays.asList(
                "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY");
        java.util.List<String> off = new java.util.ArrayList<>();
        for (String d : all) {
            if (!daysSet.contains(d)) off.add(d);
        }
        if (!off.isEmpty()) {
            if (summary.length() > 0) summary.append("\n");
            summary.append("Off: ").append(formatDayList(off));
        }

        tvAvailabilitySummary.setText(summary.toString());

        // Today's status
        java.util.Calendar cal = java.util.Calendar.getInstance();
        int dayOfWeek = cal.get(java.util.Calendar.DAY_OF_WEEK);
        String todayKey;
        String todayLabel;
        boolean sunday = (dayOfWeek == java.util.Calendar.SUNDAY);
        switch (dayOfWeek) {
            case java.util.Calendar.MONDAY:
                todayKey = "MONDAY"; todayLabel = "Monday"; break;
            case java.util.Calendar.TUESDAY:
                todayKey = "TUESDAY"; todayLabel = "Tuesday"; break;
            case java.util.Calendar.WEDNESDAY:
                todayKey = "WEDNESDAY"; todayLabel = "Wednesday"; break;
            case java.util.Calendar.THURSDAY:
                todayKey = "THURSDAY"; todayLabel = "Thursday"; break;
            case java.util.Calendar.FRIDAY:
                todayKey = "FRIDAY"; todayLabel = "Friday"; break;
            case java.util.Calendar.SATURDAY:
                todayKey = "SATURDAY"; todayLabel = "Saturday"; break;
            case java.util.Calendar.SUNDAY:
            default:
                todayKey = "SUNDAY"; todayLabel = "Sunday"; break;
        }

        if (!daysSet.contains(todayKey)) {
            tvAvailabilityToday.setText("Today (" + todayLabel + "): Closed");
        } else {
            String hours = null;
            if (availabilitySchedule != null && availabilitySchedule.containsKey(todayKey)) {
                hours = availabilitySchedule.get(todayKey);
            }
            if (hours == null || hours.trim().isEmpty()) {
                hours = sunday ? "11:00 AM - 5:00 PM" : "9:00 AM - 5:30 PM";
            }
            tvAvailabilityToday.setText("Today (" + todayLabel + "): " + hours);
        }
    }

    /**
     * Helper to format day codes like ["MONDAY","TUESDAY"] -> "Mon, Tue"
     */
    private String formatDayList(java.util.List<String> days) {
        java.util.List<String> shortNames = new java.util.ArrayList<>();
        for (String d : days) {
            switch (d) {
                case "MONDAY": shortNames.add("Mon"); break;
                case "TUESDAY": shortNames.add("Tue"); break;
                case "WEDNESDAY": shortNames.add("Wed"); break;
                case "THURSDAY": shortNames.add("Thu"); break;
                case "FRIDAY": shortNames.add("Fri"); break;
                case "SATURDAY": shortNames.add("Sat"); break;
                case "SUNDAY": shortNames.add("Sun"); break;
            }
        }
        return android.text.TextUtils.join(", ", shortNames);
    }

    
    /**
     * Shows confirmation dialog before resetting all-time fulfilled count
     */
    private void showResetConfirmation() {
        new AlertDialog.Builder(this)
                .setTitle("Reset All-Time Fulfilled")
                .setMessage("Are you sure you want to reset the all-time fulfilled count to 0? This action cannot be undone.")
                .setPositiveButton("Reset", (dialog, which) -> resetAllTimeFulfilled())
                .setNegativeButton("Cancel", null)
                .show();
        }
    
    /**
     * Resets all-time fulfilled count to 0
     */
    private void resetAllTimeFulfilled() {
        allTimeFulfilledCount = 0;
        if (currentPharmacyId == null || currentPharmacyId.isEmpty()) {
            Toast.makeText(this, "Error: Pharmacy ID is missing", Toast.LENGTH_SHORT).show();
            return;
        }
        
        db.collection("users").document(currentPharmacyId)
                .update("allTimeFulfilledCount", 0)
                .addOnSuccessListener(v -> {
                    updateAllTimeDisplay();
                    Toast.makeText(this, "All-time fulfilled count reset to 0", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e(TAG, "Error resetting all-time fulfilled count", e);
                    Toast.makeText(this, "Error resetting count: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void filterPrescriptions() {
        filteredPrescriptions.clear();
        
        String searchQuery = etSearch != null ? etSearch.getText().toString().toLowerCase().trim() : "";
        boolean showFulfilled = cbShowFulfilled != null && cbShowFulfilled.isChecked();
        
        for (PrescriptionModel prescription : allPrescriptions) {
            // Filter by pharmacyId - only show prescriptions assigned to this pharmacy
            if (currentPharmacyId != null && prescription.pharmacyId != null) {
                if (!currentPharmacyId.equals(prescription.pharmacyId)) {
                    continue; // Skip prescriptions not assigned to this pharmacy
                }
            } else if (currentPharmacyId != null) {
                // If pharmacyId is set but prescription doesn't have one, skip it
                continue;
            }
            
            String status = prescription.status != null ? prescription.status.toUpperCase() : "PENDING";
            boolean isFulfilled = "FULFILLED".equals(status);
            
            // Filter by fulfilled status
            // If showFulfilled is checked, show only fulfilled. If unchecked, show only pending
            if (showFulfilled && !isFulfilled) {
                continue; // Skip pending when showing fulfilled
            }
            if (!showFulfilled && isFulfilled) {
                continue; // Skip fulfilled when showing pending (default)
            }
            
            // Filter by search query
            if (!searchQuery.isEmpty()) {
                String patientName = prescription.patientName != null ? prescription.patientName.toLowerCase() : "";
                String doctorName = prescription.doctorName != null ? prescription.doctorName.toLowerCase() : "";
                if (!patientName.contains(searchQuery) && !doctorName.contains(searchQuery)) {
                    continue;
                }
            }
            
            filteredPrescriptions.add(prescription);
        }
        
        updateUI();
    }

    private void updateUI() {
        if (adapter != null) {
            adapter.submitList(filteredPrescriptions);
        }
        
        if (tvEmpty != null) {
            tvEmpty.setVisibility(filteredPrescriptions.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private void showPrescriptionDetailsDialog(PrescriptionModel prescription) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_prescription_details, null);
        
        TextView tvPatientInfo = dialogView.findViewById(R.id.tvPatientInfo);
        TextView tvDoctorInfo = dialogView.findViewById(R.id.tvDoctorInfo);
        TextView tvIssuedOn = dialogView.findViewById(R.id.tvIssuedOn);
        TextView tvStatus = dialogView.findViewById(R.id.tvStatus);
        TextView tvMedications = dialogView.findViewById(R.id.tvMedications);
        TextView tvUpdatedBanner = dialogView.findViewById(R.id.tvUpdatedBanner);
        Button btnPrint = dialogView.findViewById(R.id.btnPrint);
        Button btnMarkFulfilled = dialogView.findViewById(R.id.btnMarkFulfilled);
        TextView btnClose = dialogView.findViewById(R.id.btnClose);
        
        // Show big banner for updated prescriptions
        if (tvUpdatedBanner != null) {
            tvUpdatedBanner.setVisibility(prescription.updated ? View.VISIBLE : View.GONE);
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
        
        // Format with verified badge
        SpannableString formattedDoctorName = DoctorNameFormatter.formatDoctorNameWithBadge(this, formattedDoctorNameStr);
        
        // Build the full text: "Doctor: " + [formatted name with badge] + " (Doctor)"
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
        
        // Set issued date
        SimpleDateFormat dateFormat = new SimpleDateFormat("MM/dd/yyyy", Locale.getDefault());
        tvIssuedOn.setText("Issued On: " + dateFormat.format(new Date(prescription.issuedAt)));
        
        // Set status
        String status = prescription.status != null ? prescription.status : "PENDING";
        tvStatus.setText(status);
        if ("FULFILLED".equalsIgnoreCase(status)) {
            tvStatus.setTextColor(getResources().getColor(R.color.ml_green_600, getTheme()));
            btnMarkFulfilled.setEnabled(false);
            btnMarkFulfilled.setText("Already Fulfilled");
        } else {
            tvStatus.setTextColor(getResources().getColor(R.color.ml_orange_600, getTheme()));
        }
        
        // Set patient message (if shown to pharmacy)
        LinearLayout layoutPatientMessage = dialogView.findViewById(R.id.layoutPatientMessage);
        TextView tvPatientMessage = dialogView.findViewById(R.id.tvPatientMessage);
        if (layoutPatientMessage != null && tvPatientMessage != null) {
            if (prescription.showMessageToPharmacy && prescription.patientMessage != null && !prescription.patientMessage.trim().isEmpty()) {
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
        ImageButton btnDownload = dialogView.findViewById(R.id.btnDownload);
        if (btnDownload != null) {
            btnDownload.setOnClickListener(v -> {
                downloadPrescription(prescription);
            });
        }
        
        // Build dialog
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(true)
                .create();
        
        // Print button
        btnPrint.setOnClickListener(v -> printPrescription(prescription));

        // Mark as Fulfilled button
        if (!"FULFILLED".equalsIgnoreCase(status)) {
            btnMarkFulfilled.setOnClickListener(v -> {
                markAsFulfilled(prescription);
                dialog.dismiss();
            });
        }

        // Close button
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }
        
        dialog.show();
    }

    public void markAsFulfilled(PrescriptionModel prescription) {
        if (prescription.id == null || prescription.id.isEmpty()) {
            Toast.makeText(this, "Error: Prescription ID is missing", Toast.LENGTH_SHORT).show();
            return;
        }

        // Get current pharmacy user to fetch address
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        // Fetch pharmacy address
        db.collection("users").document(currentUser.getUid())
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    String pharmacyAddress = documentSnapshot.getString("address");
                    
                    // If address field is empty or null, construct it from separate address fields
                    if (TextUtils.isEmpty(pharmacyAddress)) {
                        String addressLine1 = documentSnapshot.getString("addressLine1");
                        String addressLine2 = documentSnapshot.getString("addressLine2");
                        String city = documentSnapshot.getString("city");
                        String state = documentSnapshot.getString("state");
                        String country = documentSnapshot.getString("country");
                        String zipCode = documentSnapshot.getString("zipCode");
                        
                        // Build full address from separate fields
                        StringBuilder addressBuilder = new StringBuilder();
                        if (!TextUtils.isEmpty(addressLine1)) {
                            addressBuilder.append(addressLine1);
                        }
                        if (!TextUtils.isEmpty(addressLine2)) {
                            if (addressBuilder.length() > 0) {
                                addressBuilder.append(", ");
                            }
                            addressBuilder.append(addressLine2);
                        }
                        if (!TextUtils.isEmpty(city)) {
                            if (addressBuilder.length() > 0) {
                                addressBuilder.append(", ");
                            }
                            addressBuilder.append(city);
                        }
                        if (!TextUtils.isEmpty(state)) {
                            if (addressBuilder.length() > 0) {
                                addressBuilder.append(", ");
                            }
                            addressBuilder.append(state);
                        }
                        if (!TextUtils.isEmpty(country)) {
                            if (addressBuilder.length() > 0) {
                                addressBuilder.append(", ");
                            }
                            addressBuilder.append(country);
                        }
                        if (!TextUtils.isEmpty(zipCode)) {
                            if (addressBuilder.length() > 0) {
                                addressBuilder.append(" ");
                            }
                            addressBuilder.append(zipCode);
                        }
                        pharmacyAddress = addressBuilder.toString();
                    }
                    
                    // If still empty, set to empty string
                    if (pharmacyAddress == null) {
                        pharmacyAddress = "";
                    }

                    // Update prescription status to FULFILLED and add fulfilledAt timestamp and pharmacy address
                    java.util.Map<String, Object> updates = new java.util.HashMap<>();
                    updates.put("status", "FULFILLED");
                    updates.put("fulfilledAt", System.currentTimeMillis());
                    updates.put("pharmacyAddress", pharmacyAddress);

                    db.collection("prescriptions")
                            .document(prescription.id)
                            .update(updates)
                            .addOnSuccessListener(aVoid -> {
                                // Increment all-time fulfilled count
                                incrementAllTimeFulfilledCount();
                                Toast.makeText(this, "Prescription marked as fulfilled", Toast.LENGTH_SHORT).show();
                                // The list will automatically refresh via the snapshot listener
                            })
                            .addOnFailureListener(e -> {
                                android.util.Log.e(TAG, "Error marking prescription as fulfilled", e);
                                Toast.makeText(this, "Failed to mark as fulfilled: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e(TAG, "Error fetching pharmacy address", e);
                    Toast.makeText(this, "Failed to fetch pharmacy address", Toast.LENGTH_SHORT).show();
                });
    }
    
    /**
     * Increments the all-time fulfilled count for the current pharmacy
     */
    private void incrementAllTimeFulfilledCount() {
        if (currentPharmacyId == null || currentPharmacyId.isEmpty()) {
            return;
        }
        
        // Use Firestore transaction to safely increment the count
        db.collection("users").document(currentPharmacyId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    long currentCount = 0;
                    if (documentSnapshot != null && documentSnapshot.exists()) {
                        Object countObj = documentSnapshot.get("allTimeFulfilledCount");
                        if (countObj instanceof Number) {
                            currentCount = ((Number) countObj).longValue();
                        }
                    }
                    
                    // Increment and update
                    long newCount = currentCount + 1;
                    db.collection("users").document(currentPharmacyId)
                            .update("allTimeFulfilledCount", newCount)
                            .addOnSuccessListener(v -> {
                                allTimeFulfilledCount = newCount;
                                updateAllTimeDisplay();
                                android.util.Log.d(TAG, "All-time fulfilled count incremented to: " + newCount);
                            })
                            .addOnFailureListener(e -> {
                                android.util.Log.e(TAG, "Error updating all-time fulfilled count", e);
                            });
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e(TAG, "Error reading all-time fulfilled count", e);
                });
    }
    
    /**
     * Loads pharmacy name, profile photo, availability, and all-time fulfilled count from Firestore.
     * When admin opens a specific pharmacy dashboard (adminViewPharmacyId), we show that pharmacy
     * instead of the admin account.
     */
    private void loadPharmacyProfile() {
        com.google.firebase.auth.FirebaseUser firebaseUser = auth.getCurrentUser();
        String profileUserId = currentPharmacyId != null ? currentPharmacyId
                : (firebaseUser != null ? firebaseUser.getUid() : null);
        if (profileUserId == null) {
            return;
        }
        
        db.collection("users").document(profileUserId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot != null && documentSnapshot.exists()) {
                        String pharmacyName = documentSnapshot.getString("name");
                        if (pharmacyName == null || pharmacyName.isEmpty()) {
                            pharmacyName = documentSnapshot.getString("email");
                        }
                        if (tvPharmacyName != null) {
                            // Format pharmacy name with verified badge at the end
                            SpannableString formattedName = DoctorNameFormatter.formatPharmacyNameWithBadge(PharmacyDashboardActivity.this, pharmacyName);
                            tvPharmacyName.setText(formattedName);
                        }
                        
                        // Load Cloudinary profile image URL from Firestore
                        String profileImageUrl = documentSnapshot.getString("profileImageUrl");
                        if (!  TextUtils.isEmpty(profileImageUrl) && ivProfilePhoto != null) {
                            // Load image from Cloudinary URL using Glide
                            Glide.with(PharmacyDashboardActivity.this)
                                    .load(profileImageUrl)
                                    .placeholder(R.mipmap.ic_launcher_round)
                                    .error(R.mipmap.ic_launcher_round)
                                    .circleCrop()
                                    .into(ivProfilePhoto);
                        } else {
                            // No photo - show default placeholder
                            if (ivProfilePhoto != null) {
                                ivProfilePhoto.setImageResource(R.mipmap.ic_launcher_round);
                            }
                        }
                        
                        // Load all-time fulfilled count
                        Object countObj = documentSnapshot.get("allTimeFulfilledCount");
                        if (countObj instanceof Number) {
                            allTimeFulfilledCount = ((Number) countObj).longValue();
                        } else {
                            allTimeFulfilledCount = 0;
                        }
                        updateAllTimeDisplay();

                        // Load availability info (if present)
                        @SuppressWarnings("unchecked")
                        java.util.List<String> availabilityDays =
                                (java.util.List<String>) documentSnapshot.get("availabilityDays");
                        @SuppressWarnings("unchecked")
                        java.util.Map<String, String> availabilitySchedule =
                                (java.util.Map<String, String>) documentSnapshot.get("availabilitySchedule");
                        updateAvailabilityCard(availabilityDays, availabilitySchedule);
                    } else {
                        // Fallback if document doesn't exist
                        if (tvPharmacyName != null) {
                            // Format pharmacy name with verified badge at the end
                            String email = firebaseUser != null ? firebaseUser.getEmail() : "Pharmacy";
                            SpannableString formattedName = DoctorNameFormatter.formatPharmacyNameWithBadge(PharmacyDashboardActivity.this, email);
                            tvPharmacyName.setText(formattedName);
                        }
                        if (ivProfilePhoto != null) {
                            ivProfilePhoto.setImageResource(R.mipmap.ic_launcher_round);
                        }
                        allTimeFulfilledCount = 0;
                        updateAllTimeDisplay();
                        updateAvailabilityCard(null, null);
                    }
                })
                .addOnFailureListener(e -> {
                    // Fallback on error
                    if (tvPharmacyName != null) {
                        // Format pharmacy name with verified badge at the end
                        String email = firebaseUser != null ? firebaseUser.getEmail() : "Pharmacy";
                        SpannableString formattedName = DoctorNameFormatter.formatPharmacyNameWithBadge(PharmacyDashboardActivity.this, email);
                        tvPharmacyName.setText(formattedName);
                    }
                    if (ivProfilePhoto != null) {
                        ivProfilePhoto.setImageResource(R.mipmap.ic_launcher_round);
                    }
                    allTimeFulfilledCount = 0;
                    updateAllTimeDisplay();
                    updateAvailabilityCard(null, null);
                });
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        // Reload pharmacy profile data when returning from EditProfileActivity
        com.google.firebase.auth.FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser != null) {
            loadPharmacyProfile();
        }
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
        
        // Add patient message if shown to pharmacy
        if (prescription.showMessageToPharmacy && prescription.patientMessage != null && !prescription.patientMessage.trim().isEmpty()) {
            text.append("Doctor's Instructions for Patient:\n");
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
    public void downloadPrescription(PrescriptionModel prescription) {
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

            // Launch system chooser so user can open immediately in any app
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
                String message = "Prescription downloaded: " + fileName;
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                return;
            }
        } catch (Exception e) {
            android.util.Log.e(TAG, "Error downloading prescription", e);
            Toast.makeText(this, "Error downloading: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    /**
     * Prints prescription using Android PrintManager
     */
    public void printPrescription(PrescriptionModel prescription) {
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
            android.util.Log.e(TAG, "Error printing prescription", e);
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
}
