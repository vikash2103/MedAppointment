package com.app1.makemedicalappointment;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.adapter.AdminMessageAdapter;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AdminMessagesActivity extends AppCompatActivity {

    private static final String TAG = "AdminMessages";
    private RecyclerView recyclerViewMessages;
    private AdminMessageAdapter adapter;
    private TextView tvEmptyState;
    private ImageView btnBack;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        try {
            Log.d(TAG, "AdminMessagesActivity onCreate started");
            setContentView(R.layout.activity_admin_messages);
            Log.d(TAG, "Layout set successfully");

            db = FirebaseFirestore.getInstance();

            recyclerViewMessages = findViewById(R.id.recyclerViewMessages);
            tvEmptyState = findViewById(R.id.tvEmptyState);
            btnBack = findViewById(R.id.btnBack);

            if (recyclerViewMessages == null) {
                Log.e(TAG, "recyclerViewMessages is null!");
                Toast.makeText(this, "Error: RecyclerView not found", Toast.LENGTH_SHORT).show();
                finish();
                return;
            }

            // Setup RecyclerView
            adapter = new AdminMessageAdapter();
            adapter.setOnMessageClickListener(message -> {
                try {
                    // Mark message as read when clicked
                    String messageId = (String) message.get("id");
                    if (messageId != null) {
                        markMessageAsRead(messageId);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error handling message click", e);
                }
            });
            recyclerViewMessages.setLayoutManager(new LinearLayoutManager(this));
            recyclerViewMessages.setAdapter(adapter);
            Log.d(TAG, "RecyclerView setup complete");

            // Back button
            if (btnBack != null) {
                btnBack.setOnClickListener(v -> finish());
            } else {
                Log.w(TAG, "Back button not found");
            }

            // Load messages
            loadMessages();
            Log.d(TAG, "AdminMessagesActivity onCreate completed");
        } catch (Exception e) {
            Log.e(TAG, "Error in onCreate", e);
            e.printStackTrace();
            Toast.makeText(this, "Error loading messages: " + e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void loadMessages() {
        try {
            if (db == null) {
                Log.e(TAG, "Firestore instance is null");
                return;
            }
            
            // Try with orderBy first, fallback to simple query if index is missing
            db.collection("adminMessages")
                    .orderBy("sentAt", Query.Direction.DESCENDING)
                    .get()
                    .addOnSuccessListener(queryDocumentSnapshots -> {
                        processMessages(queryDocumentSnapshots);
                    })
                    .addOnFailureListener(e -> {
                        Log.w(TAG, "Error loading admin messages with orderBy", e);
                        // Fallback: load without orderBy
                        db.collection("adminMessages")
                                .get()
                                .addOnSuccessListener(this::processMessages)
                                .addOnFailureListener(e2 -> {
                                    // Suppress PERMISSION_DENIED toast to avoid spam
                                    String msg = e2.getMessage();
                                    if (msg != null && msg.contains("PERMISSION_DENIED")) {
                                        Log.e(TAG, "Permission denied loading admin messages", e2);
                                    } else {
                                        Toast.makeText(this, "Error loading messages: " + msg, Toast.LENGTH_SHORT).show();
                                    }
                                });
                    });
        } catch (Exception e) {
            Log.e(TAG, "Error in loadMessages", e);
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    private void processMessages(com.google.firebase.firestore.QuerySnapshot queryDocumentSnapshots) {
        try {
            List<Map<String, Object>> messages = new ArrayList<>();
            if (queryDocumentSnapshots != null) {
                for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                    try {
                        Map<String, Object> messageData = document.getData();
                        if (messageData != null) {
                            messageData.put("id", document.getId());
                            messages.add(messageData);
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Error processing document: " + document.getId(), e);
                    }
                }
            }
            
            // Sort by sentAt manually if orderBy failed
            messages.sort((m1, m2) -> {
                Object sentAt1 = m1.get("sentAt");
                Object sentAt2 = m2.get("sentAt");
                if (sentAt1 instanceof Number && sentAt2 instanceof Number) {
                    return Long.compare(((Number) sentAt2).longValue(), ((Number) sentAt1).longValue());
                }
                return 0;
            });

            if (messages.isEmpty()) {
                if (tvEmptyState != null) {
                    tvEmptyState.setVisibility(View.VISIBLE);
                }
                if (recyclerViewMessages != null) {
                    recyclerViewMessages.setVisibility(View.GONE);
                }
            } else {
                if (tvEmptyState != null) {
                    tvEmptyState.setVisibility(View.GONE);
                }
                if (recyclerViewMessages != null) {
                    recyclerViewMessages.setVisibility(View.VISIBLE);
                }
                if (adapter != null) {
                    adapter.setMessages(messages);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error processing messages", e);
            Toast.makeText(this, "Error processing messages: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void markMessageAsRead(String messageId) {
        if (messageId == null || messageId.isEmpty()) {
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("read", true);
        updates.put("readAt", System.currentTimeMillis());

        db.collection("adminMessages").document(messageId)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    // Reload messages to update read status
                    loadMessages();
                    // The badge will be updated when AdminDashboardActivity resumes
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("AdminMessages", "Error marking message as read", e);
                });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Reload messages when returning to this activity
        loadMessages();
    }
    
    @Override
    protected void onPause() {
        super.onPause();
        // Notify AdminDashboardActivity to update badge when leaving
        // This will be handled by AdminDashboardActivity's onResume
    }
}

