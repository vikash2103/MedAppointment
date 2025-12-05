package com.app1.makemedicalappointment;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import com.app1.makemedicalappointment.databinding.ActivityEditProfileBinding;
import com.app1.makemedicalappointment.util.CloudinaryUploader;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.yalantis.ucrop.UCrop;

import java.io.File;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class EditProfileActivity extends AppCompatActivity {

    private static final String TAG = "EditProfile";
    private ActivityEditProfileBinding binding;
    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private CloudinaryUploader cloudinaryUploader;
    private Bitmap selectedPhotoBitmap = null; // Holds cropped bitmap for new photo
    private String currentProfileImageUrl = null; // Holds existing Cloudinary URL

    // Gallery image picker launcher - opens image picker, then launches uCrop
    private final ActivityResultLauncher<Intent> imagePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri imageUri = result.getData().getData();
                    if (imageUri != null) {
                        // Launch uCrop for cropping the selected image
                        startCrop(imageUri);
                    }
                }
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityEditProfileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        cloudinaryUploader = new CloudinaryUploader();

        // Change Photo button - launches gallery picker
        binding.btnChangePhoto.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK);
            intent.setType("image/*");
            imagePickerLauncher.launch(intent);
        });

        binding.btnSaveProfile.setOnClickListener(v -> saveProfile());

        loadProfile();
    }

    /**
     * Starts uCrop activity to crop the selected image
     * Gallery image picker → uCrop cropping → Cloudinary upload
     */
    private void startCrop(Uri sourceUri) {
        try {
            // Create destination file for cropped image
            File croppedFile = new File(getCacheDir(), "cropped_profile_" + System.currentTimeMillis() + ".jpg");
            
            // Use FileProvider for Android 7.0+ compatibility
            Uri destinationUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    croppedFile
            );

            // Configure uCrop options
            UCrop.Options options = new UCrop.Options();
            options.setCompressionQuality(90); // High quality for profile photos
            options.setHideBottomControls(false); // Show controls
            options.setFreeStyleCropEnabled(true); // Allow free-style cropping
            options.setToolbarColor(getResources().getColor(R.color.ml_orange_600, getTheme()));
            options.setStatusBarColor(getResources().getColor(R.color.ml_orange_700, getTheme()));
            options.setActiveControlsWidgetColor(getResources().getColor(R.color.ml_orange_600, getTheme()));

            // Start uCrop activity (uses startActivityForResult internally)
            // uCrop will handle URI permissions automatically
            UCrop.of(sourceUri, destinationUri)
                    .withOptions(options)
                    .withAspectRatio(1, 1) // Square crop for profile photos
                    .withMaxResultSize(512, 512) // Max size for cropped image
                    .start(this);
        } catch (Exception e) {
            Log.e(TAG, "Error starting crop", e);
            Toast.makeText(this, "Error starting crop: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        // Handle uCrop result
        if (resultCode == RESULT_OK && requestCode == UCrop.REQUEST_CROP) {
            Uri croppedUri = UCrop.getOutput(data);
            if (croppedUri != null) {
                // Process cropped image and prepare for Cloudinary upload
                processCroppedImage(croppedUri);
            }
        } else if (resultCode == UCrop.RESULT_ERROR) {
            Throwable cropError = UCrop.getError(data);
            if (cropError != null) {
                Log.e(TAG, "Crop error", cropError);
                Toast.makeText(this, "Crop failed: " + cropError.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    /**
     * Processes the cropped image: loads bitmap and updates preview
     * This is called after user finishes cropping in uCrop
     */
    private void processCroppedImage(Uri croppedUri) {
        try {
            // Open input stream from cropped URI
            InputStream inputStream = getContentResolver().openInputStream(croppedUri);
            if (inputStream != null) {
                // Decode to Bitmap
                Bitmap croppedBitmap = BitmapFactory.decodeStream(inputStream);
                inputStream.close();

                if (croppedBitmap != null) {
                    // Scale to reasonable size for profile photos (512x512 max)
                    int maxSize = 512;
                    int width = croppedBitmap.getWidth();
                    int height = croppedBitmap.getHeight();
                    
                    if (width > maxSize || height > maxSize) {
                        float scale = Math.min((float) maxSize / width, (float) maxSize / height);
                        int newWidth = (int) (width * scale);
                        int newHeight = (int) (height * scale);
                        selectedPhotoBitmap = Bitmap.createScaledBitmap(croppedBitmap, newWidth, newHeight, true);
                    } else {
                        selectedPhotoBitmap = croppedBitmap;
                    }

                    // Update preview ImageView immediately with cropped image
                    binding.ivProfilePhoto.setImageBitmap(selectedPhotoBitmap);

                    Toast.makeText(this, "Photo cropped and ready", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Failed to load cropped image", Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error processing cropped image", e);
            Toast.makeText(this, "Error processing image: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void loadProfile() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            finish();
            return;
        }

        db.collection("users").document(user.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    binding.etName.setText(snapshot.getString("name"));
                    binding.etEmail.setText(snapshot.getString("email"));
                    
                    // Load Cloudinary profile image URL from Firestore
                    currentProfileImageUrl = snapshot.getString("profileImageUrl");
                    if (!TextUtils.isEmpty(currentProfileImageUrl)) {
                        // Load image from Cloudinary URL using Glide
                        Glide.with(this)
                                .load(currentProfileImageUrl)
                                .placeholder(R.mipmap.ic_launcher_round)
                                .error(R.mipmap.ic_launcher_round)
                                .circleCrop()
                                .into(binding.ivProfilePhoto);
                    } else {
                        // No photo - show default placeholder
                        binding.ivProfilePhoto.setImageResource(R.mipmap.ic_launcher_round);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to load profile", e);
                    Toast.makeText(this, "Failed to load profile", Toast.LENGTH_SHORT).show();
                });
    }

    private void saveProfile() {
        String name = binding.etName.getText().toString().trim();
        String email = binding.etEmail.getText().toString().trim();

        if (TextUtils.isEmpty(name)) {
            binding.etName.setError("Name required");
            return;
        }
        if (TextUtils.isEmpty(email) || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.setError("Valid email required");
            return;
        }

        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.btnSaveProfile.setEnabled(false);

        // If new photo was selected, upload to Cloudinary first
        if (selectedPhotoBitmap != null) {
            uploadPhotoToCloudinary(user, name, email);
        } else {
            // No new photo, just update name and email
            updateProfile(user, name, email, currentProfileImageUrl);
        }
    }

    /**
     * Uploads the selected photo to Cloudinary, then updates profile
     */
    private void uploadPhotoToCloudinary(FirebaseUser user, String name, String email) {
        Toast.makeText(this, "Uploading photo...", Toast.LENGTH_SHORT).show();
        
        cloudinaryUploader.uploadImage(selectedPhotoBitmap, new CloudinaryUploader.UploadCallback() {
            @Override
            public void onSuccess(String imageUrl) {
                Log.d(TAG, "Photo uploaded successfully: " + imageUrl);
                // Update profile with Cloudinary URL
                updateProfile(user, name, email, imageUrl);
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "Photo upload failed: " + error);
                binding.btnSaveProfile.setEnabled(true);
                Toast.makeText(EditProfileActivity.this, "Photo upload failed: " + error, Toast.LENGTH_LONG).show();
            }
        });
    }

    /**
     * Updates user profile in Firestore with name, email, and profileImageUrl
     */
    private void updateProfile(FirebaseUser user, String name, String email, String profileImageUrl) {
        user.updateEmail(email)
                .addOnSuccessListener(unused -> {
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("name", name);
                    updates.put("email", email);
                    
                    // Save Cloudinary URL to Firestore
                    if (profileImageUrl != null && !profileImageUrl.isEmpty()) {
                        updates.put("profileImageUrl", profileImageUrl);
                    }

                    db.collection("users").document(user.getUid())
                            .update(updates)
                            .addOnSuccessListener(v -> {
                                binding.btnSaveProfile.setEnabled(true);
                                Toast.makeText(this, "Profile updated", Toast.LENGTH_SHORT).show();
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                Log.e(TAG, "Firestore update failed", e);
                                binding.btnSaveProfile.setEnabled(true);
                                Toast.makeText(this, "Firestore update failed", Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Email update failed", e);
                    binding.btnSaveProfile.setEnabled(true);
                    Toast.makeText(this, "Email update failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }
}
