package com.app1.makemedicalappointment;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.adapter.LeaveRequestAdapter;
import com.app1.makemedicalappointment.model.ActivityLog;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Activity to manage doctor leave requests
 * Allows admin to view, approve, decline, and send messages for leave requests
 */
public class DoctorLeaveManagementActivity extends AppCompatActivity {

    private static final String TAG = "LeaveManagement";

    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private RecyclerView recyclerViewLeaveRequests;
    private LinearLayout layoutEmptyState;
    private LeaveRequestAdapter adapter;
    private ImageButton btnBack;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_doctor_leave_management);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        // Initialize views
        btnBack = findViewById(R.id.btnBack);
        recyclerViewLeaveRequests = findViewById(R.id.recyclerViewLeaveRequests);
        layoutEmptyState = findViewById(R.id.layoutEmptyState);

        // Setup RecyclerView
        adapter = new LeaveRequestAdapter();
        adapter.setOnLeaveActionListener(new LeaveRequestAdapter.OnLeaveActionListener() {
            @Override
            public void onApprove(String leaveId, String doctorId, String doctorName, Map<String, Object> leaveData) {
                approveLeave(leaveId, doctorId, doctorName, leaveData);
            }

            @Override
            public void onDecline(String leaveId, String doctorId, String doctorName, Map<String, Object> leaveData) {
                declineLeave(leaveId, doctorId, doctorName, leaveData);
            }

            @Override
            public void onDelete(String leaveId, String doctorId, String doctorName, Map<String, Object> leaveData) {
                deleteLeave(leaveId, doctorId, doctorName, leaveData);
            }
        });

        recyclerViewLeaveRequests.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewLeaveRequests.setAdapter(adapter);

        // Back button
        btnBack.setOnClickListener(v -> finish());

        // Load leave requests
        loadLeaveRequests();
    }

    private void loadLeaveRequests() {
        db.collection("leaves")
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<Map<String, Object>> leaveRequests = new ArrayList<>();
                    List<String> doctorIds = new ArrayList<>();

                    // First pass: collect leave requests and doctor IDs
                    for (QueryDocumentSnapshot document : querySnapshot) {
                        Map<String, Object> leaveData = new HashMap<>(document.getData());
                        leaveData.put("leaveId", document.getId());
                        leaveRequests.add(leaveData);
                        
                        String doctorId = (String) leaveData.get("doctorId");
                        if (doctorId != null && !doctorId.isEmpty() && !doctorIds.contains(doctorId)) {
                            doctorIds.add(doctorId);
                        }
                    }

                    // Fetch doctor details for all unique doctor IDs
                    if (doctorIds.isEmpty()) {
                        updateUIWithLeaveRequests(leaveRequests);
                        return;
                    }

                    // Fetch all doctor details
                    int[] completedFetches = {0};
                    int totalFetches = doctorIds.size();
                    
                    for (String doctorId : doctorIds) {
                        db.collection("users").document(doctorId)
                                .get()
                                .addOnSuccessListener(doctorDoc -> {
                                    if (doctorDoc != null && doctorDoc.exists()) {
                                        Map<String, Object> doctorData = doctorDoc.getData();
                                        
                                        // Update all leave requests for this doctor
                                        for (Map<String, Object> leaveData : leaveRequests) {
                                            String leaveDoctorId = (String) leaveData.get("doctorId");
                                            if (doctorId.equals(leaveDoctorId)) {
                                                // Add doctor details to leave data
                                                if (doctorData != null) {
                                                    // Update doctor name from Firestore (more reliable than getDisplayName)
                                                    String doctorName = (String) doctorData.get("name");
                                                    if (doctorName != null && !doctorName.isEmpty()) {
                                                        leaveData.put("doctorName", doctorName);
                                                    }
                                                    leaveData.put("doctorSpecialization", doctorData.get("specialization"));
                                                    leaveData.put("doctorAddress", doctorData.get("address"));
                                                    leaveData.put("doctorEmail", doctorData.get("email"));
                                                    leaveData.put("doctorPhone", doctorData.get("phone"));
                                                    leaveData.put("doctorProfileImageUrl", doctorData.get("profileImageUrl"));
                                                }
                                            }
                                        }
                                    }
                                    
                                    completedFetches[0]++;
                                    if (completedFetches[0] >= totalFetches) {
                                        updateUIWithLeaveRequests(leaveRequests);
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    Log.e(TAG, "Error fetching doctor details for " + doctorId, e);
                                    completedFetches[0]++;
                                    if (completedFetches[0] >= totalFetches) {
                                        updateUIWithLeaveRequests(leaveRequests);
                                    }
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading leave requests", e);
                    Toast.makeText(this, "Error loading leave requests: " + e.getMessage(),
                            Toast.LENGTH_SHORT).show();

                    // Show empty state on error
                    recyclerViewLeaveRequests.setVisibility(View.GONE);
                    layoutEmptyState.setVisibility(View.VISIBLE);
                });
    }

    private void updateUIWithLeaveRequests(List<Map<String, Object>> leaveRequests) {

        // Update UI
        if (leaveRequests.isEmpty()) {
            recyclerViewLeaveRequests.setVisibility(View.GONE);
            layoutEmptyState.setVisibility(View.VISIBLE);
        } else {
            recyclerViewLeaveRequests.setVisibility(View.VISIBLE);
            layoutEmptyState.setVisibility(View.GONE);
            // Sort requests: PENDING first, then by date (newest first)
            java.util.Collections.sort(leaveRequests, (o1, o2) -> {
                String status1 = (String) o1.get("status");
                String status2 = (String) o2.get("status");

                boolean isPending1 = "PENDING".equalsIgnoreCase(status1);
                boolean isPending2 = "PENDING".equalsIgnoreCase(status2);

                if (isPending1 && !isPending2)
                    return -1;
                if (!isPending1 && isPending2)
                    return 1;

                // If status is same (or both not pending), sort by date (newest first)
                long date1 = 0;
                long date2 = 0;

                Object d1 = o1.get("leaveDate");
                if (d1 instanceof Number)
                    date1 = ((Number) d1).longValue();

                Object d2 = o2.get("leaveDate");
                if (d2 instanceof Number)
                    date2 = ((Number) d2).longValue();

                return Long.compare(date2, date1);
            });

            adapter.setLeaveRequests(leaveRequests);
        }

        Log.d(TAG, "Loaded " + leaveRequests.size() + " leave requests");
    }

    private void approveLeave(String leaveId, String doctorId, String doctorName, Map<String, Object> leaveData) {
        if (leaveId == null || leaveId.isEmpty()) {
            Toast.makeText(this, "Invalid leave request", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show dialog with message field
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Approve Leave");
        
        // Create dialog view with message field
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_send_message, null);
        builder.setView(dialogView);
        
        EditText etMessage = dialogView.findViewById(R.id.etMessage);
        if (etMessage != null) {
            etMessage.setHint("Optional message to doctor (e.g., 'Your leave has been approved')");
        }
        
        builder.setPositiveButton("Approve", (dialog, which) -> {
            String message = etMessage != null ? etMessage.getText().toString().trim() : "";
            String finalMessage = message.isEmpty() ? "Your leave request has been approved." : message;
            
            // Update leave status
            Map<String, Object> updates = new HashMap<>();
            updates.put("status", "APPROVED");
            updates.put("approvedAt", System.currentTimeMillis());

            db.collection("leaves").document(leaveId)
                    .update(updates)
                    .addOnSuccessListener(v -> {
                        // Send message to doctor
                        sendLeaveStatusMessage(doctorId, doctorName, "APPROVED", finalMessage, leaveData);
                        
                        // Log activity
                        logActivity("Approved Leave Request", "Approved leave request for " + (doctorName != null ? doctorName : "doctor"));
                        
                        // Update doctor's isOnLeave status
                        if (doctorId != null && !doctorId.isEmpty()) {
                            db.collection("users").document(doctorId)
                                    .update("isOnLeave", true)
                                    .addOnSuccessListener(v2 -> {
                                        Toast.makeText(this, "Leave approved for " + doctorName,
                                                Toast.LENGTH_SHORT).show();
                                        loadLeaveRequests();
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e(TAG, "Error updating doctor status", e);
                                        Toast.makeText(this,
                                                "Leave approved but failed to update doctor status",
                                                Toast.LENGTH_SHORT).show();
                                        loadLeaveRequests();
                                    });
                        } else {
                            Toast.makeText(this, "Leave approved", Toast.LENGTH_SHORT).show();
                            loadLeaveRequests();
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error approving leave", e);
                        Toast.makeText(this, "Error approving leave: " + e.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    });
        });
        
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void declineLeave(String leaveId, String doctorId, String doctorName, Map<String, Object> leaveData) {
        if (leaveId == null || leaveId.isEmpty()) {
            Toast.makeText(this, "Invalid leave request", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show dialog with message field
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Decline Leave");
        
        // Create dialog view with message field
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_send_message, null);
        builder.setView(dialogView);
        
        EditText etMessage = dialogView.findViewById(R.id.etMessage);
        if (etMessage != null) {
            etMessage.setHint("Optional message to doctor (e.g., 'Your leave request has been declined due to...')");
        }
        
        builder.setPositiveButton("Decline", (dialog, which) -> {
            String message = etMessage != null ? etMessage.getText().toString().trim() : "";
            String finalMessage = message.isEmpty() ? "Your leave request has been declined." : message;
            
            // Update leave status
            Map<String, Object> updates = new HashMap<>();
            updates.put("status", "DECLINED");
            updates.put("declinedAt", System.currentTimeMillis());

            db.collection("leaves").document(leaveId)
                    .update(updates)
                    .addOnSuccessListener(v -> {
                        // Send message to doctor
                        sendLeaveStatusMessage(doctorId, doctorName, "DECLINED", finalMessage, leaveData);
                        
                        // Log activity
                        logActivity("Declined Leave Request", "Declined leave request for " + (doctorName != null ? doctorName : "doctor"));
                        
                        Toast.makeText(this, "Leave declined for " + doctorName,
                                Toast.LENGTH_SHORT).show();
                        loadLeaveRequests();
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error declining leave", e);
                        Toast.makeText(this, "Error declining leave: " + e.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    });
        });
        
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showSendMessageDialog(Map<String, Object> leaveData) {
        String doctorId = (String) leaveData.get("doctorId");
        String doctorName = (String) leaveData.get("doctorName");

        if (doctorId == null || doctorId.isEmpty()) {
            Toast.makeText(this, "Invalid doctor ID", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Send Message to " + doctorName);

        // Create dialog view
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_send_message, null);
        builder.setView(dialogView);

        EditText etMessage = dialogView.findViewById(R.id.etMessage);

        builder.setPositiveButton("Send", (dialog, which) -> {
            String message = etMessage.getText().toString().trim();
            if (message.isEmpty()) {
                Toast.makeText(this, "Please enter a message", Toast.LENGTH_SHORT).show();
                return;
            }

            // Send message to doctor
            Map<String, Object> messageData = new HashMap<>();
            messageData.put("fromAdminTo", doctorId);
            messageData.put("message", message);
            messageData.put("sentAt", System.currentTimeMillis());
            messageData.put("read", false);

            db.collection("messages")
                    .add(messageData)
                    .addOnSuccessListener(documentReference -> {
                        Toast.makeText(this, "Message sent to " + doctorName, Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error sending message", e);
                        Toast.makeText(this, "Error sending message: " + e.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    });
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void deleteLeave(String leaveId, String doctorId, String doctorName, Map<String, Object> leaveData) {
        if (leaveId == null || leaveId.isEmpty()) {
            Toast.makeText(this, "Invalid leave request", Toast.LENGTH_SHORT).show();
            return;
        }

        // Confirm deletion
        new AlertDialog.Builder(this)
                .setTitle("Delete Leave Request")
                .setMessage("Are you sure you want to delete the leave request for " + doctorName + "? This action cannot be undone.")
                .setPositiveButton("Delete", (dialog, which) -> {
                    // Delete leave request from Firestore
                    db.collection("leaves").document(leaveId)
                            .delete()
                            .addOnSuccessListener(v -> {
                                // Log activity
                                logActivity("Deleted Leave Request", "Deleted leave request for " + (doctorName != null ? doctorName : "doctor"));
                                
                                Toast.makeText(this, "Leave request deleted for " + doctorName,
                                        Toast.LENGTH_SHORT).show();
                                loadLeaveRequests();
                            })
                            .addOnFailureListener(e -> {
                                Log.e(TAG, "Error deleting leave request", e);
                                Toast.makeText(this, "Error deleting leave request: " + e.getMessage(),
                                        Toast.LENGTH_SHORT).show();
                            });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /**
     * Sends a message to doctor about leave approval/decline status
     */
    private void sendLeaveStatusMessage(String doctorId, String doctorName, String status, String message, Map<String, Object> leaveData) {
        if (doctorId == null || doctorId.isEmpty()) {
            Log.w(TAG, "Cannot send message: doctorId is null or empty");
            return;
        }

        // Get leave date for context
        Object leaveDateObj = leaveData != null ? leaveData.get("leaveDate") : null;
        long leaveDate = 0;
        if (leaveDateObj instanceof Number) {
            leaveDate = ((Number) leaveDateObj).longValue();
        }

        // Format the message with status
        String statusText = "APPROVED".equals(status) ? "APPROVED" : "DECLINED";
        String fullMessage = "Leave Request " + statusText + "\n\n" + message;
        
        if (leaveDate > 0) {
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault());
            fullMessage += "\n\nLeave Date: " + sdf.format(new java.util.Date(leaveDate));
        }

        // Save message to leaveMessages collection
        Map<String, Object> messageData = new HashMap<>();
        messageData.put("doctorId", doctorId);
        messageData.put("doctorName", doctorName != null ? doctorName : "Doctor");
        messageData.put("message", fullMessage);
        messageData.put("status", status); // APPROVED or DECLINED
        messageData.put("leaveId", leaveData != null ? leaveData.get("leaveId") : "");
        messageData.put("sentAt", System.currentTimeMillis());
        messageData.put("read", false);
        messageData.put("fromAdmin", true);

        db.collection("leaveMessages")
                .add(messageData)
                .addOnSuccessListener(documentReference -> {
                    Log.d(TAG, "Leave status message sent to doctor: " + doctorId);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error sending leave status message", e);
                });
    }

    private void logActivity(String action, String description) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null)
            return;

        ActivityLog log = new ActivityLog(
                action,
                description,
                Timestamp.now(),
                user.getUid());

        db.collection("activity_logs")
                .add(log)
                .addOnSuccessListener(documentReference -> Log.d(TAG, "Activity logged: " + action))
                .addOnFailureListener(e -> Log.e(TAG, "Error logging activity", e));
    }
}
