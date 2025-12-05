package com.app1.makemedicalappointment;

import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseApp;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class MainActivity extends AppCompatActivity {

    private TextView tvStatus, tvHello;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        // Handle edge insets (already part of your code)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Get TextViews from layout
        tvStatus = findViewById(R.id.tvStatus);
        tvHello  = findViewById(R.id.tvHello);

        // Initialize Firebase
        FirebaseApp.initializeApp(this);

        // Set initial text
        tvHello.setText("Medical Appointment App");

        // Reference to your Realtime Database
        DatabaseReference ref = FirebaseDatabase.getInstance()
                .getReference("appInfo")
                .child("message");

        // WRITE to database
        ref.setValue("Hello from Medical Appointment App")
                .addOnCompleteListener((Task<Void> task) -> {
                    if (task.isSuccessful()) {
                        tvStatus.setText("Write OK ✅ Waiting for read...");
                    } else {
                        tvStatus.setText("Write FAILED ❌: " + task.getException());
                    }
                });

        // READ (Realtime listener)
        ref.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                String value = snapshot.getValue(String.class);
                tvStatus.setText("DB value: " + value);
            }

            @Override
            public void onCancelled(DatabaseError error) {
                tvStatus.setText("Read FAILED ❌: " + error.getMessage());
            }
        });
    }
}
