package com.app1.makemedicalappointment;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.adapter.ActivityLogAdapter;
import com.app1.makemedicalappointment.model.ActivityLog;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class ActivityHistoryActivity extends AppCompatActivity {

    private RecyclerView recyclerViewActivity;
    private ActivityLogAdapter adapter;
    private TextView tvEmptyState;
    private ImageView btnBack;
    private FirebaseFirestore db;
    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        recyclerViewActivity = findViewById(R.id.recyclerViewActivity);
        tvEmptyState = findViewById(R.id.tvEmptyState);
        btnBack = findViewById(R.id.btnBack);

        // Setup RecyclerView
        adapter = new ActivityLogAdapter();
        recyclerViewActivity.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewActivity.setAdapter(adapter);

        // Handle delete
        adapter.setOnDeleteClickListener(log -> {
            if (log.getId() != null) {
                db.collection("activity_logs").document(log.getId())
                        .delete()
                        .addOnSuccessListener(aVoid -> {
                            Toast.makeText(this, "Log deleted", Toast.LENGTH_SHORT).show();
                            loadActivityLogs(); // Reload to refresh list
                        })
                        .addOnFailureListener(e -> {
                            Toast.makeText(this, "Error deleting log: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        });
            }
        });

        // Back button
        btnBack.setOnClickListener(v -> finish());

        // Load logs
        loadActivityLogs();
    }

    private void loadActivityLogs() {
        if (auth.getCurrentUser() == null) {
            return;
        }

        db.collection("activity_logs")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<ActivityLog> logs = new ArrayList<>();
                    for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                        ActivityLog log = document.toObject(ActivityLog.class);
                        log.setId(document.getId());
                        logs.add(log);
                    }

                    if (logs.isEmpty()) {
                        tvEmptyState.setVisibility(View.VISIBLE);
                        recyclerViewActivity.setVisibility(View.GONE);
                    } else {
                        tvEmptyState.setVisibility(View.GONE);
                        recyclerViewActivity.setVisibility(View.VISIBLE);
                        adapter.setLogs(logs);
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Error loading logs: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
}
