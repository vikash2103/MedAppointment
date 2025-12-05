package com.app1.makemedicalappointment;

import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.adapter.DoctorAppointmentsAdapter;
import com.app1.makemedicalappointment.model.AppointmentModel;
import com.app1.makemedicalappointment.util.DoctorNameFormatter;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DoctorDashboardActivity extends AppCompatActivity {

    private static final String TAG = "DoctorDashboard";
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private FirebaseUser currentUser;
    
    private RecyclerView recyclerViewAppointments;
    private DoctorAppointmentsAdapter adapter;
    private final List<AppointmentModel> appointmentList = new ArrayList<>();
    
    private TextView tvTabRequests;
    private TextView tvTabPrescriptionRequests;
    private TextView tvTabSchedule;
    private View viewTabIndicator;
    
    private TextView tvPendingCount;
    private TextView tvApprovedCount;
    private TextView tvApprovedDate;
    private TextView tvAllTimeApproved;
    private TextView tvTodayUpcomingCount;
    private TextView tvTodayUpcomingRemaining;
    // Availability card views
    private TextView tvAvailabilitySummary;
    private TextView tvAvailabilityToday;
    private android.widget.ProgressBar progressPending;
    private android.widget.ProgressBar progressApproved;
    private android.widget.ProgressBar progressTodayUpcoming;
    private Button btnResetAllTime;
    
    private ImageView ivProfilePhoto;
    
    private String currentTab = "REQUESTS"; // "REQUESTS" or "SCHEDULE"
    private String currentDoctorId;
    private boolean isAdminView = false; // true when admin is viewing a doctor's dashboard
    private long allTimeApprovedCount = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_doctor_dashboard);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        currentUser = auth.getCurrentUser();

        // Check if admin is opening this dashboard for a specific doctor
        String adminViewDoctorId = getIntent().getStringExtra("adminViewDoctorId");
        if (adminViewDoctorId != null && !adminViewDoctorId.isEmpty()) {
            isAdminView = true;
            currentDoctorId = adminViewDoctorId;
        } else {
            if (currentUser == null) {
                Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
            currentDoctorId = currentUser.getUid();
        }

        // Initialize views
        recyclerViewAppointments = findViewById(R.id.rvDoctorAppointments);
        tvTabRequests = findViewById(R.id.tvTabRequests);
        tvTabPrescriptionRequests = findViewById(R.id.tvTabPrescriptionRequests);
        tvTabSchedule = findViewById(R.id.tvTabSchedule);
        viewTabIndicator = findViewById(R.id.viewTabIndicatorDoctor);
        tvPendingCount = findViewById(R.id.tvPendingCount);
        tvApprovedCount = findViewById(R.id.tvApprovedCount);
        tvApprovedDate = findViewById(R.id.tvApprovedDate);
        tvAllTimeApproved = findViewById(R.id.tvAllTimeApproved);
        tvTodayUpcomingCount = findViewById(R.id.tvTodayUpcomingCount);
        tvTodayUpcomingRemaining = findViewById(R.id.tvTodayUpcomingRemaining);
        tvAvailabilitySummary = findViewById(R.id.tvAvailabilitySummary);
        tvAvailabilityToday = findViewById(R.id.tvAvailabilityToday);
        progressPending = findViewById(R.id.progressPending);
        progressApproved = findViewById(R.id.progressApproved);
        progressTodayUpcoming = findViewById(R.id.progressTodayUpcoming);
        btnResetAllTime = findViewById(R.id.btnResetAllTime);
        ivProfilePhoto = findViewById(R.id.ivProfilePhoto);
        
        // Reset all-time approved button
        if (btnResetAllTime != null) {
            btnResetAllTime.setOnClickListener(v -> showResetConfirmation());
        }
        
        // Profile image click - opens edit profile
        if (ivProfilePhoto != null) {
            ivProfilePhoto.setOnClickListener(v ->
                    startActivity(new Intent(this, EditProfileActivity.class)));
        }
        
        // Bottom navigation (4 buttons)
        android.view.View btnNavHome = findViewById(R.id.btnNavHome);
        android.view.View btnNavApplyLeave = findViewById(R.id.btnNavApplyLeave);
        android.view.View btnNavActivity = findViewById(R.id.btnNavActivity);
        android.view.View btnNavMessages = findViewById(R.id.btnNavMessages);
        
        if (btnNavHome != null) {
            btnNavHome.setOnClickListener(v -> {
                // Already on home, do nothing or refresh
                loadAppointments();
            });
        }
        
        if (btnNavApplyLeave != null) {
            btnNavApplyLeave.setOnClickListener(v -> {
                Intent intent = new Intent(this, ApplyLeaveActivity.class);
                startActivity(intent);
            });
        }
        
        if (btnNavActivity != null) {
            btnNavActivity.setOnClickListener(v -> {
                Intent intent = new Intent(this, DoctorActivityActivity.class);
                startActivity(intent);
            });
        }

        if (btnNavMessages != null) {
            btnNavMessages.setOnClickListener(v -> {
                Intent intent = new Intent(this, DoctorMessagesActivity.class);
                startActivity(intent);
            });
        }
        
        // Check for unread messages and update badge on Messages button
        checkUnreadMessages();
        
        // Load doctor profile data
        loadDoctorProfile();
        
        // Load all-time approved count
        loadAllTimeApprovedCount();
        // Load doctor's availability (days + today status / leave)
        loadDoctorAvailability();

        // Setup RecyclerView with adapter
        if (recyclerViewAppointments != null) {
            adapter = new DoctorAppointmentsAdapter();
            recyclerViewAppointments.setLayoutManager(new LinearLayoutManager(this));
            recyclerViewAppointments.setAdapter(adapter);
            
            // Appointment click listener
            // - In REQUESTS tab: click to approve/cancel pending requests.
            // - In SCHEDULE tab: click to mark visit as completed / not visited (and manage prescription).
            adapter.setOnAppointmentClickListener(appointment -> {
                // Get status in uppercase (default to "PENDING" if null)
                String status = appointment.status != null ? appointment.status.toUpperCase() : "PENDING";

                // In Appointment Requests tab: only handle PENDING appointments
                if ("REQUESTS".equals(currentTab)) {
                    if ("PENDING".equals(status) && !appointment.prescriptionOnly) {
                        // Normal visit request: approve / cancel with time selection
                        showPendingAppointmentDialog(appointment);
                    }
                    return;
                } else if ("PRESCRIPTIONS".equals(currentTab)) {
                    if ("PENDING".equals(status) && appointment.prescriptionOnly) {
                        // Prescription-only request: make prescription or cancel
                        showPrescriptionOnlyRequestOptions(appointment);
                    }
                    return;
                }

                // SCHEDULE tab: show visit status options (Completed / Not Visit)
                showUpcomingVisitOptions(appointment);
            });

            // Delete click listener - only in Full Schedule tab
            adapter.setOnDeleteClickListener(appointment -> {
                if ("SCHEDULE".equals(currentTab)) {
                    showDeleteConfirmation(appointment);
                }
            });
        }

        // Tab click listeners
        if (tvTabRequests != null) {
            tvTabRequests.setOnClickListener(v -> switchTab("REQUESTS"));
        }
        if (tvTabPrescriptionRequests != null) {
            tvTabPrescriptionRequests.setOnClickListener(v -> switchTab("PRESCRIPTIONS"));
        }
        if (tvTabSchedule != null) {
            tvTabSchedule.setOnClickListener(v -> switchTab("SCHEDULE"));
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

        // Initialize tab UI (default to REQUESTS)
        updateTabUI();

        // Set delete button visibility based on initial tab
        if (adapter != null) {
            adapter.setShowDeleteButton("SCHEDULE".equals(currentTab));
        }

        // Load appointments
        loadAppointments();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Reload profile data when returning from EditProfileActivity
        if (currentUser != null) {
            loadDoctorProfile();
        }
        // Refresh badge when returning to this activity
        checkUnreadMessages();
    }

    /**
     * Loads doctor name and profile photo from Firestore.
     * When admin is viewing a specific doctor's dashboard (adminViewDoctorId),
     * we show that doctor's name/photo instead of the admin account.
     */
    private void loadDoctorProfile() {
        // Decide which user document to load: the doctor being viewed
        String profileUserId = currentDoctorId != null ? currentDoctorId
                : (currentUser != null ? currentUser.getUid() : null);
        if (profileUserId == null) {
            return;
        }

        TextView tvDoctorName = findViewById(R.id.tvDoctorName);
        db.collection("users").document(profileUserId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot != null && documentSnapshot.exists()) {
                        String doctorName = documentSnapshot.getString("name");
                        if (doctorName == null || doctorName.isEmpty()) {
                            doctorName = documentSnapshot.getString("email");
                        }
                        // Format doctor name with verified badge
                        if (tvDoctorName != null) {
                            // Ensure doctor name has Dr. prefix if not already present
                            String formattedDoctorNameStr = doctorName;
                            if (!formattedDoctorNameStr.startsWith("Dr.") && !formattedDoctorNameStr.startsWith("Dr ")) {
                                // Remove Mr./Mrs. prefix if present
                                if (formattedDoctorNameStr.startsWith("Mr. ")) {
                                    formattedDoctorNameStr = formattedDoctorNameStr.substring(4);
                                } else if (formattedDoctorNameStr.startsWith("Mrs. ")) {
                                    formattedDoctorNameStr = formattedDoctorNameStr.substring(5);
                                }
                                formattedDoctorNameStr = "Dr. " + formattedDoctorNameStr;
                            }
                            SpannableString formattedName = DoctorNameFormatter.formatDoctorNameWithBadge(DoctorDashboardActivity.this, formattedDoctorNameStr);
                            tvDoctorName.setText(formattedName);
                        }
                        
                        // Load Cloudinary profile image URL from Firestore
                        String profileImageUrl = documentSnapshot.getString("profileImageUrl");
                        if (!TextUtils.isEmpty(profileImageUrl) && ivProfilePhoto != null) {
                            // Load image from Cloudinary URL using Glide
                            Glide.with(DoctorDashboardActivity.this)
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
                    } else {
                        // Fallback if document doesn't exist
                        if (tvDoctorName != null) {
                            String fallbackName = "Dr. " + (documentSnapshot != null
                                    ? documentSnapshot.getString("email")
                                    : (currentUser != null ? currentUser.getEmail() : "Doctor"));
                            SpannableString formattedName = DoctorNameFormatter.formatDoctorNameWithBadge(DoctorDashboardActivity.this, fallbackName);
                            tvDoctorName.setText(formattedName);
                        }
                        if (ivProfilePhoto != null) {
                            ivProfilePhoto.setImageResource(R.mipmap.ic_launcher_round);
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    // Fallback on error
                        if (tvDoctorName != null) {
                            String email = currentUser != null ? currentUser.getEmail() : "Doctor";
                            String fallbackName = "Dr. " + email;
                            SpannableString formattedName = DoctorNameFormatter.formatDoctorNameWithBadge(DoctorDashboardActivity.this, fallbackName);
                            tvDoctorName.setText(formattedName);
                        }
                        if (ivProfilePhoto != null) {
                            ivProfilePhoto.setImageResource(R.mipmap.ic_launcher_round);
                        }
                });
    }

    private void switchTab(String tab) {
        currentTab = tab;
        updateTabUI();
        
        // Show delete button only in Full Schedule tab
        if (adapter != null) {
            adapter.setShowDeleteButton("SCHEDULE".equals(currentTab));
        }
        
        // Reload appointments for the new tab
        loadAppointments();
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

    private void updateTabUI() {
        if (tvTabRequests == null || tvTabPrescriptionRequests == null || tvTabSchedule == null || viewTabIndicator == null) {
            return;
        }

        if ("REQUESTS".equals(currentTab)) {
            tvTabRequests.setTextColor(getResources().getColor(R.color.ml_orange_600, getTheme()));
            tvTabRequests.setTypeface(null, android.graphics.Typeface.BOLD);
            tvTabPrescriptionRequests.setTextColor(getResources().getColor(R.color.ml_text_secondary, getTheme()));
            tvTabPrescriptionRequests.setTypeface(null, android.graphics.Typeface.NORMAL);
            tvTabSchedule.setTextColor(getResources().getColor(R.color.ml_text_secondary, getTheme()));
            tvTabSchedule.setTypeface(null, android.graphics.Typeface.NORMAL);
        } else if ("PRESCRIPTIONS".equals(currentTab)) {
            tvTabPrescriptionRequests.setTextColor(getResources().getColor(R.color.ml_orange_600, getTheme()));
            tvTabPrescriptionRequests.setTypeface(null, android.graphics.Typeface.BOLD);
            tvTabRequests.setTextColor(getResources().getColor(R.color.ml_text_secondary, getTheme()));
            tvTabRequests.setTypeface(null, android.graphics.Typeface.NORMAL);
            tvTabSchedule.setTextColor(getResources().getColor(R.color.ml_text_secondary, getTheme()));
            tvTabSchedule.setTypeface(null, android.graphics.Typeface.NORMAL);
        } else {
            tvTabSchedule.setTextColor(getResources().getColor(R.color.ml_orange_600, getTheme()));
            tvTabSchedule.setTypeface(null, android.graphics.Typeface.BOLD);
            tvTabRequests.setTextColor(getResources().getColor(R.color.ml_text_secondary, getTheme()));
            tvTabRequests.setTypeface(null, android.graphics.Typeface.NORMAL);
            tvTabPrescriptionRequests.setTextColor(getResources().getColor(R.color.ml_text_secondary, getTheme()));
            tvTabPrescriptionRequests.setTypeface(null, android.graphics.Typeface.NORMAL);
        }
    }

    private void loadAppointments() {
        if (currentDoctorId == null) {
            Log.e(TAG, "Doctor ID is null");
            return;
        }

        // Load all appointments and filter in memory for counts to avoid index requirements
        db.collection("appointments")
                .addSnapshotListener((allSnapshot, allError) -> {
                    if (allError != null) {
                        Log.e(TAG, "Error loading all appointments for counts", allError);
                        // Don't clear counts on error, just log it
                    } else {
                        int pendingCount = 0;
                        int approvedThisWeekCount = 0;
                        int totalPending = 0;
                        int totalApprovedThisWeek = 0;
                        int completedTodayCount = 0;
                        int totalTodayAppointments = 0;

                        // Calculate this week (Monday to Sunday)
                        java.util.Calendar cal = java.util.Calendar.getInstance();
                        cal.set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.MONDAY);
                        cal.set(java.util.Calendar.HOUR_OF_DAY, 0);
                        cal.set(java.util.Calendar.MINUTE, 0);
                        cal.set(java.util.Calendar.SECOND, 0);
                        cal.set(java.util.Calendar.MILLISECOND, 0);
                        long weekStart = cal.getTimeInMillis();
                        
                        // End of week (Sunday 23:59:59)
                        cal.add(java.util.Calendar.DAY_OF_WEEK, 6);
                        cal.set(java.util.Calendar.HOUR_OF_DAY, 23);
                        cal.set(java.util.Calendar.MINUTE, 59);
                        cal.set(java.util.Calendar.SECOND, 59);
                        long weekEnd = cal.getTimeInMillis();

                        // Calculate today's range
                        java.util.Calendar today = java.util.Calendar.getInstance();
                        today.set(java.util.Calendar.HOUR_OF_DAY, 0);
                        today.set(java.util.Calendar.MINUTE, 0);
                        today.set(java.util.Calendar.SECOND, 0);
                        today.set(java.util.Calendar.MILLISECOND, 0);
                        long todayStart = today.getTimeInMillis();
                        today.set(java.util.Calendar.HOUR_OF_DAY, 23);
                        today.set(java.util.Calendar.MINUTE, 59);
                        today.set(java.util.Calendar.SECOND, 59);
                        long todayEnd = today.getTimeInMillis();

                        if (allSnapshot != null && !allSnapshot.isEmpty()) {
                            for (QueryDocumentSnapshot doc : allSnapshot) {
                                Map<String, Object> data = doc.getData();

                                // Only consider appointments for this doctor
                                Object doctorIdObj = data.get("doctorId");
                                if (doctorIdObj == null || !currentDoctorId.equals(doctorIdObj.toString())) {
                                    continue;
                                }
                                String status = (String) data.get("status");
                                if (status != null) {
                                    status = status.toUpperCase();
                                    
                                    if ("PENDING".equals(status)) {
                                        pendingCount++;
                                        totalPending++;
                                    } else if ("APPROVED".equals(status) || "COMPLETED".equals(status)) {
                                        // Count COMPLETED appointments this week (Monday to Sunday)
                                        Object approvedAtObj = data.get("approvedAt");
                                        long approvedAt = 0;
                                        if (approvedAtObj instanceof Number) {
                                            approvedAt = ((Number) approvedAtObj).longValue();
                                        } else {
                                            // Fallback to createdAt if approvedAt doesn't exist
                                            Object createdAtObj = data.get("createdAt");
                                            if (createdAtObj instanceof Number) {
                                                approvedAt = ((Number) createdAtObj).longValue();
                                            }
                                        }
                                        // For weekly stats, only count COMPLETED visits
                                        if ("COMPLETED".equals(status)) {
                                            if (approvedAt >= weekStart && approvedAt <= weekEnd) {
                                                approvedThisWeekCount++;
                                            }
                                            totalApprovedThisWeek++;
                                        }

                                        // Count appointments scheduled for today
                                        Object scheduledObj = data.get("scheduledTime");
                                        long scheduledTime = 0;
                                        if (scheduledObj instanceof Number) {
                                            scheduledTime = ((Number) scheduledObj).longValue();
                                        }
                                        if (scheduledTime >= todayStart && scheduledTime <= todayEnd) {
                                            totalTodayAppointments++;
                                            if ("COMPLETED".equals(status)) {
                                                completedTodayCount++;
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        updateCounts(pendingCount, totalPending,
                                approvedThisWeekCount, totalApprovedThisWeek,
                                completedTodayCount, totalTodayAppointments);
                    }
                });

        // Listen to all appointments and filter in memory to avoid any index requirement.
        Query query = db.collection("appointments");

        query.addSnapshotListener((snapshot, error) -> {
            if (error != null) {
                Log.e(TAG, "Error loading appointments", error);
                String errorMsg = error.getMessage();

                // Avoid spamming the user with PERMISSION_DENIED messages.
                // This can happen if the logged in user is not a doctor or Firestore rules
                // intentionally block access. In that case, we just log and silently ignore.
                if (errorMsg != null && errorMsg.contains("PERMISSION_DENIED")) {
                    // No toast, just return.
                    return;
                }

                // For other unexpected errors, show a single short toast.
                Toast.makeText(this, "Error loading appointments: " + errorMsg, Toast.LENGTH_SHORT).show();
                return;
            }

            // Success - update the list
            appointmentList.clear();

            if (snapshot != null && !snapshot.isEmpty()) {
                for (QueryDocumentSnapshot doc : snapshot) {
                    Map<String, Object> data = doc.getData();

                    // Only show appointments for this doctor
                    Object doctorIdObj = data.get("doctorId");
                    if (doctorIdObj == null || !currentDoctorId.equals(doctorIdObj.toString())) {
                        continue;
                    }

                    AppointmentModel appointment = AppointmentModel.fromMap(data, doc.getId());

                    // Filter by status in memory based on current tab
                    String status = appointment.status != null ? appointment.status.toUpperCase() : "PENDING";
                    if ("REQUESTS".equals(currentTab)) {
                        // Show only visit requests (not prescription-only), pending, and not hidden
                        if (!appointment.prescriptionOnly
                                && "PENDING".equals(status)
                                && !appointment.deletedFromPatientDashboard) {
                            appointmentList.add(appointment);
                        }
                    } else if ("PRESCRIPTIONS".equals(currentTab)) {
                        // Show only prescription-only requests, pending, and not hidden
                        if (appointment.prescriptionOnly
                                && "PENDING".equals(status)
                                && !appointment.deletedFromPatientDashboard) {
                            appointmentList.add(appointment);
                        }
                    } else {
                        // SCHEDULE tab - show all approved/confirmed visits with a scheduled time
                        if (("APPROVED".equals(status) || "CONFIRMED".equals(status))
                                && appointment.scheduledTime != null) {
                            appointmentList.add(appointment);
                        }
                    }
                }
            }

            // Sort appointments:
            // - REQUESTS tab: newest first by createdAt
            // - SCHEDULE tab: earliest upcoming visit first by scheduledTime
            if ("SCHEDULE".equals(currentTab)) {
                appointmentList.sort((a1, a2) -> {
                    long time1 = a1.scheduledTime != null ? a1.scheduledTime : a1.createdAt;
                    long time2 = a2.scheduledTime != null ? a2.scheduledTime : a2.createdAt;
                    return Long.compare(time1, time2); // Ascending order (earliest first)
                });
            } else {
                appointmentList.sort((a1, a2) -> Long.compare(a2.createdAt, a1.createdAt)); // Newest first
            }

            // Update adapter with new data
            if (adapter != null) {
                adapter.submitList(new ArrayList<>(appointmentList));
            }
        });
    }

    private void updateCounts(int pending, int totalPending,
                              int approvedThisWeek, int totalApprovedThisWeek,
                              int completedToday, int totalToday) {
        // Pending: base target 15, special display rules
        int dynamicTotalPending = 15;
        int dynamicTotalApprovedThisWeek = calculateNextMultipleOf15(approvedThisWeek);

        // For today's appointments, show real total count (not multiple of 15)
        int dynamicTotalToday = totalToday <= 0 ? 0 : totalToday;
        
        // Update pending count and progress
        if (tvPendingCount != null) {
            if (pending <= dynamicTotalPending) {
                // Show only the number when under or equal to 15
                tvPendingCount.setText(String.valueOf(pending));
            } else {
                // After 15, show "X / 15"
                tvPendingCount.setText(pending + " / " + dynamicTotalPending);
            }
        }
        if (progressPending != null) {
            progressPending.setMax(dynamicTotalPending);
            int progressValue = pending;
            if (pending > dynamicTotalPending) {
                // After 15, restart bar from beginning (wrap around)
                progressValue = pending % dynamicTotalPending;
                if (progressValue == 0) {
                    progressValue = dynamicTotalPending;
                }
            }
            progressPending.setProgress(progressValue);
        }
        
        // Update "This Week" completed appointments (show only how many done)
        if (tvApprovedCount != null) {
            tvApprovedCount.setText(String.valueOf(approvedThisWeek));
        }
        if (progressApproved != null) {
            // Progress towards a dynamic weekly target, but label shows just the done count
            progressApproved.setMax(dynamicTotalApprovedThisWeek);
            progressApproved.setProgress(approvedThisWeek);
        }

        // Update today's appointments count and progress
        if (tvTodayUpcomingCount != null) {
            if (dynamicTotalToday == 0) {
                tvTodayUpcomingCount.setText("0 / 0");
            } else {
                tvTodayUpcomingCount.setText(completedToday + " / " + dynamicTotalToday);
            }
        }
        if (progressTodayUpcoming != null) {
            progressTodayUpcoming.setMax(dynamicTotalToday == 0 ? 1 : dynamicTotalToday);
            progressTodayUpcoming.setProgress(completedToday);
        }
        if (tvTodayUpcomingRemaining != null) {
            int remaining = Math.max(dynamicTotalToday - completedToday, 0);
            tvTodayUpcomingRemaining.setText("Left: " + remaining);
        }
        
        // Update week date display (Mon - Sun)
        if (tvApprovedDate != null) {
            java.util.Calendar cal = java.util.Calendar.getInstance();
            cal.set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.MONDAY);
            java.text.SimpleDateFormat dateFormat = new java.text.SimpleDateFormat("MMM dd", java.util.Locale.getDefault());
            String monday = dateFormat.format(cal.getTime());
            cal.add(java.util.Calendar.DAY_OF_WEEK, 6);
            String sunday = dateFormat.format(cal.getTime());
            tvApprovedDate.setText(monday + " - " + sunday);
        }
    }
    
    /**
     * Loads all-time approved count from Firestore
     */
    private void loadAllTimeApprovedCount() {
        db.collection("users").document(currentDoctorId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot != null && documentSnapshot.exists()) {
                        Object countObj = documentSnapshot.get("allTimeApprovedCount");
                        if (countObj instanceof Number) {
                            allTimeApprovedCount = ((Number) countObj).longValue();
                        } else {
                            allTimeApprovedCount = 0;
                        }
                        updateAllTimeDisplay();
                    } else {
                        allTimeApprovedCount = 0;
                        updateAllTimeDisplay();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading all-time approved count", e);
                    allTimeApprovedCount = 0;
                    updateAllTimeDisplay();
                });
    }

    /**
     * Loads doctor's availability (days) from Firestore and updates the card,
     * including today's status and leave override.
     */
    private void loadDoctorAvailability() {
        if (currentDoctorId == null) return;

        db.collection("users").document(currentDoctorId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    java.util.List<String> availabilityDays = null;
                    java.util.Map<String, String> availabilitySchedule = null;
                    if (documentSnapshot != null && documentSnapshot.exists()) {
                        Object daysObj = documentSnapshot.get("availabilityDays");
                        if (daysObj instanceof java.util.List) {
                            //noinspection unchecked
                            availabilityDays = (java.util.List<String>) daysObj;
                        }
                        Object scheduleObj = documentSnapshot.get("availabilitySchedule");
                        if (scheduleObj instanceof java.util.Map) {
                            //noinspection unchecked
                            availabilitySchedule = (java.util.Map<String, String>) scheduleObj;
                        }
                    }

                    updateAvailabilityCard(availabilityDays, availabilitySchedule);
                    // After base availability, check today's leave
                    loadTodayLeaveStatus(availabilityDays, availabilitySchedule);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading doctor availability", e);
                    updateAvailabilityCard(null, null);
                    loadTodayLeaveStatus(null, null);
                });
    }

    /**
     * Updates availability summary and today's status based on days list
     * and optional per-day schedule map. If schedule is missing, falls back to
     * default hours used in appointment approval:
     *  - Sunday: 11:00 AM - 5:00 PM
     *  - Mon–Sat: 9:00 AM - 5:30 PM
     */
    private void updateAvailabilityCard(java.util.List<String> availabilityDays,
                                        java.util.Map<String, String> availabilitySchedule) {
        if (tvAvailabilitySummary == null || tvAvailabilityToday == null) return;

        if (availabilityDays == null || availabilityDays.isEmpty()) {
            tvAvailabilitySummary.setText("No availability set. Please contact admin.");
            tvAvailabilityToday.setText("Today: -");
            return;
        }

        java.util.Set<String> daysSet = new java.util.HashSet<>(availabilityDays);
        StringBuilder summary = new StringBuilder();

        // Build summary text. If we have explicit schedule, show each day with its time.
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
            // Fallback: default hours grouped
            if (daysSet.contains("MONDAY") || daysSet.contains("TUESDAY") || daysSet.contains("WEDNESDAY")
                    || daysSet.contains("THURSDAY") || daysSet.contains("FRIDAY") || daysSet.contains("SATURDAY")) {
                summary.append("Mon–Sat: 9:00 AM - 5:30 PM");
            }
            if (daysSet.contains("SUNDAY")) {
                if (summary.length() > 0) summary.append("\n");
                summary.append("Sun: 11:00 AM - 5:00 PM");
            }
        }

        // Off days info (optional)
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

        // Today's base status (before leave override)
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
            tvAvailabilityToday.setText("Today (" + todayLabel + "): Day off");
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
     * Checks if there is an approved leave for today and, if yes,
     * overrides today's availability text to show "On Leave".
     */
    private void loadTodayLeaveStatus(java.util.List<String> availabilityDays,
                                      java.util.Map<String, String> availabilitySchedule) {
        if (tvAvailabilityToday == null || currentDoctorId == null) return;

        // Compute today's start/end
        java.util.Calendar today = java.util.Calendar.getInstance();
        today.set(java.util.Calendar.HOUR_OF_DAY, 0);
        today.set(java.util.Calendar.MINUTE, 0);
        today.set(java.util.Calendar.SECOND, 0);
        today.set(java.util.Calendar.MILLISECOND, 0);
        long todayStart = today.getTimeInMillis();
        today.set(java.util.Calendar.HOUR_OF_DAY, 23);
        today.set(java.util.Calendar.MINUTE, 59);
        today.set(java.util.Calendar.SECOND, 59);
        long todayEnd = today.getTimeInMillis();

        db.collection("leaves")
                .whereEqualTo("doctorId", currentDoctorId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    boolean hasApprovedLeaveToday = false;
                    if (snapshot != null && !snapshot.isEmpty()) {
                        for (com.google.firebase.firestore.QueryDocumentSnapshot doc : snapshot) {
                            String status = doc.getString("status");
                            if (!"APPROVED".equals(status)) continue;
                            Object leaveDateObj = doc.get("leaveDate");
                            if (!(leaveDateObj instanceof Number)) continue;
                            long leaveDate = ((Number) leaveDateObj).longValue();
                            if (leaveDate >= todayStart && leaveDate <= todayEnd) {
                                hasApprovedLeaveToday = true;
                                break;
                            }
                        }
                    }

                    if (hasApprovedLeaveToday) {
                        tvAvailabilityToday.setText("Today: On Leave");
                        tvAvailabilityToday.setTextColor(getResources().getColor(R.color.ml_red_600, getTheme()));
                    } else {
                        // Keep whatever base text updateAvailabilityCard already set,
                        // but ensure color is the default accent
                        tvAvailabilityToday.setTextColor(getResources().getColor(R.color.ml_orange_600, getTheme()));
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error checking today's leave status", e);
                    // Do not override base text on error
                });
    }
    /**
     * Updates the all-time approved count display
     */
    private void updateAllTimeDisplay() {
        if (tvAllTimeApproved != null) {
            tvAllTimeApproved.setText(String.valueOf(allTimeApprovedCount));
        }
    }
    
    /**
     * Shows confirmation dialog before resetting all-time approved count
     */
    private void showResetConfirmation() {
        new AlertDialog.Builder(this)
                .setTitle("Reset All-Time Approved")
                .setMessage("Are you sure you want to reset the all-time approved count to 0? This action cannot be undone.")
                .setPositiveButton("Reset", (dialog, which) -> resetAllTimeApproved())
                .setNegativeButton("Cancel", null)
                .show();
    }
    
    /**
     * Resets all-time approved count to 0
     */
    private void resetAllTimeApproved() {
        allTimeApprovedCount = 0;
        db.collection("users").document(currentDoctorId)
                .update("allTimeApprovedCount", 0)
                .addOnSuccessListener(v -> {
                    updateAllTimeDisplay();
                    Toast.makeText(this, "All-time approved count reset to 0", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error resetting all-time approved count", e);
                    Toast.makeText(this, "Error resetting count: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    /**
     * When tapping an upcoming visit, let the doctor mark it as completed or not visited.
     * If completed, open the prescription screen to create/update medications.
     */
    private void showUpcomingVisitOptions(AppointmentModel appointment) {
        if (appointment == null) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        String patientName = appointment.patientName != null ? appointment.patientName : "Patient";
        builder.setTitle("Visit Status")
                .setMessage("Mark visit for " + patientName + " as completed or not visited?")
                .setPositiveButton("Completed", (dialog, which) -> {
                    // Open prescription screen in COMPLETED flow, but do NOT change status yet.
                    // The appointment should remain in Upcoming until the doctor either
                    // issues a prescription or taps "ALREADY DONE" on the create screen.
                    Long scheduled = appointment.scheduledTime != null ? appointment.scheduledTime : appointment.createdAt;
                    openPrescriptionForCompletedVisit(appointment, scheduled);
                })
                .setNegativeButton("Not Visit", (dialog, which) -> {
                    Long scheduled = appointment.scheduledTime != null ? appointment.scheduledTime : appointment.createdAt;
                    updateAppointmentStatus(appointment.id, "NOT_VISIT", scheduled);
                })
                .setNeutralButton("Cancel", null)
                .show();
    }

    /**
     * Opens the prescription screen for a visit that the doctor marked as "Completed"
     * from the Upcoming Visit tab, without immediately changing the appointment status.
     * The status will be updated to COMPLETED only after the doctor issues a prescription
     * or taps "ALREADY DONE" on the CreatePrescriptionActivity screen.
     */
    private void openPrescriptionForCompletedVisit(AppointmentModel appointment, Long scheduledTime) {
        if (appointment == null || appointment.id == null || appointment.id.isEmpty()) {
            Toast.makeText(this, "Error: Appointment ID is missing", Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(this, CreatePrescriptionActivity.class);
        intent.putExtra("appointmentId", appointment.id);
        intent.putExtra("patientId", appointment.patientId);
        intent.putExtra("patientName", appointment.patientName);
        intent.putExtra("reason", appointment.reasonForVisit != null ? appointment.reasonForVisit : appointment.reason);
        // Pass pharmacy information from appointment
        intent.putExtra("pharmacyId", appointment.pharmacyId);
        intent.putExtra("pharmacyName", appointment.pharmacyName);
        intent.putExtra("pharmacyAddress", appointment.pharmacyAddress);
        // Open in COMPLETED flow: no "No Need Prescription" option, but show "ALREADY DONE"
        intent.putExtra("allowNoNeed", false);
        intent.putExtra("isCompletedFlow", true);
        startActivity(intent);
    }

    /**
     * Opens the prescription screen for a prescription-only appointment request.
     * In this flow there is no visit scheduling – the doctor directly creates
     * medications for the patient using a single \"Make Prescription\" button.
     */
    private void openPrescriptionForPrescriptionOnlyRequest(AppointmentModel appointment) {
        if (appointment == null || appointment.id == null || appointment.id.isEmpty()) {
            Toast.makeText(this, "Error: Appointment ID is missing", Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(this, CreatePrescriptionActivity.class);
        intent.putExtra("appointmentId", appointment.id);
        intent.putExtra("patientId", appointment.patientId);
        intent.putExtra("patientName", appointment.patientName);
        intent.putExtra("reason", appointment.reasonForVisit != null ? appointment.reasonForVisit : appointment.reason);
        // Pass pharmacy information from appointment
        intent.putExtra("pharmacyId", appointment.pharmacyId);
        intent.putExtra("pharmacyName", appointment.pharmacyName);
        intent.putExtra("pharmacyAddress", appointment.pharmacyAddress);
        // Prescription-only flow: hide secondary button and just show \"Make Prescription\"
        intent.putExtra("allowNoNeed", false);
        intent.putExtra("isCompletedFlow", false);
        intent.putExtra("isPrescriptionOnlyFlow", true);
        startActivity(intent);
    }

    /**
     * Shows a simple dialog for prescription-only requests with two buttons:
     * - Make Prescription
     * - Cancel Prescription Request
     */
    private void showPrescriptionOnlyRequestOptions(AppointmentModel appointment) {
        if (appointment == null) return;

        String patientName = appointment.patientName != null ? appointment.patientName : "Patient";
        String reason = appointment.reasonForVisit != null ? appointment.reasonForVisit : appointment.reason;

        StringBuilder message = new StringBuilder();
        message.append("Patient: ").append(patientName).append("\n");
        if (reason != null && !reason.isEmpty()) {
            message.append("Reason: ").append(reason);
        }

        new AlertDialog.Builder(this)
                .setTitle("Prescription Request")
                .setMessage(message.toString())
                .setPositiveButton("Make Prescription", (dialog, which) ->
                        openPrescriptionForPrescriptionOnlyRequest(appointment))
                .setNegativeButton("Cancel Prescription Request", (dialog, which) ->
                        cancelPrescriptionOnlyRequest(appointment))
                .setNeutralButton("Close", null)
                .show();
    }

    /**
     * Cancels a prescription-only appointment request so that the patient can
     * see it as cancelled in their dashboard.
     */
    private void cancelPrescriptionOnlyRequest(AppointmentModel appointment) {
        if (appointment == null || appointment.id == null || appointment.id.isEmpty()) {
            Toast.makeText(this, "Error: Appointment ID is missing", Toast.LENGTH_SHORT).show();
            return;
        }

        java.util.Map<String, Object> updates = new java.util.HashMap<>();
        updates.put("status", "CANCELLED");
        updates.put("deletedByDoctor", true);
        updates.put("deletedAt", System.currentTimeMillis());
        updates.put("deletionMessage", "Doctor cancelled this prescription request");

        db.collection("appointments")
                .document(appointment.id)
                .update(updates)
                .addOnSuccessListener(aVoid ->
                        Toast.makeText(this, "Prescription request cancelled", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error cancelling prescription-only request", e);
                    Toast.makeText(this, "Failed to cancel request: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void showPendingAppointmentDialog(AppointmentModel appointment) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        
        // Build message with appointment details
        StringBuilder message = new StringBuilder();
        message.append("Patient: ").append(appointment.patientName).append("\n");
        message.append("Reason: ").append(appointment.reasonForVisit != null ? appointment.reasonForVisit : appointment.reason).append("\n");
        
        if (appointment.requestedDay != null && !appointment.requestedDay.isEmpty()) {
            message.append("Requested Day: ").append(appointment.requestedDay).append("\n");
        }
        
        if (appointment.requestedAvailability != null) {
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault());
            message.append("Preferred Time: ").append(sdf.format(new java.util.Date(appointment.requestedAvailability))).append("\n");
        }
        
        builder.setTitle("Appointment Request");
        builder.setMessage(message.toString());

        // If patient selected a preferred time, show only Approve + Cancel using that time
        if (appointment.requestedAvailability != null) {
            builder.setPositiveButton("Approve", (dialog, which) -> {
                // Approve using the time patient selected
                approveAppointmentWithTime(appointment, appointment.requestedAvailability);
            });
            builder.setNegativeButton("Cancel Appointment", (dialog, which) -> {
                // Cancel this request – slot will become Available again for other patients
                updateAppointmentStatus(appointment.id, "CANCELLED", null);
            });
        } else {
            // Fallback: no preferred time, keep the full flow with time picker
            builder.setPositiveButton("Set Time & Approve", (dialog, which) -> {
                showTimeSelectionDialog(appointment);
            });
            builder.setNegativeButton("Cancel Appointment", (dialog, which) -> {
                updateAppointmentStatus(appointment.id, "CANCELLED", null);
            });
        }

        builder.show();
    }
    
    private void showTimeSelectionDialog(AppointmentModel appointment) {
        // Show date picker first
        java.util.Calendar calendar = java.util.Calendar.getInstance();
        android.app.DatePickerDialog datePickerDialog = new android.app.DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    java.util.Calendar selectedDate = java.util.Calendar.getInstance();
                    selectedDate.set(year, month, dayOfMonth);
                    
                    // Check if it's Sunday
                    int dayOfWeek = selectedDate.get(java.util.Calendar.DAY_OF_WEEK);
                    boolean isSunday = (dayOfWeek == java.util.Calendar.SUNDAY);
                    
                    // Show time picker with working hours constraints
                    showTimePickerWithConstraints(selectedDate, isSunday, appointment);
                },
                calendar.get(java.util.Calendar.YEAR),
                calendar.get(java.util.Calendar.MONTH),
                calendar.get(java.util.Calendar.DAY_OF_MONTH)
        );
        datePickerDialog.getDatePicker().setMinDate(calendar.getTimeInMillis());
        datePickerDialog.show();
    }
    
    private void showTimePickerWithConstraints(java.util.Calendar selectedDate, boolean isSunday, AppointmentModel appointment) {
        int minHour, minMinute, maxHour, maxMinute;
        
        if (isSunday) {
            // Sunday: 11:00 AM to 5:00 PM
            minHour = 11;
            minMinute = 0;
            maxHour = 17; // 5:00 PM
            maxMinute = 0;
        } else {
            // Monday-Saturday: 9:00 AM to 5:30 PM
            minHour = 9;
            minMinute = 0;
            maxHour = 17; // 5:00 PM
            maxMinute = 30;
        }
        
        // Set initial time to minimum
        selectedDate.set(java.util.Calendar.HOUR_OF_DAY, minHour);
        selectedDate.set(java.util.Calendar.MINUTE, minMinute);
        
        android.app.TimePickerDialog timePickerDialog = new android.app.TimePickerDialog(
                this,
                (view, hourOfDay, minute) -> {
                    // Validate time is within working hours
                    boolean isValid = false;
                    if (isSunday) {
                        isValid = (hourOfDay > 11 || (hourOfDay == 11 && minute >= 0)) && 
                                 (hourOfDay < 17 || (hourOfDay == 17 && minute == 0));
                    } else {
                        isValid = (hourOfDay > 9 || (hourOfDay == 9 && minute >= 0)) && 
                                 (hourOfDay < 17 || (hourOfDay == 17 && minute <= 30));
                    }
                    
                    if (!isValid) {
                        String hours = isSunday ? "11:00 AM - 5:00 PM" : "9:00 AM - 5:30 PM";
                        Toast.makeText(this, "Please select time within working hours: " + hours, Toast.LENGTH_LONG).show();
                        return;
                    }
                    
                    selectedDate.set(java.util.Calendar.HOUR_OF_DAY, hourOfDay);
                    selectedDate.set(java.util.Calendar.MINUTE, minute);
                    selectedDate.set(java.util.Calendar.SECOND, 0);
                    selectedDate.set(java.util.Calendar.MILLISECOND, 0);
                    
                    long scheduledTime = selectedDate.getTimeInMillis();
                    approveAppointmentWithTime(appointment, scheduledTime);
                },
                minHour,
                minMinute,
                false // 12-hour format
        );
        
        timePickerDialog.show();
    }
    
    private void approveAppointmentWithTime(AppointmentModel appointment, Long scheduledTime) {
        if (scheduledTime == null) {
            // Use requested time if available, otherwise use current time + 1 day
            if (appointment.requestedAvailability != null) {
                scheduledTime = appointment.requestedAvailability;
            } else {
                java.util.Calendar cal = java.util.Calendar.getInstance();
                cal.add(java.util.Calendar.DAY_OF_MONTH, 1);
                cal.set(java.util.Calendar.HOUR_OF_DAY, 9);
                cal.set(java.util.Calendar.MINUTE, 0);
                scheduledTime = cal.getTimeInMillis();
            }
        }
        
        updateAppointmentStatusAndOpenPrescription(appointment, "APPROVED", scheduledTime);
    }

    private void updateAppointmentStatus(String appointmentId, String newStatus, Long scheduledTime) {
        if (appointmentId == null || appointmentId.isEmpty()) {
            Toast.makeText(this, "Error: Appointment ID is missing", Toast.LENGTH_SHORT).show();
            return;
        }

        java.util.Map<String, Object> updates = new java.util.HashMap<>();
        updates.put("status", newStatus);
        if (scheduledTime != null) {
            updates.put("scheduledTime", scheduledTime);
            updates.put("approvedAt", System.currentTimeMillis());
        }

        db.collection("appointments")
                .document(appointmentId)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    String message = "Appointment " + newStatus.toLowerCase() + " successfully";
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error updating appointment status", e);
                    Toast.makeText(this, "Failed to update appointment: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    /**
     * Approves an appointment and then opens the prescription screen so the doctor
     * can add medications or choose "No Need Prescription".
     */
    private void updateAppointmentStatusAndOpenPrescription(AppointmentModel appointment, String newStatus, Long scheduledTime) {
        if (appointment == null || appointment.id == null || appointment.id.isEmpty()) {
            Toast.makeText(this, "Error: Appointment ID is missing", Toast.LENGTH_SHORT).show();
            return;
        }

        java.util.Map<String, Object> updates = new java.util.HashMap<>();
        updates.put("status", newStatus);
        if (scheduledTime != null) {
            updates.put("scheduledTime", scheduledTime);
            updates.put("approvedAt", System.currentTimeMillis());
        }

        db.collection("appointments")
                .document(appointment.id)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    String message = "Appointment " + newStatus.toLowerCase() + " successfully";
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();

                    // Open prescription creation screen
                    Intent intent = new Intent(this, CreatePrescriptionActivity.class);
                    intent.putExtra("appointmentId", appointment.id);
                    intent.putExtra("patientId", appointment.patientId);
                    intent.putExtra("patientName", appointment.patientName);
                    intent.putExtra("reason", appointment.reasonForVisit != null ? appointment.reasonForVisit : appointment.reason);
                    // Pass pharmacy information from appointment
                    intent.putExtra("pharmacyId", appointment.pharmacyId);
                    intent.putExtra("pharmacyName", appointment.pharmacyName);
                    intent.putExtra("pharmacyAddress", appointment.pharmacyAddress);
                    // Control secondary button visibility/label in CreatePrescriptionActivity
                    boolean fromApprovedFlow = "APPROVED".equalsIgnoreCase(newStatus);
                    boolean fromCompletedFlow = "COMPLETED".equalsIgnoreCase(newStatus);
                    intent.putExtra("allowNoNeed", fromApprovedFlow);
                    intent.putExtra("isCompletedFlow", fromCompletedFlow);
                    startActivity(intent);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error updating appointment status", e);
                    Toast.makeText(this, "Failed to update appointment: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void showDeleteConfirmation(AppointmentModel appointment) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Delete Appointment");
        builder.setMessage("Are you sure you want to delete this appointment?\n\nPatient: " + 
                (appointment.patientName != null ? appointment.patientName : "Unknown") + 
                "\nReason: " + (appointment.reason != null ? appointment.reason : "Not specified") +
                "\nDate: " + new java.text.SimpleDateFormat("MMM dd, yyyy • hh:mm a", java.util.Locale.getDefault())
                        .format(new java.util.Date(appointment.scheduledTime != null ? appointment.scheduledTime : appointment.createdAt)));
        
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

        // Check if appointment time has passed - only allow deletion before visit time
        long currentTime = System.currentTimeMillis();
        long appointmentTime = appointment.scheduledTime != null ? appointment.scheduledTime : appointment.createdAt;
        
        if (appointmentTime <= currentTime) {
            Toast.makeText(this, "Cannot delete past appointments", Toast.LENGTH_SHORT).show();
            return;
        }

        // Instead of deleting, mark as deleted by doctor with message
        // Patient will see "Doctor deleted this Visit" message
        java.util.Map<String, Object> updates = new java.util.HashMap<>();
        updates.put("deletedByDoctor", true);
        updates.put("deletedAt", System.currentTimeMillis());
        updates.put("deletionMessage", "Doctor deleted this Visit");
        // Keep status as APPROVED so patient can still see it with the message

        db.collection("appointments")
                .document(appointment.id)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Appointment marked as deleted. Patient will see a notification.", Toast.LENGTH_SHORT).show();
                    // The list will automatically refresh via the snapshot listener
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error deleting appointment", e);
                    Toast.makeText(this, "Failed to delete appointment: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
    
    private void checkUnreadMessages() {
        if (currentDoctorId == null) return;
        
        // Check for unread leave messages from admin and show badge on Messages nav button
        db.collection("leaveMessages")
                .whereEqualTo("doctorId", currentDoctorId)
                .whereEqualTo("read", false)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    int unreadCount = queryDocumentSnapshots != null ? queryDocumentSnapshots.size() : 0;
                    android.widget.TextView tvMessageBadge = findViewById(R.id.tvMessageBadge);
                    if (tvMessageBadge != null) {
                        if (unreadCount > 0) {
                            tvMessageBadge.setVisibility(View.VISIBLE);
                            tvMessageBadge.setText(String.valueOf(unreadCount));
                        } else {
                            tvMessageBadge.setVisibility(View.GONE);
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error checking unread messages", e);
                });
    }
}
