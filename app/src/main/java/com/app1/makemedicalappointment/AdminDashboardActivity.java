package com.app1.makemedicalappointment;

import android.content.Intent;
import android.location.Address;
import android.location.Geocoder;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Log;
import com.bumptech.glide.Glide;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.app1.makemedicalappointment.model.ActivityLog;
import com.google.firebase.Timestamp;

/**
 * Admin Dashboard - Allows admin to create, view, and delete Doctor and
 * Pharmacy accounts
 */
public class AdminDashboardActivity extends AppCompatActivity {

    private static final String TAG = "AdminDashboard";
    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private LinearLayout btnDoctorsOnLeave;
    private Button btnLogout;
    private TextView tvAdminName, tvHi, tvTabDoctor, tvTabPharmacy, tvPatientCount;
    private ImageView ivProfilePhoto;
    private RecyclerView recyclerViewUsers;
    private AdminUserAdapter adapter;
    private View viewTabIndicator;
    private View viewLeaveBadge;

    private String activeTab = "DOCTOR"; // Default to Doctor tab

    // Store admin credentials temporarily for re-authentication after creating
    // accounts
    private String adminEmail;
    private String adminPassword;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        try {
            Log.d(TAG, "AdminDashboardActivity onCreate started");
            setContentView(R.layout.activity_admin_dashboard);
            Log.d(TAG, "Layout set successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error setting content view", e);
            e.printStackTrace();
            // Show error in a simple TextView
            android.widget.TextView errorView = new android.widget.TextView(this);
            errorView.setText("Error loading dashboard:\n" + e.getMessage() + "\n\nCheck Logcat for details.");
            errorView.setPadding(32, 32, 32, 32);
            errorView.setTextSize(14);
            setContentView(errorView);
            Toast.makeText(this, "Error loading dashboard: " + e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }

        try {
            auth = FirebaseAuth.getInstance();
            db = FirebaseFirestore.getInstance();
            Log.d(TAG, "Firebase initialized");
        } catch (Exception e) {
            Log.e(TAG, "Error initializing Firebase", e);
            Toast.makeText(this, "Error initializing: " + e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        try {
            // Store admin credentials for re-authentication after account creation
            FirebaseUser currentUser = auth.getCurrentUser();
            if (currentUser != null) {
                adminEmail = currentUser.getEmail();
                // Note: We can't get password from Firebase, so we'll use a workaround
                // For now, we'll store a flag and handle re-login differently
            }

            btnDoctorsOnLeave = findViewById(R.id.btnDoctorsOnLeave);
            btnLogout = findViewById(R.id.btnLogout);
            recyclerViewUsers = findViewById(R.id.recyclerViewUsers);
            tvAdminName = findViewById(R.id.tvAdminName);
            tvHi = findViewById(R.id.tvHi);
            ivProfilePhoto = findViewById(R.id.ivProfilePhoto);
            tvTabDoctor = findViewById(R.id.tvTabDoctor);
            tvTabPharmacy = findViewById(R.id.tvTabPharmacy);
            viewTabIndicator = findViewById(R.id.viewTabIndicator);
            viewLeaveBadge = findViewById(R.id.viewLeaveBadge);
            tvPatientCount = findViewById(R.id.tvPatientCount);
            Log.d(TAG, "Views initialized");
        } catch (Exception e) {
            Log.e(TAG, "Error finding views", e);
            Toast.makeText(this, "Error initializing views: " + e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        // Setup RecyclerView
        try {
            if (recyclerViewUsers != null) {
                adapter = new AdminUserAdapter();
                adapter.setOnDeleteClickListener((uid, name, role) -> showDeleteConfirmation(uid, name, role));
                adapter.setOnEditClickListener((userData) -> showEditUserDialog(userData));
                adapter.setOnUserClickListener(this::openUserDashboardAsAdmin);
                recyclerViewUsers.setLayoutManager(new LinearLayoutManager(this));
                recyclerViewUsers.setAdapter(adapter);
                Log.d(TAG, "RecyclerView setup complete");
            } else {
                Log.e(TAG, "recyclerViewUsers is null!");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error setting up RecyclerView", e);
        }

        // Tab selection listeners
        if (tvTabDoctor != null) {
            tvTabDoctor.setOnClickListener(v -> switchTab("DOCTOR"));
        }

        if (tvTabPharmacy != null) {
            tvTabPharmacy.setOnClickListener(v -> switchTab("PHARMACY"));
        }

        // Doctors on Leave button
        if (btnDoctorsOnLeave != null) {
            btnDoctorsOnLeave.setOnClickListener(v -> {
                try {
                    // Ensure button is not disabled during click
                    v.setEnabled(true);
                    Intent intent = new Intent(AdminDashboardActivity.this, DoctorLeaveManagementActivity.class);
                    startActivity(intent);
                    // Don't finish this activity - allow user to come back
                } catch (Exception e) {
                    Log.e(TAG, "Error starting DoctorLeaveManagementActivity", e);
                    Toast.makeText(AdminDashboardActivity.this, 
                        "Error opening Doctors on Leave page: " + e.getMessage(), 
                        Toast.LENGTH_SHORT).show();
                }
            });
        }

        // Update leave badge on start
        updateLeaveBadge();

        // Logout button
        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                auth.signOut();
                NavUtil.goToWelcomeClearingBackstack(this);
                finish();
            });
        }

        // Profile image click - opens edit profile
        if (ivProfilePhoto != null) {
            ivProfilePhoto.setOnClickListener(v -> startActivity(new Intent(this, EditProfileActivity.class)));
        }

        try {
            // Load admin profile data
            loadAdminProfile();
            // Load registered patient count
            loadPatientCount();
            Log.d(TAG, "Admin profile loaded");

            // Load default tab (Doctor)
            switchTab("DOCTOR");
            Log.d(TAG, "Default tab loaded");

            // Setup bottom navigation bar
            setupBottomNavigation();
            Log.d(TAG, "Bottom navigation setup complete");
            
            // Check for unread messages and update badge (after layout is set up)
            try {
                checkUnreadMessages();
            } catch (Exception e) {
                Log.e(TAG, "Error in checkUnreadMessages during onCreate", e);
            }
            
            Log.d(TAG, "AdminDashboardActivity onCreate completed successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error in onCreate setup", e);
            Toast.makeText(this, "Error setting up dashboard: " + e.getMessage(), Toast.LENGTH_LONG).show();
            e.printStackTrace();
        }

        // Note: deleteAllIshwarData() method is available but not called automatically
        // Uncomment the line below if you need to delete Ishwar-related data again
        // deleteAllIshwarData();
    }

    /**
     * Setup bottom navigation bar click listeners
     */
    private void setupBottomNavigation() {
        LinearLayout btnNavHome = findViewById(R.id.btnNavHome);
        LinearLayout btnNavCreate = findViewById(R.id.btnNavCreate);
        RelativeLayout btnNavMessages = findViewById(R.id.btnNavMessages);
        LinearLayout btnNavChat = findViewById(R.id.btnNavChat);
        LinearLayout btnNavActivity = findViewById(R.id.btnNavActivity);

        // Home button - scroll to top
        if (btnNavHome != null) {
            btnNavHome.setOnClickListener(v -> {
                try {
                    View scrollContent = findViewById(R.id.scrollContent);
                    if (scrollContent != null) {
                        scrollContent.scrollTo(0, 0);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error scrolling to top", e);
                }
            });
        }

        // Create button - show dialog with options
        if (btnNavCreate != null) {
            btnNavCreate.setOnClickListener(v -> {
                try {
                    AlertDialog.Builder builder = new AlertDialog.Builder(this);
                    builder.setTitle("Create New Account");

                    String[] options = { "👨‍⚕️ Create Doctor", "💊 Create Pharmacy" };
                    builder.setItems(options, (dialog, which) -> {
                        if (which == 0) {
                            showCreateDoctorDialog();
                        } else if (which == 1) {
                            showCreatePharmacyDialog();
                        }
                    });

                    builder.setNegativeButton("Cancel", null);
                    builder.show();
                } catch (Exception e) {
                    Log.e(TAG, "Error showing create dialog", e);
                    Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        }

        // Messages button - open AdminMessagesActivity (existing functionality)
        if (btnNavMessages != null) {
            btnNavMessages.setOnClickListener(v -> {
                try {
                    Log.d(TAG, "Messages button clicked");
                    Intent intent = new Intent(this, AdminMessagesActivity.class);
                    startActivity(intent);
                } catch (Exception e) {
                    Log.e(TAG, "Error opening Messages activity", e);
                    Toast.makeText(this, "Error opening messages: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        }

        // Chat button - open AdminChatActivity
        if (btnNavChat != null) {
            btnNavChat.setOnClickListener(v -> {
                try {
                    Log.d(TAG, "Chat button clicked");
                    Intent intent = new Intent(this, AdminChatActivity.class);
                    startActivity(intent);
                } catch (Exception e) {
                    Log.e(TAG, "Error opening AdminChatActivity", e);
                    Toast.makeText(this, "Error opening chat: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        }

        // Activity button - show activity log
        if (btnNavActivity != null) {
            btnNavActivity.setOnClickListener(v -> {
                try {
                    Log.d(TAG, "Activity button clicked");
                    Intent intent = new Intent(this, ActivityHistoryActivity.class);
                    startActivity(intent);
                } catch (Exception e) {
                    Log.e(TAG, "Error opening Activity history", e);
                    Toast.makeText(this, "Error opening activity: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    /**
     * Show activity log dialog
     */
    private void showActivityLogDialog() {
        startActivity(new Intent(this, ActivityHistoryActivity.class));
    }

    /**
     * TEMPORARY METHOD: Deletes all data related to "Ishwar" from the database
     * This includes users, appointments, and prescriptions
     */
    private void deleteAllIshwarData() {
        Log.d(TAG, "Starting deletion of all Ishwar-related data...");

        // Delete users with "Ishwar" in name (case-insensitive)
        db.collection("users")
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    // Use array to make it effectively final for lambda
                    final int[] deletedCount = { 0 };
                    List<com.google.android.gms.tasks.Task<Void>> deleteTasks = new ArrayList<>();

                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        String name = doc.getString("name");
                        String email = doc.getString("email");
                        String uid = doc.getId();

                        // Check if name or email contains "ishwar" (case-insensitive)
                        if ((name != null && name.toLowerCase().contains("ishwar")) ||
                                (email != null && email.toLowerCase().contains("ishwar"))) {
                            Log.d(TAG, "Found Ishwar-related user: " + name + " (" + email + ") - UID: " + uid);

                            // Delete user document
                            deleteTasks.add(doc.getReference().delete());

                            // Delete related appointments
                            db.collection("appointments")
                                    .whereEqualTo("doctorId", uid)
                                    .get()
                                    .addOnSuccessListener(appointmentsSnapshot -> {
                                        for (QueryDocumentSnapshot appointmentDoc : appointmentsSnapshot) {
                                            appointmentDoc.getReference().delete();
                                        }
                                    });

                            db.collection("appointments")
                                    .whereEqualTo("patientId", uid)
                                    .get()
                                    .addOnSuccessListener(appointmentsSnapshot -> {
                                        for (QueryDocumentSnapshot appointmentDoc : appointmentsSnapshot) {
                                            appointmentDoc.getReference().delete();
                                        }
                                    });

                            // Delete related prescriptions
                            db.collection("prescriptions")
                                    .whereEqualTo("doctorId", uid)
                                    .get()
                                    .addOnSuccessListener(prescriptionsSnapshot -> {
                                        for (QueryDocumentSnapshot prescriptionDoc : prescriptionsSnapshot) {
                                            prescriptionDoc.getReference().delete();
                                        }
                                    });

                            db.collection("prescriptions")
                                    .whereEqualTo("patientId", uid)
                                    .get()
                                    .addOnSuccessListener(prescriptionsSnapshot -> {
                                        for (QueryDocumentSnapshot prescriptionDoc : prescriptionsSnapshot) {
                                            prescriptionDoc.getReference().delete();
                                        }
                                    });

                            deletedCount[0]++;
                        }
                    }

                    if (deleteTasks.isEmpty()) {
                        Toast.makeText(this, "No Ishwar-related data found", Toast.LENGTH_SHORT).show();
                        Log.d(TAG, "No Ishwar-related users found");
                    } else {
                        final int finalCount = deletedCount[0]; // Capture for lambda
                        com.google.android.gms.tasks.Tasks.whenAll(deleteTasks)
                                .addOnSuccessListener(v -> {
                                    Toast.makeText(this,
                                            "Deleted " + finalCount + " Ishwar-related user(s) and all related data",
                                            Toast.LENGTH_LONG).show();
                                    Log.d(TAG, "Successfully deleted " + finalCount + " Ishwar-related users");
                                    // Reload the current tab
                                    loadUsers(activeTab);
                                })
                                .addOnFailureListener(e -> {
                                    Toast.makeText(this, "Error deleting some data: " + e.getMessage(),
                                            Toast.LENGTH_LONG).show();
                                    Log.e(TAG, "Error deleting Ishwar-related data", e);
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Error searching for Ishwar data: " + e.getMessage(), Toast.LENGTH_LONG)
                            .show();
                    Log.e(TAG, "Error querying users for Ishwar deletion", e);
                });
    }

    /**
     * Loads admin name and profile photo from Firestore
     */
    private void loadAdminProfile() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            return;
        }

        db.collection("users").document(user.getUid())
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot != null && documentSnapshot.exists()) {
                        String adminName = documentSnapshot.getString("name");
                        if (adminName == null || adminName.isEmpty()) {
                            adminName = user.getEmail();
                        }
                        // Update admin name
                        if (tvAdminName != null) {
                            tvAdminName.setText(adminName);
                        }

                        // Load Cloudinary profile image URL from Firestore
                        String profileImageUrl = documentSnapshot.getString("profileImageUrl");
                        if (!TextUtils.isEmpty(profileImageUrl) && ivProfilePhoto != null) {
                            // Load image from Cloudinary URL using Glide
                            Glide.with(AdminDashboardActivity.this)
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
                        if (tvAdminName != null) {
                            tvAdminName.setText(user.getEmail());
                        }
                        if (ivProfilePhoto != null) {
                            ivProfilePhoto.setImageResource(R.mipmap.ic_launcher_round);
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    // Fallback on error
                    if (tvAdminName != null) {
                        tvAdminName.setText(user.getEmail());
                    }
                    if (ivProfilePhoto != null) {
                        ivProfilePhoto.setImageResource(R.mipmap.ic_launcher_round);
                    }
                });
    }

    /**
     * When admin taps a doctor or pharmacy row, open that user's dashboard
     * (doctor dashboard or pharmacy dashboard) in "admin view" mode.
     */
    private void openUserDashboardAsAdmin(java.util.Map<String, Object> userData) {
        if (userData == null) return;

        String uid = (String) userData.get("uid");
        String role = (String) userData.get("role");

        if (uid == null || role == null) return;

        try {
            if ("DOCTOR".equalsIgnoreCase(role)) {
                // Open DoctorDashboardActivity, telling it which doctor to display
                android.content.Intent intent = new android.content.Intent(this, DoctorDashboardActivity.class);
                intent.putExtra("adminViewDoctorId", uid);
                startActivity(intent);
            } else if ("PHARMACY".equalsIgnoreCase(role)) {
                // Open PharmacyDashboardActivity, telling it which pharmacy to display
                android.content.Intent intent = new android.content.Intent(this, PharmacyDashboardActivity.class);
                intent.putExtra("adminViewPharmacyId", uid);
                startActivity(intent);
            }
        } catch (Exception e) {
            android.util.Log.e(TAG, "Error opening user dashboard as admin", e);
            Toast.makeText(this, "Error opening dashboard: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Reload profile data when returning from EditProfileActivity
        loadAdminProfile();
        // Refresh patient count
        loadPatientCount();
        // Check for unread messages when returning to dashboard
        checkUnreadMessages();
        // Update red dot on "Doctors on Leave" when coming back
        updateLeaveBadge();
    }

    /**
     * Loads total number of registered patients and updates the small stat card.
     */
    private void loadPatientCount() {
        if (db == null || tvPatientCount == null) return;

        db.collection("users")
                .whereEqualTo("role", "PATIENT")
                .get()
                .addOnSuccessListener(snap -> {
                    int count = snap != null ? snap.size() : 0;
                    tvPatientCount.setText(String.valueOf(count));
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading patient count", e);
                });
    }
    
    /**
     * Checks for unread admin messages and updates the badge
     */
    private void checkUnreadMessages() {
        try {
            TextView tvMessageBadge = findViewById(R.id.tvMessageBadge);
            if (tvMessageBadge == null) {
                Log.w(TAG, "tvMessageBadge not found in layout");
                return;
            }
            
            if (db == null) {
                Log.w(TAG, "Firestore instance is null");
                return;
            }
            
            db.collection("adminMessages")
                    .whereEqualTo("read", false)
                    .get()
                    .addOnSuccessListener(queryDocumentSnapshots -> {
                        try {
                            int unreadCount = queryDocumentSnapshots != null ? queryDocumentSnapshots.size() : 0;
                            TextView badge = findViewById(R.id.tvMessageBadge);
                            if (badge != null) {
                                if (unreadCount > 0) {
                                    badge.setVisibility(View.VISIBLE);
                                    // Show count, but limit display for very large numbers
                                    if (unreadCount > 99) {
                                        badge.setText("99+");
                                    } else {
                                        badge.setText(String.valueOf(unreadCount));
                                    }
                                    Log.d(TAG, "Badge updated with count: " + unreadCount);
                                } else {
                                    badge.setVisibility(View.GONE);
                                    Log.d(TAG, "No unread messages, badge hidden");
                                }
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error updating message badge", e);
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error checking unread messages", e);
                        // Don't show error to user, just log it
                    });
        } catch (Exception e) {
            Log.e(TAG, "Error in checkUnreadMessages", e);
        }
    }

    /**
     * Switches between Doctor and Pharmacy tabs
     */
    private void switchTab(String tab) {
        activeTab = tab;
        updateTabUI();
        loadUsers(tab);
    }

    /**
     * Updates the visual state of tabs
     */
    private void updateTabUI() {
        if (tvTabDoctor == null || tvTabPharmacy == null || viewTabIndicator == null) {
            return;
        }

        if ("DOCTOR".equals(activeTab)) {
            // Highlight Doctor tab
            tvTabDoctor.setTypeface(null, android.graphics.Typeface.BOLD);
            tvTabDoctor.setTextColor(getResources().getColor(R.color.ml_orange_600, null));
            tvTabPharmacy.setTypeface(null, android.graphics.Typeface.NORMAL);
            tvTabPharmacy.setTextColor(getResources().getColor(R.color.ml_text_secondary, null));

            // Move indicator to Doctor tab
            viewTabIndicator.post(() -> {
                int width = tvTabDoctor.getWidth();
                int start = tvTabDoctor.getLeft();
                android.view.ViewGroup.LayoutParams params = viewTabIndicator.getLayoutParams();
                params.width = width;
                viewTabIndicator.setLayoutParams(params);
                ((android.view.ViewGroup.MarginLayoutParams) params).leftMargin = start;
                viewTabIndicator.setLayoutParams(params);
            });
        } else {
            // Highlight Pharmacy tab
            tvTabPharmacy.setTypeface(null, android.graphics.Typeface.BOLD);
            tvTabPharmacy.setTextColor(getResources().getColor(R.color.ml_orange_600, null));
            tvTabDoctor.setTypeface(null, android.graphics.Typeface.NORMAL);
            tvTabDoctor.setTextColor(getResources().getColor(R.color.ml_text_secondary, null));

            // Move indicator to Pharmacy tab
            viewTabIndicator.post(() -> {
                int width = tvTabPharmacy.getWidth();
                int start = tvTabPharmacy.getLeft();
                android.view.ViewGroup.LayoutParams params = viewTabIndicator.getLayoutParams();
                params.width = width;
                viewTabIndicator.setLayoutParams(params);
                ((android.view.ViewGroup.MarginLayoutParams) params).leftMargin = start;
                viewTabIndicator.setLayoutParams(params);
            });
        }
    }

    /**
     * Loads users from Firestore based on role
     */
    private void loadUsers(String role) {
        db.collection("users")
                .whereEqualTo("role", role)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        List<Map<String, Object>> users = new ArrayList<>();
                        for (QueryDocumentSnapshot document : task.getResult()) {
                            Map<String, Object> userData = document.getData();
                            userData.put("uid", document.getId());
                            users.add(userData);
                        }
                        adapter.setUsers(users);

                        Log.d(TAG, "Loaded " + users.size() + " " + role + " users");
                    } else {
                        Log.e(TAG, "Error loading users", task.getException());
                        Toast.makeText(this, "Error loading users", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    /**
     * Shows confirmation dialog before deleting a user
     */
    private void showDeleteConfirmation(String uid, String name, String role) {
        new AlertDialog.Builder(this)
                .setTitle("Delete " + role)
                .setMessage("Are you sure you want to delete " + (name != null ? name : "this user") + "?")
                .setPositiveButton("Delete", (dialog, which) -> deleteUser(uid, role))
                .setNegativeButton("Cancel", null)
                .show();
    }

    /**
     * Deletes both Firestore document and all related data
     */
    private void deleteUser(String uid, String role) {
        if (uid == null || uid.isEmpty()) {
            Toast.makeText(this, "Invalid user ID", Toast.LENGTH_SHORT).show();
            return;
        }

        // Delete Firestore document
        db.collection("users").document(uid).delete()
                .addOnSuccessListener(v -> {
                    Log.d(TAG, "Firestore document deleted: " + uid);

                    // Delete all related data (appointments, prescriptions, etc.)
                    deleteUserRelatedData(uid, role);

                    Toast.makeText(this, role + " deleted successfully. Email can be reused.", Toast.LENGTH_LONG)
                            .show();

                    // Remove from list immediately
                    adapter.removeUser(uid);

                    // Note: Firebase Auth user cannot be deleted from client-side
                    // However, since we check Firestore first in createAccount, the email can be
                    // reused
                    Log.d(TAG, "User " + uid + " deleted from Firestore. Email can be reused.");

                    // Log the activity - get user name before deletion if possible
                    db.collection("users").document(uid).get()
                            .addOnSuccessListener(doc -> {
                                String userName = "Unknown";
                                String userEmail = "";
                                if (doc != null && doc.exists()) {
                                    Map<String, Object> userData = doc.getData();
                                    if (userData != null) {
                                        userName = (String) userData.get("name");
                                        userEmail = (String) userData.get("email");
                                        if (userName == null) userName = "Unknown";
                                        if (userEmail == null) userEmail = "";
                                    }
                                }
                                logActivity("Deleted " + role, "Deleted " + role.toLowerCase() + ": " + userName + (userEmail.isEmpty() ? "" : " (" + userEmail + ")"));
                            })
                            .addOnFailureListener(e -> {
                                // Fallback if we can't get user details
                                logActivity("Deleted " + role, "Deleted " + role.toLowerCase() + " with ID: " + uid);
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error deleting user", e);
                    Toast.makeText(this, "Error deleting user: " + e.getMessage(), Toast.LENGTH_LONG).show();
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

    /**
     * Deletes all related data for a user (appointments, prescriptions, etc.)
     * This ensures complete deletion from the database
     */
    private void deleteUserRelatedData(String uid, String role) {
        if ("DOCTOR".equals(role)) {
            // Delete doctor's appointments
            db.collection("appointments")
                    .whereEqualTo("doctorId", uid)
                    .get()
                    .addOnSuccessListener(querySnapshot -> {
                        int count = querySnapshot.size();
                        if (count > 0) {
                            List<com.google.android.gms.tasks.Task<Void>> deleteTasks = new ArrayList<>();
                            for (QueryDocumentSnapshot doc : querySnapshot) {
                                deleteTasks.add(doc.getReference().delete());
                            }
                            // Wait for all deletions to complete
                            com.google.android.gms.tasks.Tasks.whenAll(deleteTasks)
                                    .addOnSuccessListener(v -> {
                                        Log.d(TAG,
                                                "Successfully deleted " + count + " appointments for doctor: " + uid);
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e(TAG, "Error deleting some appointments for doctor: " + uid, e);
                                    });
                        } else {
                            Log.d(TAG, "No appointments found for doctor: " + uid);
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error querying appointments for doctor: " + uid, e);
                    });

            // Delete doctor's prescriptions
            db.collection("prescriptions")
                    .whereEqualTo("doctorId", uid)
                    .get()
                    .addOnSuccessListener(querySnapshot -> {
                        int count = querySnapshot.size();
                        if (count > 0) {
                            List<com.google.android.gms.tasks.Task<Void>> deleteTasks = new ArrayList<>();
                            for (QueryDocumentSnapshot doc : querySnapshot) {
                                deleteTasks.add(doc.getReference().delete());
                            }
                            // Wait for all deletions to complete
                            com.google.android.gms.tasks.Tasks.whenAll(deleteTasks)
                                    .addOnSuccessListener(v -> {
                                        Log.d(TAG,
                                                "Successfully deleted " + count + " prescriptions for doctor: " + uid);
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e(TAG, "Error deleting some prescriptions for doctor: " + uid, e);
                                    });
                        } else {
                            Log.d(TAG, "No prescriptions found for doctor: " + uid);
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error querying prescriptions for doctor: " + uid, e);
                    });
        } else if ("PHARMACY".equals(role)) {
            // Delete pharmacy's prescriptions
            db.collection("prescriptions")
                    .whereEqualTo("pharmacyId", uid)
                    .get()
                    .addOnSuccessListener(querySnapshot -> {
                        int count = querySnapshot.size();
                        if (count > 0) {
                            List<com.google.android.gms.tasks.Task<Void>> deleteTasks = new ArrayList<>();
                            for (QueryDocumentSnapshot doc : querySnapshot) {
                                deleteTasks.add(doc.getReference().delete());
                            }
                            // Wait for all deletions to complete
                            com.google.android.gms.tasks.Tasks.whenAll(deleteTasks)
                                    .addOnSuccessListener(v -> {
                                        Log.d(TAG, "Successfully deleted " + count + " prescriptions for pharmacy: "
                                                + uid);
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e(TAG, "Error deleting some prescriptions for pharmacy: " + uid, e);
                                    });
                        } else {
                            Log.d(TAG, "No prescriptions found for pharmacy: " + uid);
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error querying prescriptions for pharmacy: " + uid, e);
                    });
        } else if ("PATIENT".equals(role)) {
            // Delete patient's appointments
            db.collection("appointments")
                    .whereEqualTo("patientId", uid)
                    .get()
                    .addOnSuccessListener(querySnapshot -> {
                        int count = querySnapshot.size();
                        if (count > 0) {
                            List<com.google.android.gms.tasks.Task<Void>> deleteTasks = new ArrayList<>();
                            for (QueryDocumentSnapshot doc : querySnapshot) {
                                deleteTasks.add(doc.getReference().delete());
                            }
                            com.google.android.gms.tasks.Tasks.whenAll(deleteTasks)
                                    .addOnSuccessListener(v -> {
                                        Log.d(TAG,
                                                "Successfully deleted " + count + " appointments for patient: " + uid);
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e(TAG, "Error deleting some appointments for patient: " + uid, e);
                                    });
                        }
                    });

            // Delete patient's prescriptions
            db.collection("prescriptions")
                    .whereEqualTo("patientId", uid)
                    .get()
                    .addOnSuccessListener(querySnapshot -> {
                        int count = querySnapshot.size();
                        if (count > 0) {
                            List<com.google.android.gms.tasks.Task<Void>> deleteTasks = new ArrayList<>();
                            for (QueryDocumentSnapshot doc : querySnapshot) {
                                deleteTasks.add(doc.getReference().delete());
                            }
                            com.google.android.gms.tasks.Tasks.whenAll(deleteTasks)
                                    .addOnSuccessListener(v -> {
                                        Log.d(TAG,
                                                "Successfully deleted " + count + " prescriptions for patient: " + uid);
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e(TAG, "Error deleting some prescriptions for patient: " + uid, e);
                                    });
                        }
                    });
        }
    }

    /**
     * Shows dialog to edit a user (Doctor or Pharmacy)
     */
    private void showEditUserDialog(Map<String, Object> userData) {
        String role = (String) userData.get("role");
        if ("DOCTOR".equals(role)) {
            showEditDoctorDialog(userData);
        } else if ("PHARMACY".equals(role)) {
            showEditPharmacyDialog(userData);
        }
    }

    /**
     * Shows dialog to edit a Doctor account
     */
    private void showEditDoctorDialog(Map<String, Object> userData) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(""); // Title is now in the layout

        // Create custom view with input fields
        android.view.View dialogView = getLayoutInflater().inflate(R.layout.dialog_create_account, null);
        builder.setView(dialogView);

        // Set dialog title
        TextView tvDialogTitle = dialogView.findViewById(R.id.tvDialogTitle);
        if (tvDialogTitle != null) {
            tvDialogTitle.setText("Edit Doctor Account");
        }

        String uid = (String) userData.get("uid");
        String currentName = (String) userData.get("name");
        String currentEmail = (String) userData.get("email");
        String currentSpecialist = (String) userData.get("specialist");
        String currentAddressLine1 = (String) userData.get("addressLine1");
        String currentAddressLine2 = (String) userData.get("addressLine2");
        String currentCity = (String) userData.get("city");
        String currentState = (String) userData.get("state");
        String currentCountry = (String) userData.get("country");
        String currentZipCode = (String) userData.get("zipCode");
        @SuppressWarnings("unchecked")
        java.util.List<String> currentAvailabilityDays = (java.util.List<String>) userData.get("availabilityDays");
        @SuppressWarnings("unchecked")
        java.util.Map<String, String> currentAvailabilitySchedule = (java.util.Map<String, String>) userData.get("availabilitySchedule");

        // Extract title and name from current name (e.g., "Mr. John Doe (Cardiologist)"
        // -> "Mr." and "John Doe")
        String title = "Mr.";
        String nameWithoutTitle = currentName != null ? currentName : "";
        if (nameWithoutTitle.startsWith("Mr. ")) {
            title = "Mr.";
            nameWithoutTitle = nameWithoutTitle.substring(4);
        } else if (nameWithoutTitle.startsWith("Mrs. ")) {
            title = "Mrs.";
            nameWithoutTitle = nameWithoutTitle.substring(5);
        }
        // Remove specialist from name if present
        if (nameWithoutTitle.contains(" (")) {
            nameWithoutTitle = nameWithoutTitle.substring(0, nameWithoutTitle.indexOf(" ("));
        }

        // Setup Title Spinner (Mr./Mrs.) for Doctor accounts
        android.widget.Spinner spTitle = dialogView.findViewById(R.id.spTitle);
        spTitle.setVisibility(View.VISIBLE);
        String[] titles = { "Mr.", "Mrs." };
        android.widget.ArrayAdapter<String> titleAdapter = new android.widget.ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, titles);
        titleAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spTitle.setAdapter(titleAdapter);
        int titleIndex = "Mrs.".equals(title) ? 1 : 0;
        spTitle.setSelection(titleIndex);

        // Setup Specialist Spinner for Doctor accounts
        android.widget.Spinner spSpecialist = dialogView.findViewById(R.id.spSpecialist);
        spSpecialist.setVisibility(View.VISIBLE);

        // Create specialist items with descriptions
        List<com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem> specialistItems = new ArrayList<>();
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Cardiologist", "Heart problems", "Heart & Blood"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Hematologist", "Blood disorders", "Heart & Blood"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Neurologist", "Brain, nerves, seizures, headaches", "Brain & Nerves"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Neurosurgeon", "Brain or spine surgery", "Brain & Nerves"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Orthopedic Surgeon", "Bones, joints, fractures", "Bones & Muscles"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Rheumatologist", "Arthritis, autoimmune joint problems", "Bones & Muscles"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Pulmonologist", "Breathing problems, asthma, COPD", "Lungs"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Gastroenterologist", "Stomach, intestines, liver problems", "Stomach & Digestive System"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Endocrinologist", "Diabetes, thyroid problems, hormones", "Hormones & Metabolism"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Nephrologist", "Kidney problems", "Kidneys & Urine"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Urologist", "Urinary tract and male reproductive system", "Kidneys & Urine"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "OB/GYN", "Pregnancy, childbirth, female reproductive health", "Pregnancy & Women's Health"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Ophthalmologist", "Eye diseases and surgery", "Eyes"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Optometrist", "Vision tests, glasses (not a medical doctor but eye care)", "Eyes"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "ENT (Otolaryngologist)", "Sinus, throat, hearing problems", "Ear, Nose, Throat"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Dermatologist", "Skin, hair, nails", "Skin & Hair"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Oncologist", "Cancer treatment", "Cancer"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Psychiatrist", "Mental health; can prescribe medication", "Mental Health"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Psychologist", "Therapy (not a medical doctor)", "Mental Health"));

        com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter specialistAdapter = new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter(
                this, specialistItems);
        spSpecialist.setAdapter(specialistAdapter);
        // Set current specialist if exists
        if (currentSpecialist != null && !currentSpecialist.isEmpty()) {
            for (int i = 0; i < specialistItems.size(); i++) {
                if (specialistItems.get(i).name.equals(currentSpecialist)) {
                    spSpecialist.setSelection(i);
                    break;
                }
            }
        }

        android.widget.EditText etName = dialogView.findViewById(R.id.etName);
        android.widget.EditText etEmail = dialogView.findViewById(R.id.etEmail);
        android.widget.EditText etPassword = dialogView.findViewById(R.id.etPassword);
        android.widget.EditText etConfirmPassword = dialogView.findViewById(R.id.etConfirmPassword);
        android.widget.EditText etAddressLine1 = dialogView.findViewById(R.id.etAddressLine1);
        android.widget.EditText etAddressLine2 = dialogView.findViewById(R.id.etAddressLine2);
        android.widget.EditText etCity = dialogView.findViewById(R.id.etCity);
        android.widget.EditText etState = dialogView.findViewById(R.id.etState);
        android.widget.EditText etCountry = dialogView.findViewById(R.id.etCountry);
        android.widget.EditText etZipCode = dialogView.findViewById(R.id.etZipCode);

        // Availability controls (pharmacy can also have schedule)
        android.widget.CheckBox cbMon = dialogView.findViewById(R.id.cbMon);
        android.widget.CheckBox cbTue = dialogView.findViewById(R.id.cbTue);
        android.widget.CheckBox cbWed = dialogView.findViewById(R.id.cbWed);
        android.widget.CheckBox cbThu = dialogView.findViewById(R.id.cbThu);
        android.widget.CheckBox cbFri = dialogView.findViewById(R.id.cbFri);
        android.widget.CheckBox cbSat = dialogView.findViewById(R.id.cbSat);
        android.widget.CheckBox cbSun = dialogView.findViewById(R.id.cbSun);

        android.widget.EditText etMonStart = dialogView.findViewById(R.id.etMonStart);
        android.widget.EditText etMonEnd = dialogView.findViewById(R.id.etMonEnd);
        android.widget.EditText etTueStart = dialogView.findViewById(R.id.etTueStart);
        android.widget.EditText etTueEnd = dialogView.findViewById(R.id.etTueEnd);
        android.widget.EditText etWedStart = dialogView.findViewById(R.id.etWedStart);
        android.widget.EditText etWedEnd = dialogView.findViewById(R.id.etWedEnd);
        android.widget.EditText etThuStart = dialogView.findViewById(R.id.etThuStart);
        android.widget.EditText etThuEnd = dialogView.findViewById(R.id.etThuEnd);
        android.widget.EditText etFriStart = dialogView.findViewById(R.id.etFriStart);
        android.widget.EditText etFriEnd = dialogView.findViewById(R.id.etFriEnd);
        android.widget.EditText etSatStart = dialogView.findViewById(R.id.etSatStart);
        android.widget.EditText etSatEnd = dialogView.findViewById(R.id.etSatEnd);
        android.widget.EditText etSunStart = dialogView.findViewById(R.id.etSunStart);
        android.widget.EditText etSunEnd = dialogView.findViewById(R.id.etSunEnd);

        // Pre-fill fields with current data
        if (etName != null)
            etName.setText(nameWithoutTitle);
        if (etEmail != null) {
            etEmail.setText(currentEmail);
            etEmail.setEnabled(false); // Email cannot be changed
        }
        if (etPassword != null) {
            etPassword.setHint("Leave blank to keep current password");
            etPassword.setText("");
        }
        if (etConfirmPassword != null) {
            etConfirmPassword.setHint("Leave blank to keep current password");
            etConfirmPassword.setText("");
        }
        if (etAddressLine1 != null)
            etAddressLine1.setText(currentAddressLine1);
        if (etAddressLine2 != null)
            etAddressLine2.setText(currentAddressLine2 != null ? currentAddressLine2 : "");
        if (etCity != null)
            etCity.setText(currentCity);
        if (etState != null)
            etState.setText(currentState != null ? currentState : "");
        if (etCountry != null)
            etCountry.setText(currentCountry);
        if (etZipCode != null)
            etZipCode.setText(currentZipCode);

        // Pre-fill availability from existing data, if any
        if (currentAvailabilityDays != null && !currentAvailabilityDays.isEmpty()) {
            prefillAvailabilityDay(cbMon, etMonStart, etMonEnd, "MONDAY", currentAvailabilityDays, currentAvailabilitySchedule);
            prefillAvailabilityDay(cbTue, etTueStart, etTueEnd, "TUESDAY", currentAvailabilityDays, currentAvailabilitySchedule);
            prefillAvailabilityDay(cbWed, etWedStart, etWedEnd, "WEDNESDAY", currentAvailabilityDays, currentAvailabilitySchedule);
            prefillAvailabilityDay(cbThu, etThuStart, etThuEnd, "THURSDAY", currentAvailabilityDays, currentAvailabilitySchedule);
            prefillAvailabilityDay(cbFri, etFriStart, etFriEnd, "FRIDAY", currentAvailabilityDays, currentAvailabilitySchedule);
            prefillAvailabilityDay(cbSat, etSatStart, etSatEnd, "SATURDAY", currentAvailabilityDays, currentAvailabilitySchedule);
            prefillAvailabilityDay(cbSun, etSunStart, etSunEnd, "SUNDAY", currentAvailabilityDays, currentAvailabilitySchedule);
        }

        // Map button for address selection
        ImageButton btnSelectAddressFromMap = dialogView.findViewById(R.id.btnSelectAddressFromMap);
        if (btnSelectAddressFromMap != null) {
            btnSelectAddressFromMap.setOnClickListener(v -> {
                // Build a simple query from existing fields
                String query = "";
                openMapSelector(query);
            });
        }

        // Text "Select Address from map" clickable
        TextView tvSelectFromMap = dialogView.findViewById(R.id.tvSelectFromMap);
        if (tvSelectFromMap != null) {
            tvSelectFromMap.setOnClickListener(v -> {
                // Build a simple query from existing fields
                String query = "";
                openMapSelector(query);
            });
        }

        // Password toggle functionality
        ImageButton btnTogglePassword = dialogView.findViewById(R.id.btnTogglePassword);
        boolean[] isPasswordVisible = { false };
        if (btnTogglePassword != null && etConfirmPassword != null) {
            btnTogglePassword.setOnClickListener(v -> {
                if (isPasswordVisible[0]) {
                    // Hide password
                    etConfirmPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                    btnTogglePassword.setImageResource(android.R.drawable.ic_menu_view);
                } else {
                    // Show password
                    etConfirmPassword
                            .setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
                    btnTogglePassword.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
                }
                isPasswordVisible[0] = !isPasswordVisible[0];
                etConfirmPassword.setSelection(etConfirmPassword.getText().length());
            });
        }

        builder.setPositiveButton("Update Account", (dialog, which) -> {
            String selectedTitle = spTitle.getSelectedItem().toString();
            com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem selectedSpecialist = (com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem) spSpecialist
                    .getSelectedItem();
            String specialist = selectedSpecialist != null ? selectedSpecialist.name : "";
            String name = etName.getText().toString().trim();
            // Combine title with name (e.g., "Mr. John Doe")
            String fullName = selectedTitle + " " + name;

            String password = etPassword.getText().toString().trim();
            String confirmPassword = etConfirmPassword.getText().toString().trim();
            String addressLine1 = etAddressLine1.getText().toString().trim();
            String addressLine2 = etAddressLine2.getText().toString().trim();
            String city = etCity.getText().toString().trim();
            String state = etState.getText().toString().trim();
            String country = etCountry.getText().toString().trim();
            String zipCode = etZipCode.getText().toString().trim();

            java.util.List<String> availabilityDays = new java.util.ArrayList<>();
            java.util.Map<String, String> availabilitySchedule = new java.util.HashMap<>();

            addAvailabilityForDay(cbMon, etMonStart, etMonEnd, "MONDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbTue, etTueStart, etTueEnd, "TUESDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbWed, etWedStart, etWedEnd, "WEDNESDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbThu, etThuStart, etThuEnd, "THURSDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbFri, etFriStart, etFriEnd, "FRIDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbSat, etSatStart, etSatEnd, "SATURDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbSun, etSunStart, etSunEnd, "SUNDAY",
                    "11:00 AM", "5:00 PM", availabilityDays, availabilitySchedule);

            // Validate (password is optional for edit)
            if (validateEditInput(name, addressLine1, city, state, country, zipCode, password, confirmPassword)) {
                updateAccount(uid, fullName, currentEmail, password, "DOCTOR", specialist, addressLine1, addressLine2,
                        city, state, country, zipCode, availabilityDays, availabilitySchedule);
            }
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    /**
     * Shows dialog to edit a Pharmacy account
     */
    private void showEditPharmacyDialog(Map<String, Object> userData) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(""); // Title is now in the layout

        // Create custom view with input fields
        android.view.View dialogView = getLayoutInflater().inflate(R.layout.dialog_create_account, null);
        builder.setView(dialogView);

        // Set dialog title
        TextView tvDialogTitle = dialogView.findViewById(R.id.tvDialogTitle);
        if (tvDialogTitle != null) {
            tvDialogTitle.setText("Edit Pharmacy Account");
        }

        String uid = (String) userData.get("uid");
        String currentName = (String) userData.get("name");
        String currentEmail = (String) userData.get("email");
        String currentAddressLine1 = (String) userData.get("addressLine1");
        String currentAddressLine2 = (String) userData.get("addressLine2");
        String currentCity = (String) userData.get("city");
        String currentState = (String) userData.get("state");
        String currentCountry = (String) userData.get("country");
        String currentZipCode = (String) userData.get("zipCode");
        @SuppressWarnings("unchecked")
        java.util.List<String> currentAvailabilityDays = (java.util.List<String>) userData.get("availabilityDays");
        @SuppressWarnings("unchecked")
        java.util.Map<String, String> currentAvailabilitySchedule = (java.util.Map<String, String>) userData.get("availabilitySchedule");

        // Hide Title and Specialist Spinners for Pharmacy accounts
        android.widget.Spinner spTitle = dialogView.findViewById(R.id.spTitle);
        spTitle.setVisibility(View.GONE);
        android.widget.Spinner spSpecialist = dialogView.findViewById(R.id.spSpecialist);
        spSpecialist.setVisibility(View.GONE);

        android.widget.EditText etName = dialogView.findViewById(R.id.etName);
        android.widget.EditText etEmail = dialogView.findViewById(R.id.etEmail);
        android.widget.EditText etPassword = dialogView.findViewById(R.id.etPassword);
        android.widget.EditText etConfirmPassword = dialogView.findViewById(R.id.etConfirmPassword);
        android.widget.EditText etAddressLine1 = dialogView.findViewById(R.id.etAddressLine1);
        android.widget.EditText etAddressLine2 = dialogView.findViewById(R.id.etAddressLine2);
        android.widget.EditText etCity = dialogView.findViewById(R.id.etCity);
        android.widget.EditText etState = dialogView.findViewById(R.id.etState);
        android.widget.EditText etCountry = dialogView.findViewById(R.id.etCountry);
        android.widget.EditText etZipCode = dialogView.findViewById(R.id.etZipCode);

        // Availability controls for pharmacy edit
        android.widget.CheckBox cbMon = dialogView.findViewById(R.id.cbMon);
        android.widget.CheckBox cbTue = dialogView.findViewById(R.id.cbTue);
        android.widget.CheckBox cbWed = dialogView.findViewById(R.id.cbWed);
        android.widget.CheckBox cbThu = dialogView.findViewById(R.id.cbThu);
        android.widget.CheckBox cbFri = dialogView.findViewById(R.id.cbFri);
        android.widget.CheckBox cbSat = dialogView.findViewById(R.id.cbSat);
        android.widget.CheckBox cbSun = dialogView.findViewById(R.id.cbSun);

        android.widget.EditText etMonStart = dialogView.findViewById(R.id.etMonStart);
        android.widget.EditText etMonEnd = dialogView.findViewById(R.id.etMonEnd);
        android.widget.EditText etTueStart = dialogView.findViewById(R.id.etTueStart);
        android.widget.EditText etTueEnd = dialogView.findViewById(R.id.etTueEnd);
        android.widget.EditText etWedStart = dialogView.findViewById(R.id.etWedStart);
        android.widget.EditText etWedEnd = dialogView.findViewById(R.id.etWedEnd);
        android.widget.EditText etThuStart = dialogView.findViewById(R.id.etThuStart);
        android.widget.EditText etThuEnd = dialogView.findViewById(R.id.etThuEnd);
        android.widget.EditText etFriStart = dialogView.findViewById(R.id.etFriStart);
        android.widget.EditText etFriEnd = dialogView.findViewById(R.id.etFriEnd);
        android.widget.EditText etSatStart = dialogView.findViewById(R.id.etSatStart);
        android.widget.EditText etSatEnd = dialogView.findViewById(R.id.etSatEnd);
        android.widget.EditText etSunStart = dialogView.findViewById(R.id.etSunStart);
        android.widget.EditText etSunEnd = dialogView.findViewById(R.id.etSunEnd);

        // Pre-fill fields with current data
        if (etName != null)
            etName.setText(currentName);
        if (etEmail != null) {
            etEmail.setText(currentEmail);
            etEmail.setEnabled(false); // Email cannot be changed
        }
        if (etPassword != null) {
            etPassword.setHint("Leave blank to keep current password");
            etPassword.setText("");
        }
        if (etConfirmPassword != null) {
            etConfirmPassword.setHint("Leave blank to keep current password");
            etConfirmPassword.setText("");
        }
        if (etAddressLine1 != null)
            etAddressLine1.setText(currentAddressLine1);
        if (etAddressLine2 != null)
            etAddressLine2.setText(currentAddressLine2 != null ? currentAddressLine2 : "");
        if (etCity != null)
            etCity.setText(currentCity);
        if (etState != null)
            etState.setText(currentState != null ? currentState : "");
        if (etCountry != null)
            etCountry.setText(currentCountry);
        if (etZipCode != null)
            etZipCode.setText(currentZipCode);

        // Pre-fill availability from existing data, if any
        if (currentAvailabilityDays != null && !currentAvailabilityDays.isEmpty()) {
            prefillAvailabilityDay(cbMon, etMonStart, etMonEnd, "MONDAY", currentAvailabilityDays, currentAvailabilitySchedule);
            prefillAvailabilityDay(cbTue, etTueStart, etTueEnd, "TUESDAY", currentAvailabilityDays, currentAvailabilitySchedule);
            prefillAvailabilityDay(cbWed, etWedStart, etWedEnd, "WEDNESDAY", currentAvailabilityDays, currentAvailabilitySchedule);
            prefillAvailabilityDay(cbThu, etThuStart, etThuEnd, "THURSDAY", currentAvailabilityDays, currentAvailabilitySchedule);
            prefillAvailabilityDay(cbFri, etFriStart, etFriEnd, "FRIDAY", currentAvailabilityDays, currentAvailabilitySchedule);
            prefillAvailabilityDay(cbSat, etSatStart, etSatEnd, "SATURDAY", currentAvailabilityDays, currentAvailabilitySchedule);
            prefillAvailabilityDay(cbSun, etSunStart, etSunEnd, "SUNDAY", currentAvailabilityDays, currentAvailabilitySchedule);
        }

        // Map button for address selection
        ImageButton btnSelectAddressFromMap = dialogView.findViewById(R.id.btnSelectAddressFromMap);
        if (btnSelectAddressFromMap != null) {
            btnSelectAddressFromMap.setOnClickListener(v -> {
                // Build a simple query from existing fields
                String query = "";
                openMapSelector(query);
            });
        }

        // Text "Select Address from map" clickable
        TextView tvSelectFromMap = dialogView.findViewById(R.id.tvSelectFromMap);
        if (tvSelectFromMap != null) {
            tvSelectFromMap.setOnClickListener(v -> {
                // Build a simple query from existing fields
                String query = "";
                openMapSelector(query);
            });
        }

        // Hide password toggle for pharmacy
        ImageButton btnTogglePassword = dialogView.findViewById(R.id.btnTogglePassword);
        if (btnTogglePassword != null) {
            btnTogglePassword.setVisibility(View.GONE);
        }

        builder.setPositiveButton("Update Account", (dialog, which) -> {
            String name = etName.getText().toString().trim();
            String password = etPassword.getText().toString().trim();
            String confirmPassword = etConfirmPassword.getText().toString().trim();
            String addressLine1 = etAddressLine1.getText().toString().trim();
            String addressLine2 = etAddressLine2.getText().toString().trim();
            String city = etCity.getText().toString().trim();
            String state = etState.getText().toString().trim();
            String country = etCountry.getText().toString().trim();
            String zipCode = etZipCode.getText().toString().trim();

            // Gather updated availability
            java.util.List<String> availabilityDays = new java.util.ArrayList<>();
            java.util.Map<String, String> availabilitySchedule = new java.util.HashMap<>();
            addAvailabilityForDay(cbMon, etMonStart, etMonEnd, "MONDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbTue, etTueStart, etTueEnd, "TUESDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbWed, etWedStart, etWedEnd, "WEDNESDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbThu, etThuStart, etThuEnd, "THURSDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbFri, etFriStart, etFriEnd, "FRIDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbSat, etSatStart, etSatEnd, "SATURDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbSun, etSunStart, etSunEnd, "SUNDAY",
                    "11:00 AM", "5:00 PM", availabilityDays, availabilitySchedule);

            // Validate (password is optional for edit)
            if (validateEditInput(name, addressLine1, city, state, country, zipCode, password, confirmPassword)) {
                updateAccount(uid, name, currentEmail, password, "PHARMACY", "", addressLine1, addressLine2, city,
                        state, country, zipCode, availabilityDays, availabilitySchedule);
            }
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    /**
     * Shows dialog to create a Doctor account
     */
    private void showCreateDoctorDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(""); // Title is now in the layout

        // Create custom view with input fields
        android.view.View dialogView = getLayoutInflater().inflate(R.layout.dialog_create_account, null);
        builder.setView(dialogView);

        // Set dialog title
        TextView tvDialogTitle = dialogView.findViewById(R.id.tvDialogTitle);
        if (tvDialogTitle != null) {
            tvDialogTitle.setText("Create Doctor Account");
        }

        // Setup Title Spinner (Mr./Mrs.) for Doctor accounts
        android.widget.Spinner spTitle = dialogView.findViewById(R.id.spTitle);
        spTitle.setVisibility(View.VISIBLE);
        String[] titles = { "Mr.", "Mrs." };
        android.widget.ArrayAdapter<String> titleAdapter = new android.widget.ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, titles);
        titleAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spTitle.setAdapter(titleAdapter);
        spTitle.setSelection(0); // Default to "Mr."

        // Setup Specialist Spinner for Doctor accounts
        android.widget.Spinner spSpecialist = dialogView.findViewById(R.id.spSpecialist);
        spSpecialist.setVisibility(View.VISIBLE);

        // Create specialist items with descriptions
        List<com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem> specialistItems = new ArrayList<>();
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Cardiologist", "Heart problems", "Heart & Blood"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Hematologist", "Blood disorders", "Heart & Blood"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Neurologist", "Brain, nerves, seizures, headaches", "Brain & Nerves"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Neurosurgeon", "Brain or spine surgery", "Brain & Nerves"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Orthopedic Surgeon", "Bones, joints, fractures", "Bones & Muscles"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Rheumatologist", "Arthritis, autoimmune joint problems", "Bones & Muscles"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Pulmonologist", "Breathing problems, asthma, COPD", "Lungs"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Gastroenterologist", "Stomach, intestines, liver problems", "Stomach & Digestive System"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Endocrinologist", "Diabetes, thyroid problems, hormones", "Hormones & Metabolism"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Nephrologist", "Kidney problems", "Kidneys & Urine"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Urologist", "Urinary tract and male reproductive system", "Kidneys & Urine"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "OB/GYN", "Pregnancy, childbirth, female reproductive health", "Pregnancy & Women's Health"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Ophthalmologist", "Eye diseases and surgery", "Eyes"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Optometrist", "Vision tests, glasses (not a medical doctor but eye care)", "Eyes"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "ENT (Otolaryngologist)", "Sinus, throat, hearing problems", "Ear, Nose, Throat"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Dermatologist", "Skin, hair, nails", "Skin & Hair"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Oncologist", "Cancer treatment", "Cancer"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Psychiatrist", "Mental health; can prescribe medication", "Mental Health"));
        specialistItems.add(new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem(
                "Psychologist", "Therapy (not a medical doctor)", "Mental Health"));

        com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter specialistAdapter = new com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter(
                this, specialistItems);
        spSpecialist.setAdapter(specialistAdapter);
        spSpecialist.setSelection(0); // Default to first specialist

        android.widget.EditText etName = dialogView.findViewById(R.id.etName);
        android.widget.EditText etEmail = dialogView.findViewById(R.id.etEmail);
        android.widget.EditText etPassword = dialogView.findViewById(R.id.etPassword);
        android.widget.EditText etConfirmPassword = dialogView.findViewById(R.id.etConfirmPassword);
        android.widget.EditText etAddressLine1 = dialogView.findViewById(R.id.etAddressLine1);
        android.widget.EditText etAddressLine2 = dialogView.findViewById(R.id.etAddressLine2);
        android.widget.EditText etCity = dialogView.findViewById(R.id.etCity);
        android.widget.EditText etState = dialogView.findViewById(R.id.etState);
        android.widget.EditText etCountry = dialogView.findViewById(R.id.etCountry);
        android.widget.EditText etZipCode = dialogView.findViewById(R.id.etZipCode);

        // Availability checkboxes (days of week) and time fields
        android.widget.CheckBox cbMon = dialogView.findViewById(R.id.cbMon);
        android.widget.CheckBox cbTue = dialogView.findViewById(R.id.cbTue);
        android.widget.CheckBox cbWed = dialogView.findViewById(R.id.cbWed);
        android.widget.CheckBox cbThu = dialogView.findViewById(R.id.cbThu);
        android.widget.CheckBox cbFri = dialogView.findViewById(R.id.cbFri);
        android.widget.CheckBox cbSat = dialogView.findViewById(R.id.cbSat);
        android.widget.CheckBox cbSun = dialogView.findViewById(R.id.cbSun);

        android.widget.EditText etMonStart = dialogView.findViewById(R.id.etMonStart);
        android.widget.EditText etMonEnd = dialogView.findViewById(R.id.etMonEnd);
        android.widget.EditText etTueStart = dialogView.findViewById(R.id.etTueStart);
        android.widget.EditText etTueEnd = dialogView.findViewById(R.id.etTueEnd);
        android.widget.EditText etWedStart = dialogView.findViewById(R.id.etWedStart);
        android.widget.EditText etWedEnd = dialogView.findViewById(R.id.etWedEnd);
        android.widget.EditText etThuStart = dialogView.findViewById(R.id.etThuStart);
        android.widget.EditText etThuEnd = dialogView.findViewById(R.id.etThuEnd);
        android.widget.EditText etFriStart = dialogView.findViewById(R.id.etFriStart);
        android.widget.EditText etFriEnd = dialogView.findViewById(R.id.etFriEnd);
        android.widget.EditText etSatStart = dialogView.findViewById(R.id.etSatStart);
        android.widget.EditText etSatEnd = dialogView.findViewById(R.id.etSatEnd);
        android.widget.EditText etSunStart = dialogView.findViewById(R.id.etSunStart);
        android.widget.EditText etSunEnd = dialogView.findViewById(R.id.etSunEnd);

        // Map button for address selection
        ImageButton btnSelectAddressFromMap = dialogView.findViewById(R.id.btnSelectAddressFromMap);
        if (btnSelectAddressFromMap != null) {
            btnSelectAddressFromMap.setOnClickListener(v -> {
                // Build a simple query from existing fields
                String query = "";
                openMapSelector(query);
            });
        }

        // Text "Select Address from map" clickable
        TextView tvSelectFromMap = dialogView.findViewById(R.id.tvSelectFromMap);
        if (tvSelectFromMap != null) {
            tvSelectFromMap.setOnClickListener(v -> {
                // Build a simple query from existing fields
                String query = "";
                openMapSelector(query);
            });
        }

        // Password toggle functionality
        ImageButton btnTogglePassword = dialogView.findViewById(R.id.btnTogglePassword);
        boolean[] isPasswordVisible = { false };
        if (btnTogglePassword != null && etConfirmPassword != null) {
            btnTogglePassword.setOnClickListener(v -> {
                if (isPasswordVisible[0]) {
                    // Hide password
                    etConfirmPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                    btnTogglePassword.setImageResource(android.R.drawable.ic_menu_view);
                } else {
                    // Show password
                    etConfirmPassword
                            .setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
                    btnTogglePassword.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
                }
                isPasswordVisible[0] = !isPasswordVisible[0];
                etConfirmPassword.setSelection(etConfirmPassword.getText().length());
            });
        }

        builder.setPositiveButton("Create Doctor", (dialog, which) -> {
            String title = spTitle.getSelectedItem().toString();
            com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem selectedSpecialist = (com.app1.makemedicalappointment.adapter.SpecialistSpinnerAdapter.SpecialistItem) spSpecialist
                    .getSelectedItem();
            String specialist = selectedSpecialist != null ? selectedSpecialist.name : "";
            String name = etName.getText().toString().trim();
            // Combine title with name (e.g., "Mr. John Doe")
            String fullName = title + " " + name;

            String email = etEmail.getText().toString().trim();
            String password = etPassword.getText().toString().trim();
            String confirmPassword = etConfirmPassword.getText().toString().trim();
            String addressLine1 = etAddressLine1.getText().toString().trim();
            String addressLine2 = etAddressLine2.getText().toString().trim();
            String city = etCity.getText().toString().trim();
            String state = etState.getText().toString().trim();
            String country = etCountry.getText().toString().trim();
            String zipCode = etZipCode.getText().toString().trim();

            // Collect availability days + per-day time ranges
            java.util.List<String> availabilityDays = new java.util.ArrayList<>();
            java.util.Map<String, String> availabilitySchedule = new java.util.HashMap<>();

            addAvailabilityForDay(cbMon, etMonStart, etMonEnd, "MONDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbTue, etTueStart, etTueEnd, "TUESDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbWed, etWedStart, etWedEnd, "WEDNESDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbThu, etThuStart, etThuEnd, "THURSDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbFri, etFriStart, etFriEnd, "FRIDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbSat, etSatStart, etSatEnd, "SATURDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbSun, etSunStart, etSunEnd, "SUNDAY",
                    "11:00 AM", "5:00 PM", availabilityDays, availabilitySchedule);

            if (validateInput(name, email, password, confirmPassword, addressLine1, city, state, country, zipCode)) {
                createAccount(fullName, email, password, "DOCTOR", specialist, addressLine1, addressLine2, city, state,
                        country, zipCode, availabilityDays, availabilitySchedule);
            }
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    /**
     * Shows dialog to create a Pharmacy account
     */
    private void showCreatePharmacyDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(""); // Title is now in the layout

        // Create custom view with input fields
        android.view.View dialogView = getLayoutInflater().inflate(R.layout.dialog_create_account, null);
        builder.setView(dialogView);

        // Set dialog title
        TextView tvDialogTitle = dialogView.findViewById(R.id.tvDialogTitle);
        if (tvDialogTitle != null) {
            tvDialogTitle.setText("Create Pharmacy Account");
        }

        // Hide Title and Specialist Spinners for Pharmacy accounts
        android.widget.Spinner spTitle = dialogView.findViewById(R.id.spTitle);
        spTitle.setVisibility(View.GONE);
        android.widget.Spinner spSpecialist = dialogView.findViewById(R.id.spSpecialist);
        spSpecialist.setVisibility(View.GONE);

        android.widget.EditText etName = dialogView.findViewById(R.id.etName);
        android.widget.EditText etEmail = dialogView.findViewById(R.id.etEmail);
        android.widget.EditText etPassword = dialogView.findViewById(R.id.etPassword);
        android.widget.EditText etConfirmPassword = dialogView.findViewById(R.id.etConfirmPassword);
        android.widget.EditText etAddressLine1 = dialogView.findViewById(R.id.etAddressLine1);
        android.widget.EditText etAddressLine2 = dialogView.findViewById(R.id.etAddressLine2);
        android.widget.EditText etCity = dialogView.findViewById(R.id.etCity);
        android.widget.EditText etState = dialogView.findViewById(R.id.etState);
        android.widget.EditText etCountry = dialogView.findViewById(R.id.etCountry);
        android.widget.EditText etZipCode = dialogView.findViewById(R.id.etZipCode);

        // Availability controls for new pharmacy
        android.widget.CheckBox cbMon = dialogView.findViewById(R.id.cbMon);
        android.widget.CheckBox cbTue = dialogView.findViewById(R.id.cbTue);
        android.widget.CheckBox cbWed = dialogView.findViewById(R.id.cbWed);
        android.widget.CheckBox cbThu = dialogView.findViewById(R.id.cbThu);
        android.widget.CheckBox cbFri = dialogView.findViewById(R.id.cbFri);
        android.widget.CheckBox cbSat = dialogView.findViewById(R.id.cbSat);
        android.widget.CheckBox cbSun = dialogView.findViewById(R.id.cbSun);

        android.widget.EditText etMonStart = dialogView.findViewById(R.id.etMonStart);
        android.widget.EditText etMonEnd = dialogView.findViewById(R.id.etMonEnd);
        android.widget.EditText etTueStart = dialogView.findViewById(R.id.etTueStart);
        android.widget.EditText etTueEnd = dialogView.findViewById(R.id.etTueEnd);
        android.widget.EditText etWedStart = dialogView.findViewById(R.id.etWedStart);
        android.widget.EditText etWedEnd = dialogView.findViewById(R.id.etWedEnd);
        android.widget.EditText etThuStart = dialogView.findViewById(R.id.etThuStart);
        android.widget.EditText etThuEnd = dialogView.findViewById(R.id.etThuEnd);
        android.widget.EditText etFriStart = dialogView.findViewById(R.id.etFriStart);
        android.widget.EditText etFriEnd = dialogView.findViewById(R.id.etFriEnd);
        android.widget.EditText etSatStart = dialogView.findViewById(R.id.etSatStart);
        android.widget.EditText etSatEnd = dialogView.findViewById(R.id.etSatEnd);
        android.widget.EditText etSunStart = dialogView.findViewById(R.id.etSunStart);
        android.widget.EditText etSunEnd = dialogView.findViewById(R.id.etSunEnd);

        // Map button for address selection
        ImageButton btnSelectAddressFromMap = dialogView.findViewById(R.id.btnSelectAddressFromMap);
        if (btnSelectAddressFromMap != null) {
            btnSelectAddressFromMap.setOnClickListener(v -> {
                // Build a simple query from existing fields
                String query = "";
                openMapSelector(query);
            });
        }

        // Text "Select Address from map" clickable
        TextView tvSelectFromMap = dialogView.findViewById(R.id.tvSelectFromMap);
        if (tvSelectFromMap != null) {
            tvSelectFromMap.setOnClickListener(v -> {
                // Build a simple query from existing fields
                String query = "";
                openMapSelector(query);
            });
        }

        // Hide password toggle for pharmacy
        ImageButton btnTogglePassword = dialogView.findViewById(R.id.btnTogglePassword);
        if (btnTogglePassword != null) {
            btnTogglePassword.setVisibility(View.GONE);
        }

        builder.setPositiveButton("Create Account", (dialog, which) -> {
            String name = etName.getText().toString().trim();
            String email = etEmail.getText().toString().trim();
            String password = etPassword.getText().toString().trim();
            String confirmPassword = etConfirmPassword.getText().toString().trim();
            String addressLine1 = etAddressLine1.getText().toString().trim();
            String addressLine2 = etAddressLine2.getText().toString().trim();
            String city = etCity.getText().toString().trim();
            String state = etState.getText().toString().trim();
            String country = etCountry.getText().toString().trim();
            String zipCode = etZipCode.getText().toString().trim();

            // Collect availability (optional) for pharmacy
            java.util.List<String> availabilityDays = new java.util.ArrayList<>();
            java.util.Map<String, String> availabilitySchedule = new java.util.HashMap<>();
            addAvailabilityForDay(cbMon, etMonStart, etMonEnd, "MONDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbTue, etTueStart, etTueEnd, "TUESDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbWed, etWedStart, etWedEnd, "WEDNESDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbThu, etThuStart, etThuEnd, "THURSDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbFri, etFriStart, etFriEnd, "FRIDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbSat, etSatStart, etSatEnd, "SATURDAY",
                    "9:00 AM", "5:30 PM", availabilityDays, availabilitySchedule);
            addAvailabilityForDay(cbSun, etSunStart, etSunEnd, "SUNDAY",
                    "11:00 AM", "5:00 PM", availabilityDays, availabilitySchedule);

            if (validateInput(name, email, password, confirmPassword, addressLine1, city, state, country, zipCode)) {
                createAccount(name, email, password, "PHARMACY", "", addressLine1, addressLine2, city, state, country,
                        zipCode, availabilityDays, availabilitySchedule);
            }
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    /**
     * Validates input fields
     */
    private boolean validateInput(String name, String email, String password, String confirmPassword,
            String addressLine1, String city, String state, String country, String zipCode) {
        if (TextUtils.isEmpty(name)) {
            Toast.makeText(this, "Name is required", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (TextUtils.isEmpty(email) || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "Valid email is required", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (TextUtils.isEmpty(password) || password.length() < 6) {
            Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (TextUtils.isEmpty(confirmPassword)) {
            Toast.makeText(this, "Please confirm your password", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (!password.equals(confirmPassword)) {
            Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (TextUtils.isEmpty(addressLine1)) {
            Toast.makeText(this, "Street address is required", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (TextUtils.isEmpty(city)) {
            Toast.makeText(this, "City is required", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (TextUtils.isEmpty(state)) {
            Toast.makeText(this, "State/Province is required", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (TextUtils.isEmpty(country)) {
            Toast.makeText(this, "Country is required", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (TextUtils.isEmpty(zipCode)) {
            Toast.makeText(this, "ZIP/Postcode is required", Toast.LENGTH_SHORT).show();
            return false;
        }

        return true;
    }

    /**
     * Helper to add a single day's availability (day code + time range) into the
     * lists we persist for the doctor profile.
     */
    private void addAvailabilityForDay(android.widget.CheckBox cbDay,
                                       android.widget.EditText etStart,
                                       android.widget.EditText etEnd,
                                       String dayCode,
                                       String defaultStart,
                                       String defaultEnd,
                                       java.util.List<String> availabilityDays,
                                       java.util.Map<String, String> availabilitySchedule) {
        if (cbDay == null || !cbDay.isChecked()) {
            return;
        }
        availabilityDays.add(dayCode);

        String start = etStart != null ? etStart.getText().toString().trim() : "";
        String end = etEnd != null ? etEnd.getText().toString().trim() : "";

        if (start.isEmpty()) start = defaultStart;
        if (end.isEmpty()) end = defaultEnd;

        availabilitySchedule.put(dayCode, start + " - " + end);
    }

    /**
     * Helper to pre-fill a day's checkbox and time fields from existing data.
     */
    private void prefillAvailabilityDay(android.widget.CheckBox cbDay,
                                        android.widget.EditText etStart,
                                        android.widget.EditText etEnd,
                                        String dayCode,
                                        java.util.List<String> availabilityDays,
                                        java.util.Map<String, String> availabilitySchedule) {
        if (cbDay == null || availabilityDays == null || !availabilityDays.contains(dayCode)) {
            return;
        }
        cbDay.setChecked(true);

        if (availabilitySchedule == null) return;
        String range = availabilitySchedule.get(dayCode);
        if (range == null || range.trim().isEmpty()) return;

        String[] parts = range.split("-");
        String start = parts.length > 0 ? parts[0].trim() : "";
        String end = parts.length > 1 ? parts[1].trim() : "";

        if (etStart != null) etStart.setText(start);
        if (etEnd != null) etEnd.setText(end);
    }

    /**
     * Validates input fields for edit (password is optional)
     */
    private boolean validateEditInput(String name, String addressLine1, String city, String state, String country,
            String zipCode, String password, String confirmPassword) {
        if (TextUtils.isEmpty(name)) {
            Toast.makeText(this, "Name is required", Toast.LENGTH_SHORT).show();
            return false;
        }

        // Password is optional for edit, but if provided, must match and be at least 6
        // characters
        if (!TextUtils.isEmpty(password)) {
            if (password.length() < 6) {
                Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
                return false;
            }
            if (!password.equals(confirmPassword)) {
                Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show();
                return false;
            }
        }

        if (TextUtils.isEmpty(addressLine1)) {
            Toast.makeText(this, "Street address is required", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (TextUtils.isEmpty(city)) {
            Toast.makeText(this, "City is required", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (TextUtils.isEmpty(state)) {
            Toast.makeText(this, "State/Province is required", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (TextUtils.isEmpty(country)) {
            Toast.makeText(this, "Country is required", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (TextUtils.isEmpty(zipCode)) {
            Toast.makeText(this, "ZIP/Postcode is required", Toast.LENGTH_SHORT).show();
            return false;
        }

        return true;
    }

    /**
     * Updates an existing user account in Firestore
     */
    private void updateAccount(String uid, String name, String email, String password, String role, String specialist,
            String addressLine1, String addressLine2, String city, String state, String country, String zipCode,
            java.util.List<String> availabilityDays, java.util.Map<String, String> availabilitySchedule) {
        Log.d(TAG, "Updating " + role + " account: " + email);

        // Build full address string
        StringBuilder addressBuilder = new StringBuilder();
        addressBuilder.append(addressLine1);
        if (!TextUtils.isEmpty(addressLine2)) {
            addressBuilder.append(", ").append(addressLine2);
        }
        addressBuilder.append(", ").append(city);
        if (!TextUtils.isEmpty(state)) {
            addressBuilder.append(", ").append(state);
        }
        addressBuilder.append(", ").append(country);
        addressBuilder.append(" ").append(zipCode);
        String fullAddress = addressBuilder.toString();

        // Update Firestore document
        Map<String, Object> updateData = new HashMap<>();
        // Store name with specialist in brackets for doctors
        if ("DOCTOR".equals(role) && !TextUtils.isEmpty(specialist)) {
            updateData.put("name", name + " (" + specialist + ")");
            updateData.put("specialist", specialist);
        } else {
            updateData.put("name", name);
        }
        // Address fields
        updateData.put("addressLine1", addressLine1);
        updateData.put("addressLine2", addressLine2 != null ? addressLine2 : "");
        updateData.put("city", city);
        updateData.put("state", state != null ? state : "");
        updateData.put("country", country);
        updateData.put("zipCode", zipCode);
        updateData.put("address", fullAddress); // Full address for easy display

        // For doctors and pharmacies, also update availability if provided
        if ("DOCTOR".equals(role) || "PHARMACY".equals(role)) {
            if (availabilityDays != null) {
                updateData.put("availabilityDays", availabilityDays);
            }
            if (availabilitySchedule != null) {
                updateData.put("availabilitySchedule", availabilitySchedule);
            }
        }

        db.collection("users").document(uid).update(updateData)
                .addOnSuccessListener(v -> {
                    Log.d(TAG, role + " account updated successfully: " + uid);
                    Toast.makeText(this, role + " account updated successfully", Toast.LENGTH_LONG).show();

                    // Log activity
                    String displayName = "DOCTOR".equals(role) && !TextUtils.isEmpty(specialist) 
                            ? name + " (" + specialist + ")" : name;
                    logActivity("Updated " + role, "Updated " + role.toLowerCase() + " account: " + displayName + " (" + email + ")");

                    // Note: Password update requires Admin SDK or user to be signed in
                    // For now, we'll just update the Firestore data
                    // Password changes should be done by the user themselves through password reset

                    // Refresh the list if the updated role matches active tab
                    if (activeTab.equals(role)) {
                        loadUsers(role);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to update Firestore document", e);
                    Toast.makeText(this, "Error updating account: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    /**
     * Creates a Firebase Authentication user and Firestore document with the
     * specified role
     */
    private void createAccount(String name, String email, String password, String role, String specialist,
            String addressLine1, String addressLine2, String city, String state, String country, String zipCode,
            java.util.List<String> availabilityDays, java.util.Map<String, String> availabilitySchedule) {
        Log.d(TAG, "Creating " + role + " account: " + email);

        // First, check if email already exists in Firestore
        db.collection("users")
                .whereEqualTo("email", email)
                .get()
                .addOnCompleteListener(checkTask -> {
                    if (checkTask.isSuccessful() && !checkTask.getResult().isEmpty()) {
                        // Email exists in Firestore
                        Toast.makeText(this, "Email already registered", Toast.LENGTH_LONG).show();
                        return;
                    }

                    // Email doesn't exist in Firestore, proceed with account creation
                    createAuthUser(name, email, password, role, specialist, addressLine1, addressLine2, city, state,
                            country, zipCode, availabilityDays, availabilitySchedule);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error checking email in Firestore", e);
                    // If check fails, still try to create (might be network issue)
                    createAuthUser(name, email, password, role, specialist, addressLine1, addressLine2, city, state,
                            country, zipCode, availabilityDays, availabilitySchedule);
                });
    }

    /**
     * Creates the Firebase Auth user and Firestore document
     */
    private void createAuthUser(String name, String email, String password, String role, String specialist,
            String addressLine1, String addressLine2, String city, String state, String country, String zipCode,
            java.util.List<String> availabilityDays, java.util.Map<String, String> availabilitySchedule) {
        // CRITICAL: Save current admin user info before creating new account
        // createUserWithEmailAndPassword automatically signs in the new user, which
        // would replace admin session
        FirebaseUser currentAdmin = auth.getCurrentUser();
        if (currentAdmin == null) {
            Toast.makeText(this, "Admin session lost. Please login again.", Toast.LENGTH_LONG).show();
            return;
        }

        String adminEmail = currentAdmin.getEmail();
        String adminPassword = null; // We don't have admin password stored

        // Since we don't have admin password, we'll need to sign out and let admin
        // re-login
        // OR better: Use a different approach - sign out immediately after creating
        // user

        // Create Firebase Authentication user
        auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        var authResult = task.getResult();
                        if (authResult != null && authResult.getUser() != null) {
                            String uid = authResult.getUser().getUid();
                            Log.d(TAG, "Auth user created: " + uid);

                            // Build full address string
                            StringBuilder addressBuilder = new StringBuilder();
                            addressBuilder.append(addressLine1);
                            if (!TextUtils.isEmpty(addressLine2)) {
                                addressBuilder.append(", ").append(addressLine2);
                            }
                            addressBuilder.append(", ").append(city);
                            if (!TextUtils.isEmpty(state)) {
                                addressBuilder.append(", ").append(state);
                            }
                            addressBuilder.append(", ").append(country);
                            addressBuilder.append(" ").append(zipCode);
                            String fullAddress = addressBuilder.toString();

                            // Create Firestore document
                            Map<String, Object> userData = new HashMap<>();
                            userData.put("uid", uid);
                            // Store name with specialist in brackets for doctors
                            if ("DOCTOR".equals(role) && !TextUtils.isEmpty(specialist)) {
                                userData.put("name", name + " (" + specialist + ")");
                                userData.put("specialist", specialist);
                            } else {
                                userData.put("name", name);
                            }
                            userData.put("email", email);
                            userData.put("role", role);
                            userData.put("createdAt", System.currentTimeMillis());
                            userData.put("phone", "");
                            // Address fields
                            userData.put("addressLine1", addressLine1);
                            userData.put("addressLine2", addressLine2 != null ? addressLine2 : "");
                            userData.put("city", city);
                            userData.put("state", state != null ? state : "");
                            userData.put("country", country);
                            userData.put("zipCode", zipCode);
                            userData.put("address", fullAddress); // Full address for easy display

                            // Save availability details (for doctors and pharmacies)
                            if ("DOCTOR".equals(role) || "PHARMACY".equals(role)) {
                                if (availabilityDays != null && !availabilityDays.isEmpty()) {
                                    userData.put("availabilityDays", availabilityDays);
                                }
                                if (availabilitySchedule != null && !availabilitySchedule.isEmpty()) {
                                    userData.put("availabilitySchedule", availabilitySchedule);
                                }
                            }

                            db.collection("users").document(uid).set(userData)
                                    .addOnSuccessListener(v -> {
                                        Log.d(TAG, role + " account created successfully: " + uid);

                                        // Log activity
                                        String displayName = "DOCTOR".equals(role) && !TextUtils.isEmpty(specialist) 
                                                ? name + " (" + specialist + ")" : name;
                                        logActivity("Created " + role, "Created " + role.toLowerCase() + " account: " + displayName + " (" + email + ")");

                                        // CRITICAL FIX: Sign out the newly created user immediately
                                        // createUserWithEmailAndPassword automatically signs in the new user
                                        // We need to sign out and restore admin session
                                        auth.signOut();

                                        // Try to restore admin session using stored email
                                        // Since we don't have password, we'll use a different approach:
                                        // Use Firebase's getCurrentUser() token or re-authenticate
                                        // For now, the best client-side solution is to show a message
                                        // and let admin know they need to re-login

                                        // Actually, let's try a better approach:
                                        // After signOut, check if we can use Firebase's persistence
                                        // But that won't work because we signed out

                                        // The real solution requires Firebase Admin SDK (server-side)
                                        // For client-side workaround, we'll show a message

                                        String message = role
                                                + " account created successfully!\nPlease login again as admin to continue.";
                                        Toast.makeText(this, message, Toast.LENGTH_LONG).show();

                                        // Refresh the list after a delay to allow Firestore to update
                                        // But first we need admin to be logged in
                                        Log.d(TAG, "Account created. Admin needs to re-login.");

                                        // Show a dialog with instructions
                                        new AlertDialog.Builder(this)
                                                .setTitle("Account Created")
                                                .setMessage(role
                                                        + " account created successfully!\n\nYou have been signed out. Please login again as admin (admin@medlink.com) to continue managing accounts.")
                                                .setPositiveButton("Go to Login", (dialog, which) -> {
                                                    finish();
                                                    startActivity(new Intent(this, LoginActivity.class));
                                                })
                                                .setCancelable(false)
                                                .show();
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e(TAG, "Failed to create Firestore document", e);

                                        // Even if Firestore save fails, sign out the new user
                                        auth.signOut();

                                        Toast.makeText(this,
                                                "Error: " + e.getMessage() + "\nPlease login as admin again.",
                                                Toast.LENGTH_LONG).show();

                                        // Go back to login
                                        finish();
                                        startActivity(new Intent(this, LoginActivity.class));
                                    });
                        } else {
                            Toast.makeText(this, "Account creation returned null", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        Exception e = task.getException();
                        String errorMsg = "Failed to create account";
                        if (e != null) {
                            if (e instanceof com.google.firebase.auth.FirebaseAuthException) {
                                String errorCode = ((com.google.firebase.auth.FirebaseAuthException) e).getErrorCode();
                                if ("ERROR_EMAIL_ALREADY_IN_USE".equals(errorCode)) {
                                    // Email exists in Auth but not in Firestore - this is an orphaned account
                                    // Try to delete the orphaned Auth account by checking Firestore again
                                    errorMsg = "Email is already in use. The previous account may not have been fully deleted. Please contact support or use a different email.";
                                    Log.w(TAG, "Orphaned Auth account detected for email: " + email);
                                } else {
                                    errorMsg = "Error: " + errorCode;
                                }
                            } else {
                                errorMsg = "Error: " + e.getMessage();
                            }
                        }
                        Toast.makeText(this, errorMsg, Toast.LENGTH_LONG).show();
                        Log.e(TAG, "Account creation failed", e);
                    }
                });
    }

    /**
     * Opens map selector with fallback options
     */
    private void openMapSelector(String query) {
        try {
            // Build the geo URI - use simple format that works with all map apps
            String geoUriString;
            if (query != null && !query.isEmpty() && !query.trim().isEmpty()) {
                geoUriString = "geo:0,0?q=" + Uri.encode(query);
            } else {
                // Empty query - just open maps at default location
                geoUriString = "geo:0,0";
            }
            Uri gmmIntentUri = Uri.parse(geoUriString);

            // 1) Try to show chooser directly - this will work if ANY map app is installed
            Intent geoIntent = new Intent(Intent.ACTION_VIEW, gmmIntentUri);
            Intent chooser = Intent.createChooser(geoIntent, "Select a map app");

            try {
                startActivity(chooser);
                return; // Success!
            } catch (android.content.ActivityNotFoundException e1) {
                // Chooser failed, try direct Google Maps
            }

            // 2) Try Google Maps directly with package name
            Intent googleMapsIntent = new Intent(Intent.ACTION_VIEW, gmmIntentUri);
            googleMapsIntent.setPackage("com.google.android.apps.maps");
            try {
                startActivity(googleMapsIntent);
                return; // Success!
            } catch (android.content.ActivityNotFoundException e2) {
                // Google Maps not found, try URL
            }

            // 3) Try Google Maps with URL scheme
            String mapsUrl;
            if (query != null && !query.isEmpty() && !query.trim().isEmpty()) {
                mapsUrl = "https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query);
            } else {
                mapsUrl = "https://www.google.com/maps";
            }
            Uri urlUri = Uri.parse(mapsUrl);

            Intent urlIntent = new Intent(Intent.ACTION_VIEW, urlUri);
            urlIntent.setPackage("com.google.android.apps.maps");
            try {
                startActivity(urlIntent);
                return; // Success!
            } catch (android.content.ActivityNotFoundException e3) {
                // Try browser
            }

            // 4) Try any browser with Google Maps URL
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, urlUri);
            try {
                startActivity(browserIntent);
                return; // Success!
            } catch (android.content.ActivityNotFoundException e4) {
                // Nothing works
            }

            // 5) If absolutely nothing works
            Toast.makeText(this, "No Maps app detected. Install Google Maps.", Toast.LENGTH_LONG).show();

        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Unable to open maps: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void showDoctorsOnLeaveDialog() {
        // Load pending leave requests (4th+ leaves that need admin approval)
        db.collection("leaves")
                .whereEqualTo("status", "PENDING")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Map<String, Object>> pendingLeaves = new ArrayList<>();
                    if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                        for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                            Map<String, Object> leaveData = doc.getData();
                            Boolean requiresApproval = (Boolean) leaveData.get("requiresAdminApproval");
                            // Only show leaves that require admin approval (4th+)
                            if (requiresApproval != null && requiresApproval) {
                                leaveData.put("leaveId", doc.getId());
                                pendingLeaves.add(leaveData);
                            }
                        }
                    }

                    if (pendingLeaves.isEmpty()) {
                        Toast.makeText(this, "No pending leave requests", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    // Show dialog with list of pending leave requests
                    showPendingLeaveRequestsDialog(pendingLeaves);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading pending leaves", e);
                    Toast.makeText(this, "Error loading pending leaves: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    /**
     * Shows or hides the red dot on the "Doctors on Leave" button.
     * Visible when there is at least one pending leave that requires admin approval.
     */
    private void updateLeaveBadge() {
        if (viewLeaveBadge == null) {
            return;
        }

        try {
            db.collection("leaves")
                    .whereEqualTo("status", "PENDING")
                    .get()
                    .addOnSuccessListener(queryDocumentSnapshots -> {
                        boolean hasPending = false;
                        if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                            for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                                Map<String, Object> leaveData = doc.getData();
                                if (leaveData == null) continue;
                                Boolean requiresApproval = (Boolean) leaveData.get("requiresAdminApproval");
                                if (requiresApproval != null && requiresApproval) {
                                    hasPending = true;
                                    break;
                                }
                            }
                        }

                        viewLeaveBadge.setVisibility(hasPending ? View.VISIBLE : View.GONE);
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error updating leave badge", e);
                        // On error, hide badge to avoid confusion
                        viewLeaveBadge.setVisibility(View.GONE);
                    });
        } catch (Exception e) {
            Log.e(TAG, "Exception updating leave badge", e);
            viewLeaveBadge.setVisibility(View.GONE);
        }
    }

    private void showPendingLeaveRequestsDialog(List<Map<String, Object>> pendingLeaves) {
        android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1);

        for (Map<String, Object> leave : pendingLeaves) {
            String doctorName = (String) leave.get("doctorName");
            Long leaveDate = (Long) leave.get("leaveDate");
            String dateStr = leaveDate != null
                    ? new java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
                            .format(new java.util.Date(leaveDate))
                    : "Unknown date";
            adapter.add(doctorName + " - " + dateStr);
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Pending Leave Requests");
        builder.setAdapter(adapter, (dialog, which) -> {
            Map<String, Object> selectedLeave = pendingLeaves.get(which);
            showLeaveApprovalDialog(selectedLeave);
        });
        builder.setNegativeButton("Close", null);
        builder.show();
    }

    private void showLeaveApprovalDialog(Map<String, Object> leaveData) {
        String doctorName = (String) leaveData.get("doctorName");
        String doctorId = (String) leaveData.get("doctorId");
        String leaveId = (String) leaveData.get("leaveId");
        String reason = (String) leaveData.get("reason");
        Long leaveDate = (Long) leaveData.get("leaveDate");
        String dateStr = leaveDate != null
                ? new java.text.SimpleDateFormat("EEEE, MMM dd, yyyy", java.util.Locale.getDefault())
                        .format(new java.util.Date(leaveDate))
                : "Unknown date";

        String message = "Doctor: " + doctorName + "\n" +
                "Date: " + dateStr + "\n" +
                "Reason: " + (reason != null ? reason : "No reason provided");

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Leave Request");
        builder.setMessage(message);
        builder.setPositiveButton("Approve", (dialog, which) -> {
            approveLeave(leaveId, doctorId, doctorName, leaveData);
        });
        builder.setNeutralButton("Send Message", (dialog, which) -> {
            showSendMessageDialog(leaveData);
        });
        builder.setNegativeButton("Decline", (dialog, which) -> {
            declineLeave(leaveId, doctorId, doctorName, leaveData);
        });
        builder.show();
    }

    private void approveLeave(String leaveId, String doctorId, String doctorName, Map<String, Object> leaveData) {
        // Update leave status to APPROVED
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "APPROVED");
        updates.put("approvedAt", System.currentTimeMillis());
        updates.put("approvedBy", "Admin");

        db.collection("leaves")
                .document(leaveId)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Leave approved", Toast.LENGTH_SHORT).show();

                    // Log activity
                    logActivity("Approved Leave Request", "Approved leave request for " + (doctorName != null ? doctorName : "doctor"));

                    // Send notification message to doctor
                    Map<String, Object> messageData = new HashMap<>();
                    messageData.put("doctorId", doctorId);
                    messageData.put("doctorName", doctorName);
                    messageData.put("message", "Your leave request has been approved.");
                    messageData.put("read", false);
                    messageData.put("sentAt", System.currentTimeMillis());
                    messageData.put("leaveId", leaveId);
                    messageData.put("messageType", "LEAVE_APPROVED");

                    db.collection("leaveMessages")
                            .add(messageData)
                            .addOnFailureListener(e -> {
                                Log.e(TAG, "Error sending approval message", e);
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error approving leave", e);
                    Toast.makeText(this, "Failed to approve leave: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void declineLeave(String leaveId, String doctorId, String doctorName, Map<String, Object> leaveData) {
        // Show dialog to enter decline reason
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_send_message, null);
        EditText etMessage = dialogView.findViewById(R.id.etMessage);
        etMessage.setHint("Enter reason for decline (optional)");

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Decline Leave Request");
        builder.setView(dialogView);
        builder.setPositiveButton("Decline", (dialog, which) -> {
            String declineReason = etMessage.getText().toString().trim();

            // Update leave status to DECLINED
            Map<String, Object> updates = new HashMap<>();
            updates.put("status", "DECLINED");
            updates.put("declinedAt", System.currentTimeMillis());
            updates.put("declinedBy", "Admin");
            if (!declineReason.isEmpty()) {
                updates.put("declineReason", declineReason);
            }

            db.collection("leaves")
                    .document(leaveId)
                    .update(updates)
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(this, "Leave declined", Toast.LENGTH_SHORT).show();

                        // Log activity
                        logActivity("Declined Leave Request", "Declined leave request for " + (doctorName != null ? doctorName : "doctor") + 
                                (declineReason.isEmpty() ? "" : " - Reason: " + declineReason));

                        // Send notification message to doctor
                        Map<String, Object> messageData = new HashMap<>();
                        messageData.put("doctorId", doctorId);
                        messageData.put("doctorName", doctorName);
                        String messageText = "Your leave request has been declined.";
                        if (!declineReason.isEmpty()) {
                            messageText += " Reason: " + declineReason;
                        }
                        messageData.put("message", messageText);
                        messageData.put("read", false);
                        messageData.put("sentAt", System.currentTimeMillis());
                        messageData.put("leaveId", leaveId);
                        messageData.put("messageType", "LEAVE_DECLINED");

                        db.collection("leaveMessages")
                                .add(messageData)
                                .addOnFailureListener(e -> {
                                    Log.e(TAG, "Error sending decline message", e);
                                });
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error declining leave", e);
                        Toast.makeText(this, "Failed to decline leave: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showSendMessageDialog(Map<String, Object> leaveData) {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_send_message, null);
        EditText etMessage = dialogView.findViewById(R.id.etMessage);

        String doctorName = (String) leaveData.get("doctorName");
        String doctorId = (String) leaveData.get("doctorId");

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Send Message to " + doctorName);
        builder.setView(dialogView);
        builder.setPositiveButton("Send", (dialog, which) -> {
            String message = etMessage.getText().toString().trim();
            if (TextUtils.isEmpty(message)) {
                Toast.makeText(this, "Please enter a message", Toast.LENGTH_SHORT).show();
                return;
            }

            // Save message to Firestore
            Map<String, Object> messageData = new HashMap<>();
            messageData.put("doctorId", doctorId);
            messageData.put("doctorName", doctorName);
            messageData.put("message", message);
            messageData.put("read", false);
            messageData.put("sentAt", System.currentTimeMillis());
            messageData.put("leaveId", leaveData.get("leaveId"));

            db.collection("leaveMessages")
                    .add(messageData)
                    .addOnSuccessListener(documentReference -> {
                        Toast.makeText(this, "Message sent successfully", Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error sending message", e);
                        Toast.makeText(this, "Failed to send message: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }
}
