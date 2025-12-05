package com.app1.makemedicalappointment;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.app1.makemedicalappointment.adapter.PharmacySelectAdapter;
import com.app1.makemedicalappointment.databinding.ActivitySelectPharmacyBinding;
import com.app1.makemedicalappointment.model.PharmacyModel;
import com.bumptech.glide.Glide;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class SelectPharmacyActivity extends AppCompatActivity {

    public static final String EXTRA_PHARMACY_ID = "EXTRA_PHARMACY_ID";
    public static final String EXTRA_PHARMACY_NAME = "EXTRA_PHARMACY_NAME";
    public static final String EXTRA_PHARMACY_ADDRESS = "EXTRA_PHARMACY_ADDRESS";

    private ActivitySelectPharmacyBinding binding;
    private FirebaseFirestore db;
    private PharmacySelectAdapter adapter;
    
    // Appointment data passed from BookAppointmentActivity
    private String doctorId;
    private String doctorName;
    private String doctorSpecialization;
    private String doctorAddress;
    private String reason;
    private Long selectedAvailabilityMillis;
    private String selectedDayLabel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySelectPharmacyBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        db = FirebaseFirestore.getInstance();

        // Get appointment data from intent
        doctorId = getIntent().getStringExtra(BookAppointmentActivity.EXTRA_DOCTOR_ID);
        doctorName = getIntent().getStringExtra(BookAppointmentActivity.EXTRA_DOCTOR_NAME);
        doctorSpecialization = getIntent().getStringExtra(BookAppointmentActivity.EXTRA_DOCTOR_SPECIALIZATION);
        doctorAddress = getIntent().getStringExtra(BookAppointmentActivity.EXTRA_DOCTOR_ADDRESS);
        reason = getIntent().getStringExtra(BookAppointmentActivity.EXTRA_REASON);
        selectedAvailabilityMillis = getIntent().getLongExtra(BookAppointmentActivity.EXTRA_AVAILABILITY_MILLIS, -1);
        if (selectedAvailabilityMillis == -1) {
            selectedAvailabilityMillis = null;
        }
        selectedDayLabel = getIntent().getStringExtra(BookAppointmentActivity.EXTRA_DAY_LABEL);

        adapter = new PharmacySelectAdapter();
        adapter.setOnPharmacyClickListener(this::onPharmacySelected);
        adapter.setOnAddressClickListener(this::openAddressInMaps);
        binding.rvPharmacies.setLayoutManager(new LinearLayoutManager(this));
        binding.rvPharmacies.setAdapter(adapter);

        loadPharmacies();
    }

    private void loadPharmacies() {
        db.collection("users")
                .whereEqualTo("role", "PHARMACY")
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<PharmacyModel> pharmacies = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : snapshot) {
                        PharmacyModel model = new PharmacyModel();
                        model.uid = doc.getId();
                        model.name = doc.getString("name");
                        model.email = doc.getString("email");
                        model.address = doc.getString("address");
                        model.profileImageUrl = doc.getString("profileImageUrl");
                        pharmacies.add(model);
                    }
                    
                    if (pharmacies.isEmpty()) {
                        Toast.makeText(this, "No pharmacies available", Toast.LENGTH_SHORT).show();
                    }
                    
                    adapter.submitList(pharmacies);
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Failed to load pharmacies", Toast.LENGTH_SHORT).show();
                });
    }

    private void onPharmacySelected(PharmacyModel pharmacy) {
        // Show confirmation card with doctor + pharmacy info and "Make This Appointment" button
        showConfirmDialog(pharmacy);
    }

    private void showConfirmDialog(PharmacyModel pharmacy) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_confirm_appointment, null);

        TextView tvDoctorName = dialogView.findViewById(R.id.tvDoctorName);
        TextView tvDoctorAddress = dialogView.findViewById(R.id.tvDoctorAddress);
        ImageView ivDoctorPhoto = dialogView.findViewById(R.id.ivDoctorPhoto);

        TextView tvPharmacyName = dialogView.findViewById(R.id.tvPharmacyName);
        TextView tvPharmacyAddress = dialogView.findViewById(R.id.tvPharmacyAddress);
        ImageView ivPharmacyPhoto = dialogView.findViewById(R.id.ivPharmacyPhoto);

        View btnMakeAppointment = dialogView.findViewById(R.id.btnMakeAppointment);
        View btnCancel = dialogView.findViewById(R.id.btnCancel);

        // Doctor info
        String displayDoctorName = doctorName != null ? doctorName : "Doctor";
        if (doctorSpecialization != null && !doctorSpecialization.isEmpty() && !displayDoctorName.contains("(")) {
            displayDoctorName = displayDoctorName + " (" + doctorSpecialization + ")";
        }
        tvDoctorName.setText(displayDoctorName);
        tvDoctorAddress.setText(doctorAddress != null && !doctorAddress.isEmpty()
                ? doctorAddress
                : "Address not available");

        // Doctor profile image (load from Firestore profileImageUrl if available)
        if (doctorId != null) {
            db.collection("users").document(doctorId)
                    .get()
                    .addOnSuccessListener(snapshot -> {
                        String url = snapshot != null ? snapshot.getString("profileImageUrl") : null;
                        if (!TextUtils.isEmpty(url)) {
                            Glide.with(this)
                                    .load(url)
                                    .placeholder(R.mipmap.ic_launcher_round)
                                    .circleCrop()
                                    .into(ivDoctorPhoto);
                        } else {
                            ivDoctorPhoto.setImageResource(R.mipmap.ic_launcher_round);
                        }
                    })
                    .addOnFailureListener(e -> ivDoctorPhoto.setImageResource(R.mipmap.ic_launcher_round));
        } else {
            ivDoctorPhoto.setImageResource(R.mipmap.ic_launcher_round);
        }

        // Pharmacy info
        tvPharmacyName.setText(pharmacy.name != null ? pharmacy.name : "Pharmacy");
        tvPharmacyAddress.setText(pharmacy.address != null && !pharmacy.address.isEmpty()
                ? pharmacy.address
                : "Address not available");

        // Pharmacy profile image
        if (!TextUtils.isEmpty(pharmacy.profileImageUrl)) {
            Glide.with(this)
                    .load(pharmacy.profileImageUrl)
                    .placeholder(R.mipmap.ic_launcher_round)
                    .circleCrop()
                    .into(ivPharmacyPhoto);
        } else {
            ivPharmacyPhoto.setImageResource(R.mipmap.ic_launcher_round);
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(true)
                .create();

        btnMakeAppointment.setOnClickListener(v -> {
            // Return selected pharmacy to BookAppointmentActivity
            Intent resultIntent = new Intent();
            resultIntent.putExtra(EXTRA_PHARMACY_ID, pharmacy.uid);
            resultIntent.putExtra(EXTRA_PHARMACY_NAME, pharmacy.name);
            resultIntent.putExtra(EXTRA_PHARMACY_ADDRESS, pharmacy.address);
            setResult(RESULT_OK, resultIntent);
            dialog.dismiss();
            finish();
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    private void openAddressInMaps(String address) {
        if (TextUtils.isEmpty(address)) {
            Toast.makeText(this, "Address not available", Toast.LENGTH_SHORT).show();
            return;
        }

        // EXACT same logic as PatientPrescriptionAdapter (which works on your phone)
        Uri mapUri = Uri.parse("geo:0,0?q=" + Uri.encode(address));
        Intent mapIntent = new Intent(Intent.ACTION_VIEW, mapUri);
        mapIntent.setPackage("com.google.android.apps.maps");
        if (mapIntent.resolveActivity(getPackageManager()) != null) {
            startActivity(mapIntent);
        } else {
            // Fallback to any map-capable app or browser (do NOT pre-check resolveActivity)
            Intent fallbackIntent = new Intent(Intent.ACTION_VIEW, mapUri);
            try {
                startActivity(fallbackIntent);
            } catch (Exception e) {
                Toast.makeText(this, "No app found to open maps for this address", Toast.LENGTH_SHORT).show();
            }
        }
    }
}

