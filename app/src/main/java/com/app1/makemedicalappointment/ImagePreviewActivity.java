package com.app1.makemedicalappointment;

import android.os.Bundle;
import android.widget.ImageView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

public class ImagePreviewActivity extends AppCompatActivity {

    public static final String EXTRA_IMAGE_URL = "EXTRA_IMAGE_URL";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_image_preview);

        ImageView btnBack = findViewById(R.id.btnBack);
        ImageView ivFullImage = findViewById(R.id.ivFullImage);

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        String imageUrl = getIntent().getStringExtra(EXTRA_IMAGE_URL);
        if (imageUrl != null && ivFullImage != null) {
            Glide.with(this)
                    .load(imageUrl)
                    .into(ivFullImage);
        }
    }
}


