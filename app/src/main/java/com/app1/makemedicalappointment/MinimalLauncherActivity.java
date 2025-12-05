package com.app1.makemedicalappointment;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

public class MinimalLauncherActivity extends AppCompatActivity {
    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_minimal_launcher);

        Button btn = findViewById(R.id.btnGo);
        btn.setOnClickListener(v -> {
            // jump to your real entry (Welcome)
            startActivity(new Intent(this, WelcomeActivity.class));
        });
    }
}
