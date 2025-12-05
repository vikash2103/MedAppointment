package com.app1.makemedicalappointment;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.adapter.AdminChatUserAdapter;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Admin Chat screen - shows Doctors and Pharmacies lists.
 * Tapping a user opens AdminChatConversationActivity.
 */
public class AdminChatActivity extends AppCompatActivity {

    public static final String EXTRA_TARGET_ID = "EXTRA_TARGET_ID";
    public static final String EXTRA_TARGET_NAME = "EXTRA_TARGET_NAME";
    public static final String EXTRA_TARGET_ROLE = "EXTRA_TARGET_ROLE";

    private TextView tvTabDoctors;
    private TextView tvTabPharmacies;
    private RecyclerView rvDoctors;
    private RecyclerView rvPharmacies;
    private TextView tvEmpty;

    private AdminChatUserAdapter doctorsAdapter;
    private AdminChatUserAdapter pharmaciesAdapter;

    private FirebaseFirestore db;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_chat);

        db = FirebaseFirestore.getInstance();

        tvTabDoctors = findViewById(R.id.tvTabDoctors);
        tvTabPharmacies = findViewById(R.id.tvTabPharmacies);
        rvDoctors = findViewById(R.id.rvDoctors);
        rvPharmacies = findViewById(R.id.rvPharmacies);
        tvEmpty = findViewById(R.id.tvEmpty);

        ImageView btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        doctorsAdapter = new AdminChatUserAdapter();
        pharmaciesAdapter = new AdminChatUserAdapter();

        rvDoctors.setLayoutManager(new LinearLayoutManager(this));
        rvDoctors.setAdapter(doctorsAdapter);
        rvPharmacies.setLayoutManager(new LinearLayoutManager(this));
        rvPharmacies.setAdapter(pharmaciesAdapter);

        doctorsAdapter.setOnUserClickListener(user -> openConversation(user, "DOCTOR"));
        pharmaciesAdapter.setOnUserClickListener(user -> openConversation(user, "PHARMACY"));

        if (tvTabDoctors != null) {
            tvTabDoctors.setOnClickListener(v -> switchTab("DOCTOR"));
        }
        if (tvTabPharmacies != null) {
            tvTabPharmacies.setOnClickListener(v -> switchTab("PHARMACY"));
        }

        switchTab("DOCTOR");
        loadUsers();
    }

    private void switchTab(String tab) {
        boolean showDoctors = "DOCTOR".equals(tab);
        rvDoctors.setVisibility(showDoctors ? View.VISIBLE : View.GONE);
        rvPharmacies.setVisibility(showDoctors ? View.GONE : View.VISIBLE);

        if (tvTabDoctors != null && tvTabPharmacies != null) {
            if (showDoctors) {
                tvTabDoctors.setTextColor(getResources().getColor(R.color.ml_orange_600, getTheme()));
                tvTabPharmacies.setTextColor(getResources().getColor(R.color.ml_text_secondary, getTheme()));
            } else {
                tvTabPharmacies.setTextColor(getResources().getColor(R.color.ml_orange_600, getTheme()));
                tvTabDoctors.setTextColor(getResources().getColor(R.color.ml_text_secondary, getTheme()));
            }
        }

        updateEmptyState();
    }

    private void loadUsers() {
        db.collection("users")
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<Map<String, Object>> doctors = new ArrayList<>();
                    List<Map<String, Object>> pharmacies = new ArrayList<>();

                    if (snapshot != null && !snapshot.isEmpty()) {
                        for (QueryDocumentSnapshot doc : snapshot) {
                            Map<String, Object> data = doc.getData();
                            if (data == null) continue;
                            String role = (String) data.get("role");
                            if (!"DOCTOR".equals(role) && !"PHARMACY".equals(role)) continue;

                            Map<String, Object> item = new HashMap<>(data);
                            item.put("uid", doc.getId());

                            if ("DOCTOR".equals(role)) {
                                doctors.add(item);
                            } else if ("PHARMACY".equals(role)) {
                                pharmacies.add(item);
                            }
                        }
                    }

                    doctorsAdapter.submitList(doctors);
                    pharmaciesAdapter.submitList(pharmacies);
                    updateEmptyState();
                })
                .addOnFailureListener(e -> updateEmptyState());
    }

    private void updateEmptyState() {
        if (tvEmpty == null) return;
        boolean doctorsVisible = rvDoctors.getVisibility() == View.VISIBLE;
        boolean isEmpty = doctorsVisible
                ? doctorsAdapter.getItemCount() == 0
                : pharmaciesAdapter.getItemCount() == 0;
        tvEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
    }

    private void openConversation(Map<String, Object> user, String role) {
        String uid = (String) user.get("uid");
        String name = (String) user.get("name");
        Intent intent = new Intent(this, AdminChatConversationActivity.class);
        intent.putExtra(EXTRA_TARGET_ID, uid);
        intent.putExtra(EXTRA_TARGET_NAME, name);
        intent.putExtra(EXTRA_TARGET_ROLE, role);
        startActivity(intent);
    }
}


