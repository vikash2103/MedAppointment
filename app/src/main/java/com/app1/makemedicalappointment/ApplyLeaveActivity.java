package com.app1.makemedicalappointment;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.Timestamp;
import com.app1.makemedicalappointment.model.ActivityLog;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class ApplyLeaveActivity extends AppCompatActivity {

    private static final String TAG = "ApplyLeave";
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private FirebaseUser currentUser;
    
    private Button btnSelectDate, btnSubmit;
    private EditText etReason;
    private TextView tvSelectedDate, tvLeaveCount;
    private ImageButton btnBack;
    
    private Calendar selectedDate;
    private String currentDoctorId;
    private int leaveCountThisWeek = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_apply_leave);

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
        btnSelectDate = findViewById(R.id.btnSelectDate);
        btnSubmit = findViewById(R.id.btnSubmit);
        etReason = findViewById(R.id.etReason);
        tvSelectedDate = findViewById(R.id.tvSelectedDate);
        tvLeaveCount = findViewById(R.id.tvLeaveCount);
        btnBack = findViewById(R.id.btnBack);

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        if (btnSelectDate != null) {
            btnSelectDate.setOnClickListener(v -> showDatePicker());
        }

        if (btnSubmit != null) {
            btnSubmit.setOnClickListener(v -> submitLeave());
        }

        // Load leave count for this week
        loadLeaveCount();
        
        // Bottom navigation
        android.view.View btnNavHome = findViewById(R.id.btnNavHome);
        android.view.View btnNavApplyLeave = findViewById(R.id.btnNavApplyLeave);
        android.view.View btnNavActivity = findViewById(R.id.btnNavActivity);
        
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
                // Already on Apply Leave page, do nothing
            });
        }
        
        if (btnNavActivity != null) {
            btnNavActivity.setOnClickListener(v -> {
                Intent intent = new Intent(this, DoctorActivityActivity.class);
                startActivity(intent);
            });
        }
        
        // Check for unread messages and update badge
        checkUnreadMessages();
    }
    
    private void checkUnreadMessages() {
        if (currentDoctorId == null) return;
        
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
    
    @Override
    protected void onResume() {
        super.onResume();
        checkUnreadMessages();
        // Reload leave count to update balance when returning to this screen
        loadLeaveCount();
        // Update button state based on current leave count
        updateSubmitButtonState();
    }
    
    /**
     * Updates the submit button state based on leave count
     */
    private void updateSubmitButtonState() {
        if (btnSubmit != null) {
            // Always enable button, but change text if 3+ leaves used
            btnSubmit.setEnabled(true);
            btnSubmit.setAlpha(1.0f);
            if (leaveCountThisWeek >= 3) {
                btnSubmit.setText("Apply Leave (Needs Admin Approval)");
            } else {
                btnSubmit.setText("Apply Leave");
            }
        }
    }

    private void loadLeaveCount() {
        if (currentDoctorId == null) return;

        // Calculate this week (Monday to Sunday)
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long weekStart = cal.getTimeInMillis();
        
        cal.add(Calendar.DAY_OF_WEEK, 6);
        cal.set(Calendar.HOUR_OF_DAY, 23);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.SECOND, 59);
        long weekEnd = cal.getTimeInMillis();

        // Load all leaves for this doctor and filter by date in memory to avoid index requirement
        db.collection("leaves")
                .whereEqualTo("doctorId", currentDoctorId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    // Count only approved leaves within this week
                    leaveCountThisWeek = 0;
                    if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                        for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                            String status = doc.getString("status");
                            if ("APPROVED".equals(status)) {
                                // Check if leave date is within this week
                                Object leaveDateObj = doc.get("leaveDate");
                                if (leaveDateObj instanceof Number) {
                                    long leaveDate = ((Number) leaveDateObj).longValue();
                                    if (leaveDate >= weekStart && leaveDate <= weekEnd) {
                                        leaveCountThisWeek++;
                                    }
                                }
                            }
                        }
                    }
                    
                    // Update UI on main thread
                    runOnUiThread(() -> {
                        if (tvLeaveCount != null) {
                            String balanceText;
                            if (leaveCountThisWeek == 0) {
                                balanceText = "3 left for this week";
                            } else if (leaveCountThisWeek == 1) {
                                balanceText = "2 left for this week";
                            } else if (leaveCountThisWeek == 2) {
                                balanceText = "1 left for this week";
                            } else if (leaveCountThisWeek >= 3) {
                                balanceText = "0 left, now you need approval";
                            } else {
                                balanceText = "0 left, now you need approval";
                            }
                            tvLeaveCount.setText(balanceText);
                            Log.d(TAG, "Leave count updated: " + leaveCountThisWeek + " | Text: " + balanceText);
                        }
                        
                        // Update button state
                        updateSubmitButtonState();
                    });
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading leave count", e);
                    runOnUiThread(() -> {
                        if (tvLeaveCount != null) {
                            tvLeaveCount.setText("Error loading leave count");
                        }
                        // Still try to update button state with current count
                        updateSubmitButtonState();
                    });
                });
    }

    private void showDatePicker() {
        Calendar calendar = Calendar.getInstance();
        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    selectedDate = Calendar.getInstance();
                    selectedDate.set(year, month, dayOfMonth);
                    SimpleDateFormat sdf = new SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault());
                    if (tvSelectedDate != null) {
                        tvSelectedDate.setText("Selected: " + sdf.format(selectedDate.getTime()));
                    }
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        datePickerDialog.getDatePicker().setMinDate(calendar.getTimeInMillis());
        datePickerDialog.show();
    }

    private void submitLeave() {
        if (selectedDate == null) {
            Toast.makeText(this, "Please select a date", Toast.LENGTH_SHORT).show();
            return;
        }

        String reason = etReason.getText().toString().trim();
        if (TextUtils.isEmpty(reason)) {
            etReason.setError("Please enter reason for leave");
            etReason.requestFocus();
            return;
        }

        btnSubmit.setEnabled(false);
        btnSubmit.setText("Applying...");

        // Determine status: Auto-approve first 3, require admin approval for 4th+
        final String leaveStatus;
        final boolean requiresAdminApproval;
        if (leaveCountThisWeek < 3) {
            leaveStatus = "APPROVED"; // Auto-approve first 3
            requiresAdminApproval = false;
        } else {
            leaveStatus = "PENDING"; // Require admin approval for 4th+
            requiresAdminApproval = true;
        }

        // Capture values that will be used in lambda (must be effectively final)
        final long selectedDateMillis = selectedDate.getTimeInMillis();
        final int currentLeaveCount = leaveCountThisWeek;

        // Fetch doctor name from Firestore first, then save leave request
        db.collection("users").document(currentDoctorId)
                .get()
                .addOnSuccessListener(doctorDoc -> {
                    String doctorName = "Doctor"; // Default fallback
                    if (doctorDoc != null && doctorDoc.exists()) {
                        Map<String, Object> doctorData = doctorDoc.getData();
                        if (doctorData != null) {
                            String name = (String) doctorData.get("name");
                            if (name != null && !name.isEmpty()) {
                                doctorName = name;
                            } else if (currentUser.getDisplayName() != null) {
                                doctorName = currentUser.getDisplayName();
                            }
                        }
                    } else if (currentUser.getDisplayName() != null) {
                        doctorName = currentUser.getDisplayName();
                    }

                    // Create final copy for use in nested lambda
                    final String finalDoctorName = doctorName;

                    // Save leave request with correct doctor name
                    Map<String, Object> leaveData = new HashMap<>();
                    leaveData.put("doctorId", currentDoctorId);
                    leaveData.put("doctorName", doctorName);
                    leaveData.put("leaveDate", selectedDateMillis);
                    leaveData.put("reason", reason);
                    leaveData.put("status", leaveStatus);
                    leaveData.put("appliedAt", System.currentTimeMillis());
                    leaveData.put("requiresAdminApproval", requiresAdminApproval); // Flag for admin

                    db.collection("leaves")
                            .add(leaveData)
                            .addOnSuccessListener(documentReference -> {
                    if ("APPROVED".equals(leaveStatus)) {
                        // Determine which leave number this is (1st, 2nd, or 3rd)
                        int leaveNumber = currentLeaveCount + 1; // +1 because we're about to increment
                        final String leaveNumberText;
                        if (leaveNumber == 1) {
                            leaveNumberText = "1st";
                        } else if (leaveNumber == 2) {
                            leaveNumberText = "2nd";
                        } else if (leaveNumber == 3) {
                            leaveNumberText = "3rd";
                        } else {
                            leaveNumberText = String.valueOf(leaveNumber) + "th";
                        }
                        
                        // Notify admin about auto-approved leave
                        notifyAdminAboutAutoApprovedLeave(finalDoctorName, leaveNumberText, selectedDateMillis);
                        
                        // Optimistically update count immediately
                        leaveCountThisWeek++;
                        
                        // Update UI immediately
                        runOnUiThread(() -> {
                            if (tvLeaveCount != null) {
                                String balanceText;
                                if (leaveCountThisWeek == 0) {
                                    balanceText = "3 left for this week";
                                } else if (leaveCountThisWeek == 1) {
                                    balanceText = "2 left for this week";
                                } else if (leaveCountThisWeek == 2) {
                                    balanceText = "1 left for this week";
                                } else if (leaveCountThisWeek >= 3) {
                                    balanceText = "0 left, now you need approval";
                                } else {
                                    balanceText = "0 left, now you need approval";
                                }
                                tvLeaveCount.setText(balanceText);
                            }
                            updateSubmitButtonState();
                        });
                        
                        Toast.makeText(this, "Leave approved automatically", Toast.LENGTH_SHORT).show();
                        // Clear form after successful submission
                        selectedDate = null;
                        if (tvSelectedDate != null) {
                            tvSelectedDate.setText("No date selected");
                        }
                        if (etReason != null) {
                            etReason.setText("");
                        }
                        // Reload to confirm (will update if count was wrong)
                        loadLeaveCount();
                        // Don't finish - allow applying more leaves if available
                    } else {
                        // PENDING status - needs admin approval
                        Toast.makeText(this, "Leave application submitted. Waiting for admin approval. You will receive a message when admin responds.", Toast.LENGTH_LONG).show();
                        // Clear form after successful submission
                        selectedDate = null;
                        if (tvSelectedDate != null) {
                            tvSelectedDate.setText("No date selected");
                        }
                        if (etReason != null) {
                            etReason.setText("");
                        }
                        // Don't finish - allow applying more leaves if needed
                        // Reload to update UI
                        loadLeaveCount();
                    }
                            })
                            .addOnFailureListener(e -> {
                                Log.e(TAG, "Error saving leave request", e);
                                Toast.makeText(this, "Failed to apply leave: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                // Update button state
                                updateSubmitButtonState();
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error fetching doctor name", e);
                    // Fallback: use display name or default
                    final String fallbackDoctorName = currentUser.getDisplayName() != null ? currentUser.getDisplayName() : "Doctor";
                    
                    // Save leave request with fallback name
                    Map<String, Object> leaveData = new HashMap<>();
                    leaveData.put("doctorId", currentDoctorId);
                    leaveData.put("doctorName", fallbackDoctorName);
                    leaveData.put("leaveDate", selectedDateMillis);
                    leaveData.put("reason", reason);
                    leaveData.put("status", leaveStatus);
                    leaveData.put("appliedAt", System.currentTimeMillis());
                    leaveData.put("requiresAdminApproval", requiresAdminApproval);
                    
                    db.collection("leaves")
                            .add(leaveData)
                            .addOnSuccessListener(documentReference -> {
                                // Same success handling as above
                                if ("APPROVED".equals(leaveStatus)) {
                                    // Determine which leave number this is (1st, 2nd, or 3rd)
                                    int leaveNumber = currentLeaveCount + 1; // +1 because we're about to increment
                                    String leaveNumberText;
                                    if (leaveNumber == 1) {
                                        leaveNumberText = "1st";
                                    } else if (leaveNumber == 2) {
                                        leaveNumberText = "2nd";
                                    } else if (leaveNumber == 3) {
                                        leaveNumberText = "3rd";
                                    } else {
                                        leaveNumberText = String.valueOf(leaveNumber) + "th";
                                    }
                                    
                                    // Notify admin about auto-approved leave
                                    notifyAdminAboutAutoApprovedLeave(fallbackDoctorName, leaveNumberText, selectedDateMillis);
                                    
                                    leaveCountThisWeek++;
                                    runOnUiThread(() -> {
                                        if (tvLeaveCount != null) {
                                            String balanceText = leaveCountThisWeek >= 3 ? 
                                                "0 left, now you need approval" : 
                                                (3 - leaveCountThisWeek) + " left for this week";
                                            tvLeaveCount.setText(balanceText);
                                        }
                                        updateSubmitButtonState();
                                    });
                                    Toast.makeText(this, "Leave approved automatically", Toast.LENGTH_SHORT).show();
                                } else {
                                    Toast.makeText(this, "Leave application submitted. Waiting for admin approval.", Toast.LENGTH_LONG).show();
                                }
                                selectedDate = null;
                                if (tvSelectedDate != null) tvSelectedDate.setText("No date selected");
                                if (etReason != null) etReason.setText("");
                                loadLeaveCount();
                            })
                            .addOnFailureListener(e2 -> {
                                Log.e(TAG, "Error applying leave", e2);
                                Toast.makeText(this, "Failed to apply leave: " + e2.getMessage(), Toast.LENGTH_LONG).show();
                                updateSubmitButtonState();
                            });
                });
    }

    /**
     * Notifies admin about an auto-approved leave request
     * Creates an activity log entry and sends a message to admin's message box
     */
    private void notifyAdminAboutAutoApprovedLeave(String doctorName, String leaveNumberText, long leaveDateMillis) {
        // Format the leave date
        SimpleDateFormat dateFormat = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
        String formattedDate = dateFormat.format(leaveDateMillis);
        
        // Create activity log entry with clear message
        String action = "Auto-Approved Leave";
        String description = String.format(Locale.getDefault(), 
            "Dr. %s applied their %s leave for this week and it was automatically approved. Leave Date: %s", 
            doctorName, leaveNumberText, formattedDate);
        
        ActivityLog log = new ActivityLog(
            action,
            description,
            Timestamp.now(),
            "SYSTEM" // Indicates this is an auto-approval, not done by an admin
        );
        
        // Save to activity_logs collection (admin can see this in Activity section)
        db.collection("activity_logs")
            .add(log)
            .addOnSuccessListener(documentReference -> {
                Log.d(TAG, "Admin notified about auto-approved leave: " + description);
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error notifying admin about auto-approved leave", e);
            });
        
        // Create message for admin's message box
        String messageText = String.format(Locale.getDefault(),
            "Dr. %s applied their %s leave for this week and it was automatically approved.\nLeave Date: %s",
            doctorName, leaveNumberText, formattedDate);
        
        Map<String, Object> adminMessage = new HashMap<>();
        adminMessage.put("type", "AUTO_APPROVED_LEAVE");
        adminMessage.put("message", messageText);
        adminMessage.put("doctorId", currentDoctorId);
        adminMessage.put("doctorName", doctorName);
        adminMessage.put("leaveNumber", leaveNumberText);
        adminMessage.put("leaveDate", leaveDateMillis);
        adminMessage.put("read", false);
        adminMessage.put("sentAt", System.currentTimeMillis());
        adminMessage.put("sentBy", "SYSTEM");
        
        // Save to adminMessages collection
        db.collection("adminMessages")
            .add(adminMessage)
            .addOnSuccessListener(documentReference -> {
                Log.d(TAG, "Admin message sent about auto-approved leave: " + messageText);
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error sending admin message about auto-approved leave", e);
            });
    }
}

