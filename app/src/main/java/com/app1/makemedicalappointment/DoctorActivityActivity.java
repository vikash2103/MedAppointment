package com.app1.makemedicalappointment;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.adapter.DoctorAppointmentsAdapter;
import com.app1.makemedicalappointment.model.AppointmentModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DoctorActivityActivity extends AppCompatActivity {

    private static final String TAG = "DoctorActivity";
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private FirebaseUser currentUser;
    
    private RecyclerView recyclerViewActivity;
    private DoctorAppointmentsAdapter adapter;
    private final List<AppointmentModel> activityList = new ArrayList<>();
    
    private TextView tvTabAll, tvTabLeave;
    private View viewTabIndicator;
    private LinearLayout layoutEmptyState, layoutTabsContainer;
    
    private String currentTab = "ALL"; // "ALL" or "LEAVE"
    private String currentDoctorId;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_doctor_activity);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        currentUser = auth.getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        currentDoctorId = currentUser.getUid();

        // Initialize views
        recyclerViewActivity = findViewById(R.id.rvActivity);
        tvTabAll = findViewById(R.id.tvTabAll);
        tvTabLeave = findViewById(R.id.tvTabLeave);
        viewTabIndicator = findViewById(R.id.viewTabIndicator);
        layoutEmptyState = findViewById(R.id.layoutEmptyState);
        layoutTabsContainer = findViewById(R.id.layoutTabsContainer);
        
        // CRITICAL: Ensure tabs container is ALWAYS visible at the TOP
        // DO NOT use bringToFront() as it can move views in LinearLayout
        if (layoutTabsContainer != null) {
            layoutTabsContainer.setVisibility(View.VISIBLE);
            // Make sure individual tabs are visible
            if (tvTabAll != null) {
                tvTabAll.setVisibility(View.VISIBLE);
                tvTabAll.setAlpha(1.0f);
            }
            if (tvTabLeave != null) {
                tvTabLeave.setVisibility(View.VISIBLE);
                tvTabLeave.setAlpha(1.0f);
            }
            if (viewTabIndicator != null) {
                viewTabIndicator.setVisibility(View.VISIBLE);
            }
        }
        
        // Force layout to ensure tabs show at top
        if (layoutTabsContainer != null) {
            layoutTabsContainer.post(() -> {
                if (layoutTabsContainer != null) {
                    layoutTabsContainer.setVisibility(View.VISIBLE);
                    // DO NOT use bringToFront() - keep tabs in their layout position
                    if (tvTabAll != null) {
                        tvTabAll.setVisibility(View.VISIBLE);
                        tvTabAll.setAlpha(1.0f);
                    }
                    if (tvTabLeave != null) {
                        tvTabLeave.setVisibility(View.VISIBLE);
                        tvTabLeave.setAlpha(1.0f);
                    }
                    layoutTabsContainer.invalidate();
                    layoutTabsContainer.requestLayout();
                }
            });
        }
        
        // Hide the delete selected button - not using multi-select
        Button btnDeleteSelected = findViewById(R.id.btnDeleteSelected);
        if (btnDeleteSelected != null) {
            btnDeleteSelected.setVisibility(View.GONE);
        }
        
        ImageButton btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        // Setup RecyclerView
        if (recyclerViewActivity != null) {
            adapter = new DoctorAppointmentsAdapter();
            adapter.setShowDeleteButton(true); // Always show delete button
            adapter.setMultiSelectMode(false); // Disable multi-select mode completely
            adapter.setOnDeleteClickListener(appointment -> {
                showDeleteConfirmation(appointment);
            });
            recyclerViewActivity.setLayoutManager(new LinearLayoutManager(this));
            recyclerViewActivity.setAdapter(adapter);
        }

        // Tab listeners
        if (tvTabAll != null) {
            tvTabAll.setOnClickListener(v -> switchTab("ALL"));
        }
        if (tvTabLeave != null) {
            tvTabLeave.setOnClickListener(v -> switchTab("LEAVE"));
        }

        // Initialize tab UI
        updateTabUI();
        
        // Bottom navigation (4 buttons)
        android.view.View btnNavHome = findViewById(R.id.btnNavHome);
        android.view.View btnNavApplyLeave = findViewById(R.id.btnNavApplyLeave);
        android.view.View btnNavActivity = findViewById(R.id.btnNavActivity);
        android.view.View btnNavMessages = findViewById(R.id.btnNavMessages);
        
        if (btnNavHome != null) {
            btnNavHome.setOnClickListener(v -> {
                Intent intent = new Intent(this, DoctorDashboardActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                finish();
            });
        }
        
        if (btnNavApplyLeave != null) {
            btnNavApplyLeave.setOnClickListener(v -> {
                Intent intent = new Intent(this, ApplyLeaveActivity.class);
                startActivity(intent);
            });
        }
        
        if (btnNavActivity != null) {
            // Already on Activity page, do nothing
            btnNavActivity.setOnClickListener(v -> {});
        }

        if (btnNavMessages != null) {
            btnNavMessages.setOnClickListener(v -> {
                Intent intent = new Intent(this, DoctorMessagesActivity.class);
                startActivity(intent);
                finish();
            });
        }
    }

    private void switchTab(String tab) {
        currentTab = tab;
        // Ensure tabs are always visible
        if (layoutTabsContainer != null) {
            layoutTabsContainer.setVisibility(View.VISIBLE);
        }
        updateTabUI();
        loadActivity();
    }

    private void updateTabUI() {
        // Ensure tabs container is visible first (but keep it in its layout position)
        if (layoutTabsContainer != null) {
            layoutTabsContainer.setVisibility(View.VISIBLE);
            // DO NOT use bringToFront() - it can move tabs to wrong position
        }
        
        if (tvTabAll == null || tvTabLeave == null || viewTabIndicator == null) {
            // If tabs are null, try to find them again
            tvTabAll = findViewById(R.id.tvTabAll);
            tvTabLeave = findViewById(R.id.tvTabLeave);
            viewTabIndicator = findViewById(R.id.viewTabIndicator);
            layoutTabsContainer = findViewById(R.id.layoutTabsContainer);
            
            if (layoutTabsContainer != null) {
                layoutTabsContainer.setVisibility(View.VISIBLE);
            }
            
            if (tvTabAll == null || tvTabLeave == null || viewTabIndicator == null) {
                android.util.Log.e(TAG, "Tabs are still null after re-finding");
                return;
            }
        }
        
        // Reset all tabs
        tvTabAll.setTextColor(getResources().getColor(R.color.ml_text_secondary));
        tvTabAll.setTypeface(null, Typeface.NORMAL);
        tvTabLeave.setTextColor(getResources().getColor(R.color.ml_text_secondary));
        tvTabLeave.setTypeface(null, Typeface.NORMAL);
        
        // Highlight active tab
        if ("ALL".equals(currentTab)) {
            tvTabAll.setTextColor(getResources().getColor(R.color.ml_orange_600));
            tvTabAll.setTypeface(null, Typeface.BOLD);
        } else if ("LEAVE".equals(currentTab)) {
            tvTabLeave.setTextColor(getResources().getColor(R.color.ml_orange_600));
            tvTabLeave.setTypeface(null, Typeface.BOLD);
        }
        
        // Make sure tabs are visible
        tvTabAll.setVisibility(View.VISIBLE);
        tvTabLeave.setVisibility(View.VISIBLE);
        
        // Position indicator after views are measured
        viewTabIndicator.post(() -> {
            if (viewTabIndicator == null || tvTabAll == null) return;
            
            int screenWidth = getResources().getDisplayMetrics().widthPixels;
            int tabWidth = screenWidth / 2; // Two tabs: All and Leave
            
            android.view.ViewGroup.MarginLayoutParams params = (android.view.ViewGroup.MarginLayoutParams) viewTabIndicator.getLayoutParams();
            if (params != null) {
                params.width = tabWidth;
                if ("ALL".equals(currentTab)) {
                    params.leftMargin = 0;
                } else if ("LEAVE".equals(currentTab)) {
                    params.leftMargin = tabWidth;
                }
                viewTabIndicator.setLayoutParams(params);
                viewTabIndicator.setVisibility(View.VISIBLE);
            }
        });
    }

    private void loadActivity() {
        if (currentDoctorId == null) {
            updateEmptyState();
            return;
        }

        // Ensure tabs are always visible
        if (layoutTabsContainer != null) {
            layoutTabsContainer.setVisibility(View.VISIBLE);
        }

        if ("LEAVE".equals(currentTab)) {
            // Load only applied leaves
            loadLeaves();
        } else {
            // Load ALL: appointments + leaves + messages combined
            loadAllActivity();
        }
    }
    
    private void loadAllActivity() {
        if (currentDoctorId == null) {
            updateEmptyState();
            return;
        }
        
        activityList.clear();
        final int[] loadedCount = {0};
        final int totalLoads = 3; // appointments, leaves, messages
        
        // Load appointments
        db.collection("appointments")
                .whereEqualTo("doctorId", currentDoctorId)
                .get()
                .addOnSuccessListener(appointmentSnapshots -> {
                    if (appointmentSnapshots != null && !appointmentSnapshots.isEmpty()) {
                        for (QueryDocumentSnapshot doc : appointmentSnapshots) {
                            try {
                                Map<String, Object> data = doc.getData();
                                if (data != null) {
                                    AppointmentModel appointment = AppointmentModel.fromMap(data, doc.getId());
                                    if (appointment != null) {
                                        activityList.add(appointment);
                                    }
                                }
                            } catch (Exception ex) {
                                android.util.Log.e(TAG, "Error parsing appointment " + doc.getId(), ex);
                            }
                        }
                    }
                    loadedCount[0]++;
                    if (loadedCount[0] >= totalLoads) {
                        finishLoadingAll();
                    }
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e(TAG, "Error loading appointments", e);
                    loadedCount[0]++;
                    if (loadedCount[0] >= totalLoads) {
                        finishLoadingAll();
                    }
                });
        
        // Load leaves
        db.collection("leaves")
                .whereEqualTo("doctorId", currentDoctorId)
                .get()
                .addOnSuccessListener(leaveSnapshots -> {
                    if (leaveSnapshots != null && !leaveSnapshots.isEmpty()) {
                        for (QueryDocumentSnapshot doc : leaveSnapshots) {
                            try {
                                Map<String, Object> data = doc.getData();
                                if (data != null) {
                                    AppointmentModel leaveItem = new AppointmentModel();
                                    leaveItem.id = doc.getId();
                                    String reason = (String) data.get("reason");
                                    Long leaveDate = (Long) data.get("leaveDate");
                                    String status = (String) data.get("status");
                                    
                                    leaveItem.patientName = "Leave Application";
                                    leaveItem.reason = reason != null ? reason : "No reason provided";
                                    leaveItem.createdAt = leaveDate != null ? leaveDate : System.currentTimeMillis();
                                    leaveItem.status = status != null ? status : "PENDING";
                                    activityList.add(leaveItem);
                                }
                            } catch (Exception ex) {
                                android.util.Log.e(TAG, "Error parsing leave " + doc.getId(), ex);
                            }
                        }
                    }
                    loadedCount[0]++;
                    if (loadedCount[0] >= totalLoads) {
                        finishLoadingAll();
                    }
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e(TAG, "Error loading leaves", e);
                    loadedCount[0]++;
                    if (loadedCount[0] >= totalLoads) {
                        finishLoadingAll();
                    }
                });
        
        // Load messages into combined activity list
        db.collection("leaveMessages")
                .whereEqualTo("doctorId", currentDoctorId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                        for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                            try {
                                Map<String, Object> data = doc.getData();
                                if (data != null) {
                                    AppointmentModel messageItem = new AppointmentModel();
                                    messageItem.id = doc.getId();
                                    String message = (String) data.get("message");
                                    Long sentAt = (Long) data.get("sentAt");
                                    Boolean read = (Boolean) data.get("read");
                                    
                                    String status = (String) data.get("status");
                                    String statusText = "";
                                    if ("APPROVED".equals(status)) {
                                        statusText = "✅ APPROVED";
                                    } else if ("DECLINED".equals(status)) {
                                        statusText = "❌ DECLINED";
                                    }
                                    
                                    messageItem.patientName = "Admin Message" + (statusText.isEmpty() ? "" : " - " + statusText);
                                    messageItem.reason = message != null ? message : "No message content";
                                    messageItem.createdAt = sentAt != null ? sentAt : System.currentTimeMillis();
                                    messageItem.status = read != null && read ? "READ" : "UNREAD";
                                    activityList.add(messageItem);
                                }
                            } catch (Exception ex) {
                                android.util.Log.e(TAG, "Error parsing message " + doc.getId(), ex);
                            }
                        }
                    }
                    loadedCount[0]++;
                    if (loadedCount[0] >= totalLoads) {
                        finishLoadingAll();
                    }
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e(TAG, "Error loading messages", e);
                    loadedCount[0]++;
                    if (loadedCount[0] >= totalLoads) {
                        finishLoadingAll();
                    }
                });
    }
    
    private void finishLoadingAll() {
        // Sort by date (newest first)
        activityList.sort((a, b) -> {
            long timeA = a.scheduledTime != null ? a.scheduledTime : a.createdAt;
            long timeB = b.scheduledTime != null ? b.scheduledTime : b.createdAt;
            return Long.compare(timeB, timeA);
        });
        
        if (adapter != null) {
            adapter.submitList(new ArrayList<>(activityList));
        }
        
        updateEmptyState();
    }
    
    private void loadLeaves() {
        if (currentDoctorId == null) {
            updateEmptyState();
            return;
        }
        
        // Load only applied leaves
        db.collection("leaves")
                .whereEqualTo("doctorId", currentDoctorId)
                .get()
                .addOnSuccessListener(leaveSnapshots -> {
                    activityList.clear();
                    
                    if (leaveSnapshots != null && !leaveSnapshots.isEmpty()) {
                        for (QueryDocumentSnapshot doc : leaveSnapshots) {
                            try {
                                Map<String, Object> data = doc.getData();
                                if (data != null) {
                                    // Create a dummy appointment model to display leave
                                    AppointmentModel leaveItem = new AppointmentModel();
                                    leaveItem.id = doc.getId();
                                    String reason = (String) data.get("reason");
                                    Long leaveDate = (Long) data.get("leaveDate");
                                    String status = (String) data.get("status");
                                    
                                    leaveItem.patientName = "Leave Application";
                                    leaveItem.reason = reason != null ? reason : "No reason provided";
                                    leaveItem.createdAt = leaveDate != null ? leaveDate : System.currentTimeMillis();
                                    leaveItem.status = status != null ? status : "PENDING";
                                    activityList.add(leaveItem);
                                }
                            } catch (Exception ex) {
                                android.util.Log.e(TAG, "Error parsing leave " + doc.getId(), ex);
                                // Continue with other leaves
                            }
                        }
                    }
                    
                    // Sort by date (newest first)
                    activityList.sort((a, b) -> Long.compare(b.createdAt, a.createdAt));
                    
                    if (adapter != null) {
                        adapter.submitList(new ArrayList<>(activityList));
                    }
                    
                    updateEmptyState();
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e(TAG, "Error loading leaves", e);
                    // Don't show toast - just show empty state
                    activityList.clear();
                    if (adapter != null) {
                        adapter.submitList(new ArrayList<>());
                    }
                    updateEmptyState();
                });
    }
    
    private void updateEmptyState() {
        // Ensure tabs are always visible
        if (layoutTabsContainer != null) {
            layoutTabsContainer.setVisibility(View.VISIBLE);
        }
        
        if (layoutEmptyState != null && recyclerViewActivity != null) {
            if (activityList.isEmpty()) {
                layoutEmptyState.setVisibility(View.VISIBLE);
                recyclerViewActivity.setVisibility(View.GONE);
            } else {
                layoutEmptyState.setVisibility(View.GONE);
                recyclerViewActivity.setVisibility(View.VISIBLE);
            }
        }
    }

    // Removed updateDeleteButtonVisibility - no longer using multi-select

    private void showDeleteConfirmation(AppointmentModel appointment) {
        // Check if this is a leave item or message
        boolean isLeave = "Leave Application".equals(appointment.patientName);
        boolean isMessage = appointment.patientName != null && appointment.patientName.startsWith("Admin Message");
        String title;
        String message;
        
        if (isMessage) {
            title = "Delete Message";
            message = "Are you sure you want to permanently delete this message?";
        } else if (isLeave) {
            title = "Delete Leave";
            message = "Are you sure you want to permanently delete this leave?";
        } else {
            title = "Delete Appointment";
            message = "Are you sure you want to permanently delete this appointment?";
        }
        
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("Delete", (dialog, which) -> deleteAppointment(appointment))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteAppointment(AppointmentModel appointment) {
        if (appointment.id == null || appointment.id.isEmpty()) {
            Toast.makeText(this, "Error: ID is missing", Toast.LENGTH_SHORT).show();
            return;
        }

        // Check if this is a leave item
        boolean isLeave = "Leave Application".equals(appointment.patientName);
        // Check if this is a message item
        boolean isMessage = appointment.patientName != null && appointment.patientName.startsWith("Admin Message");
        
        if (isMessage) {
            // Delete from leaveMessages collection
            db.collection("leaveMessages")
                    .document(appointment.id)
                    .delete()
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(this, "Message deleted", Toast.LENGTH_SHORT).show();
                        loadActivity();
                    })
                    .addOnFailureListener(e -> {
                        android.util.Log.e(TAG, "Error deleting message", e);
                        Toast.makeText(this, "Failed to delete: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        } else if (isLeave) {
            // Delete from leaves collection
            db.collection("leaves")
                    .document(appointment.id)
                    .delete()
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(this, "Leave deleted", Toast.LENGTH_SHORT).show();
                        loadActivity();
                        // Note: Balance will update when user returns to ApplyLeaveActivity
                    })
                    .addOnFailureListener(e -> {
                        android.util.Log.e(TAG, "Error deleting leave", e);
                        Toast.makeText(this, "Failed to delete: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        } else {
            // Delete from appointments collection
            db.collection("appointments")
                    .document(appointment.id)
                    .delete()
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(this, "Appointment deleted", Toast.LENGTH_SHORT).show();
                        loadActivity();
                    })
                    .addOnFailureListener(e -> {
                        android.util.Log.e(TAG, "Error deleting appointment", e);
                        Toast.makeText(this, "Failed to delete: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        }
    }

    // Removed deleteSelectedAppointments - no longer using multi-select

    @Override
    protected void onResume() {
        super.onResume();
        // Ensure tabs are always visible when resuming
        if (layoutTabsContainer != null) {
            layoutTabsContainer.setVisibility(View.VISIBLE);
        }
        // Refresh tab UI
        updateTabUI();
        // Reload activity data
        loadActivity();
    }
}

