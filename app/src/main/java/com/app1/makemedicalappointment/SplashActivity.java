package com.app1.makemedicalappointment;

import android.content.Intent;
import android.os.Bundle;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.Source;

public class SplashActivity extends AppCompatActivity {
    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FirebaseUser u = FirebaseUtils.auth().getCurrentUser();
        if (u == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish(); return;
        }
        String uid = u.getUid();

        FirebaseUtils.userDoc(uid).get(Source.CACHE).addOnCompleteListener(cache -> {
            if (cache.isSuccessful() && cache.getResult()!=null && cache.getResult().exists()) {
                route(cache.getResult().getString("role"));
                FirebaseUtils.userDoc(uid).get(Source.SERVER); // refresh in background
            } else {
                FirebaseUtils.userDoc(uid).get(Source.SERVER).addOnCompleteListener(server -> {
                    if (server.isSuccessful() && server.getResult()!=null && server.getResult().exists()) {
                        route(server.getResult().getString("role"));
                    } else {
                        FirebaseUtils.auth().signOut();
                        startActivity(new Intent(this, LoginActivity.class));
                        finish();
                    }
                });
            }
        });
    }

    private void route(String role) {
        Intent i;
        if ("ADMIN".equals(role)) {
            i = new Intent(this, AdminDashboardActivity.class);
        } else if ("DOCTOR".equals(role)) {
            i = new Intent(this, DoctorDashboardActivity.class);
        } else if ("PHARMACY".equals(role)) {
            i = new Intent(this, PharmacyDashboardActivity.class);
        } else {
            // Default to Patient
            i = new Intent(this, PatientDashboardActivity.class);
        }
        startActivity(i);
        finish();
    }
}
