package com.app1.makemedicalappointment;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.app1.makemedicalappointment.adapter.DoctorSelectAdapter;
import com.app1.makemedicalappointment.databinding.ActivitySelectDoctorBinding;
import com.app1.makemedicalappointment.model.DoctorModel;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class SelectDoctorActivity extends AppCompatActivity {

    public static final String EXTRA_DOCTOR_ID = "EXTRA_DOCTOR_ID";
    public static final String EXTRA_DOCTOR_NAME = "EXTRA_DOCTOR_NAME";
    public static final String EXTRA_DOCTOR_SPECIALIZATION = "EXTRA_DOCTOR_SPECIALIZATION";
    public static final String EXTRA_DOCTOR_ADDRESS = "EXTRA_DOCTOR_ADDRESS";

    private ActivitySelectDoctorBinding binding;
    private FirebaseFirestore db;
    private DoctorSelectAdapter adapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySelectDoctorBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        db = FirebaseFirestore.getInstance();

        adapter = new DoctorSelectAdapter();
        adapter.setOnDoctorClickListener(this::openBookAppointment);
        adapter.setOnAddressClickListener(this::openAddressInMaps);
        binding.rvDoctors.setLayoutManager(new LinearLayoutManager(this));
        binding.rvDoctors.setAdapter(adapter);

        loadDoctors();
    }

    private void loadDoctors() {
        db.collection("users")
                .whereEqualTo("role", "DOCTOR")
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<DoctorModel> doctors = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : snapshot) {
                        DoctorModel model = new DoctorModel();
                        model.uid = doc.getId();
                        model.name = doc.getString("name");
                        model.email = doc.getString("email");
                        // Use specialist field if available, otherwise extract from name
                        String specialist = doc.getString("specialist");
                        if (specialist != null && !specialist.isEmpty()) {
                            model.specialization = specialist;
                        } else {
                            // Extract specialist from name if it's in brackets
                            String name = model.name;
                            if (name != null && name.contains("(") && name.contains(")")) {
                                int start = name.indexOf("(");
                                int end = name.indexOf(")");
                                if (start < end) {
                                    model.specialization = name.substring(start + 1, end);
                                }
                            }
                        }
                        model.address = doc.getString("address"); // Fetch address

                        // Determine if today is a working day based on availabilityDays
                        java.util.List<String> availabilityDays = (java.util.List<String>) doc.get("availabilityDays");
                        if (availabilityDays != null && !availabilityDays.isEmpty()) {
                            java.util.Calendar cal = java.util.Calendar.getInstance();
                            int dayOfWeek = cal.get(java.util.Calendar.DAY_OF_WEEK);
                            String todayKey;
                            switch (dayOfWeek) {
                                case java.util.Calendar.MONDAY: todayKey = "MONDAY"; break;
                                case java.util.Calendar.TUESDAY: todayKey = "TUESDAY"; break;
                                case java.util.Calendar.WEDNESDAY: todayKey = "WEDNESDAY"; break;
                                case java.util.Calendar.THURSDAY: todayKey = "THURSDAY"; break;
                                case java.util.Calendar.FRIDAY: todayKey = "FRIDAY"; break;
                                case java.util.Calendar.SATURDAY: todayKey = "SATURDAY"; break;
                                case java.util.Calendar.SUNDAY:
                                default: todayKey = "SUNDAY"; break;
                            }
                            model.isDayOffToday = !availabilityDays.contains(todayKey);
                        } else {
                            // If no availability info, assume doctor is available by default
                            model.isDayOffToday = false;
                        }
                        doctors.add(model);
                    }
                    
                    // Check which doctors are on leave
                    checkDoctorsOnLeave(doctors);
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to load doctors", Toast.LENGTH_SHORT).show());
    }
    
    private void checkDoctorsOnLeave(List<DoctorModel> doctors) {
        if (doctors.isEmpty()) {
            adapter.submitList(doctors);
            return;
        }
        
        // Check only for approved leaves for TODAY to mark doctors as unavailable in list
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0);
        cal.set(java.util.Calendar.MINUTE, 0);
        cal.set(java.util.Calendar.SECOND, 0);
        cal.set(java.util.Calendar.MILLISECOND, 0);
        long todayStart = cal.getTimeInMillis();
        cal.add(java.util.Calendar.DAY_OF_MONTH, 1);
        long todayEnd = cal.getTimeInMillis();
        
        db.collection("leaves")
                .whereGreaterThanOrEqualTo("leaveDate", todayStart)
                .whereLessThan("leaveDate", todayEnd)
                .get()
                .addOnSuccessListener(leaveSnapshot -> {
                    java.util.Set<String> doctorsOnLeave = new java.util.HashSet<>();
                    if (leaveSnapshot != null && !leaveSnapshot.isEmpty()) {
                        for (QueryDocumentSnapshot doc : leaveSnapshot) {
                            String doctorId = doc.getString("doctorId");
                            String status = doc.getString("status");
                            if (doctorId != null && "APPROVED".equals(status)) {
                                doctorsOnLeave.add(doctorId);
                            }
                        }
                    }
                    
                    // Mark doctors as on leave
                    for (DoctorModel doctor : doctors) {
                        doctor.isOnLeave = doctorsOnLeave.contains(doctor.uid);
                    }
                    
                    adapter.submitList(doctors);
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("SelectDoctor", "Error checking leaves", e);
                    // Still show doctors even if leave check fails
                    adapter.submitList(doctors);
                });
    }

    private void openBookAppointment(DoctorModel doctor) {
        // Check if doctor is on leave
        if (doctor.isOnLeave) {
            Toast.makeText(this, "This doctor is currently unavailable (on leave). Please select another doctor.", Toast.LENGTH_LONG).show();
            return;
        }
        
        Intent intent = new Intent(this, BookAppointmentActivity.class);
        intent.putExtra(EXTRA_DOCTOR_ID, doctor.uid);
        intent.putExtra(EXTRA_DOCTOR_NAME, doctor.name);
        intent.putExtra(EXTRA_DOCTOR_SPECIALIZATION, doctor.specialization);
        intent.putExtra(EXTRA_DOCTOR_ADDRESS, doctor.address);
        startActivity(intent);
    }
    
    private void openAddressInMaps(String address) {
        if (TextUtils.isEmpty(address)) {
            Toast.makeText(this, "Address not available", Toast.LENGTH_SHORT).show();
            return;
        }

        // EXACT same logic as PatientAppointmentAdapter (which works on your phone)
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

