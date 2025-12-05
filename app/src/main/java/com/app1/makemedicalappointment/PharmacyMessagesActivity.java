package com.app1.makemedicalappointment;

import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.adapter.PharmacyChatAdapter;
import com.app1.makemedicalappointment.util.CloudinaryUploader;
import com.bumptech.glide.Glide;

import android.graphics.Bitmap;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;
import android.provider.OpenableColumns;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Chat screen between Pharmacy and Admin.
 * Step 1: Pharmacy can send messages to Admin; messages are stored in Firestore
 * under collection "pharmacyAdminChats/{pharmacyId}/messages".
 */
public class PharmacyMessagesActivity extends AppCompatActivity {

    private RecyclerView rvMessages;
    private TextView tvEmpty;
    private TextView tvStatus;
    private EditText etMessage;
    private ImageView btnSend;
    private ImageView btnBack;
    private ImageView ivAvatar;
    private ImageView btnCamera;
    private ImageView btnGallery;
    private ImageView btnAttach;
    private ImageView btnVoice;

    private PharmacyChatAdapter chatAdapter;
    private final List<PharmacyChatAdapter.ChatMessage> messages = new ArrayList<>();

    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private String currentPharmacyId;

    private static final int REQUEST_CAMERA = 1001;
    private static final int REQUEST_GALLERY = 1002;
    private static final int REQUEST_DOCUMENT = 1003;
    private static final int REQUEST_RECORD_AUDIO_PERMISSION = 1004;
    
    private MediaRecorder mediaRecorder;
    private boolean isRecording = false;
    private String currentAudioFilePath;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pharmacy_messages);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        currentPharmacyId = currentUser.getUid();

        rvMessages = findViewById(R.id.rvMessages);
        tvEmpty = findViewById(R.id.tvEmpty);
        tvStatus = findViewById(R.id.tvStatus);
        etMessage = findViewById(R.id.etMessage);
        btnSend = findViewById(R.id.btnSend);
        btnBack = findViewById(R.id.btnBack);
        ivAvatar = findViewById(R.id.ivAvatar);
        btnCamera = findViewById(R.id.btnCamera);
        btnGallery = findViewById(R.id.btnGallery);
        btnAttach = findViewById(R.id.btnAttach);
        btnVoice = findViewById(R.id.btnVoice);

        chatAdapter = new PharmacyChatAdapter();
        chatAdapter.setMyRole("PHARMACY");
        chatAdapter.setOnMessageLongClickListener(this::showDeleteDialog);
        chatAdapter.setOnImageClickListener(message -> {
            if (message != null && message.imageUrl != null && !message.imageUrl.isEmpty()) {
                Intent intent = new Intent(this, ImagePreviewActivity.class);
                intent.putExtra(ImagePreviewActivity.EXTRA_IMAGE_URL, message.imageUrl);
                startActivity(intent);
            }
        });
        chatAdapter.setOnDocumentClickListener(message -> {
            if (message != null && message.documentUrl != null && !message.documentUrl.isEmpty()) {
                Intent intent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(message.documentUrl));
                try {
                    startActivity(intent);
                } catch (Exception e) {
                    Toast.makeText(this, "Cannot open document: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });
        chatAdapter.setOnAudioClickListener(message -> {
            if (message != null && message.audioUrl != null && !message.audioUrl.isEmpty()) {
                Intent intent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(message.audioUrl));
                intent.setDataAndType(android.net.Uri.parse(message.audioUrl), "audio/*");
                try {
                    startActivity(intent);
                } catch (Exception e) {
                    Toast.makeText(this, "Cannot play audio: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });
        rvMessages.setLayoutManager(new LinearLayoutManager(this));
        rvMessages.setAdapter(chatAdapter);

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        if (btnSend != null) {
            btnSend.setOnClickListener(v -> sendMessage());
        }

        // Load admin avatar and name in header
        loadAdminHeader();

        // Simple static status text for now ("Active now" like Messenger)
        if (tvStatus != null) {
            tvStatus.setText("Active now");
        }

        // Camera: open device camera and send picture
        if (btnCamera != null) btnCamera.setOnClickListener(v -> openCamera());

        // Gallery: pick from device and send
        if (btnGallery != null) btnGallery.setOnClickListener(v -> openGallery());

        // Documents: pick and send
        if (btnAttach != null) btnAttach.setOnClickListener(v -> openDocumentPicker());

        // Voice recording: long press to record, release to send
        if (btnVoice != null) {
            btnVoice.setOnLongClickListener(v -> {
                if (!isRecording) {
                    startVoiceRecording();
                }
                return true;
            });
            btnVoice.setOnTouchListener((v, event) -> {
                if (event.getAction() == android.view.MotionEvent.ACTION_UP || 
                    event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                    if (isRecording) {
                        stopVoiceRecording();
                    }
                }
                return false;
            });
        }

        loadMessages();
    }

    /**
     * Loads the single admin user's name and profile image for the chat header.
     * We assume there is at least one user with role == "ADMIN" in the users collection.
     */
    private void loadAdminHeader() {
        if (db == null) return;

        db.collection("users")
                .whereEqualTo("role", "ADMIN")
                .limit(1)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot == null || snapshot.isEmpty()) return;

                    Map<String, Object> data = snapshot.getDocuments().get(0).getData();
                    if (data == null) return;

                    String name = (String) data.get("name");
                    String profileImageUrl = (String) data.get("profileImageUrl");

                    TextView tvTitle = findViewById(R.id.tvTitle);
                    if (tvTitle != null && !TextUtils.isEmpty(name)) {
                        tvTitle.setText(name);
                    }

                    if (ivAvatar != null && !TextUtils.isEmpty(profileImageUrl)) {
                        Glide.with(this)
                                .load(profileImageUrl)
                                .placeholder(R.mipmap.ic_launcher_round)
                                .error(R.mipmap.ic_launcher_round)
                                .circleCrop()
                                .into(ivAvatar);
                    }
                });
    }

    private void showDeleteDialog(PharmacyChatAdapter.ChatMessage message) {
        if (message == null || message.id == null) return;

        new AlertDialog.Builder(this)
                .setTitle("Delete message")
                .setMessage("Do you want to delete this message for everyone?")
                .setPositiveButton("Delete", (dialog, which) -> deleteMessageForEveryone(message))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteMessageForEveryone(PharmacyChatAdapter.ChatMessage message) {
        if (db == null || currentPharmacyId == null || TextUtils.isEmpty(message.id)) return;

        if (message.deleted) {
            // Second delete → remove the message completely for everyone
            db.collection("pharmacyAdminChats")
                    .document(currentPharmacyId)
                    .collection("messages")
                    .document(message.id)
                    .delete()
                    .addOnFailureListener(e ->
                            Toast.makeText(this, "Failed to delete message: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        } else {
            // First delete → show "Message deleted" placeholder for both sides
            java.util.Map<String, Object> updates = new java.util.HashMap<>();
            updates.put("text", "Message deleted");
            updates.put("deleted", true);

            db.collection("pharmacyAdminChats")
                    .document(currentPharmacyId)
                    .collection("messages")
                    .document(message.id)
                    .update(updates)
                    .addOnFailureListener(e ->
                            Toast.makeText(this, "Failed to delete message: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        }
    }

    private void openCamera() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivityForResult(intent, REQUEST_CAMERA);
        } else {
            Toast.makeText(this, "No camera app found", Toast.LENGTH_SHORT).show();
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivityForResult(intent, REQUEST_GALLERY);
        } else {
            Toast.makeText(this, "No gallery app found", Toast.LENGTH_SHORT).show();
        }
    }

    private void openDocumentPicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(intent, "Select document"), REQUEST_DOCUMENT);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CAMERA && resultCode == RESULT_OK && data != null) {
            Bundle extras = data.getExtras();
            if (extras != null) {
                Bitmap bitmap = (Bitmap) extras.get("data"); // thumbnail
                if (bitmap != null) {
                    uploadImageAndSend(bitmap);
                }
            }
        } else if (requestCode == REQUEST_GALLERY && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                try {
                    Bitmap bitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), uri);
                    if (bitmap != null) {
                        uploadImageAndSend(bitmap);
                    }
                } catch (IOException e) {
                    Toast.makeText(this, "Failed to load image", Toast.LENGTH_SHORT).show();
                }
            }
        } else if (requestCode == REQUEST_DOCUMENT && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                handlePickedDocument(uri);
            }
        }
    }

    private void uploadImageAndSend(Bitmap bitmap) {
        if (currentPharmacyId == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        CloudinaryUploader uploader = new CloudinaryUploader();
        uploader.uploadImage(bitmap, new CloudinaryUploader.UploadCallback() {
            @Override
            public void onSuccess(String imageUrl) {
                sendImageMessage(imageUrl);
            }

            @Override
            public void onError(String errorMessage) {
                Toast.makeText(PharmacyMessagesActivity.this,
                        "Failed to upload image: " + errorMessage,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void handlePickedDocument(Uri uri) {
        if (currentPharmacyId == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        String displayName = "document";
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (nameIndex != -1) {
                    displayName = cursor.getString(nameIndex);
                }
            }
        } finally {
            if (cursor != null) cursor.close();
        }

        try (InputStream inputStream = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {

            if (inputStream == null) {
                Toast.makeText(this, "Failed to read document", Toast.LENGTH_SHORT).show();
                return;
            }

            byte[] data = new byte[4096];
            int nRead;
            while ((nRead = inputStream.read(data, 0, data.length)) != -1) {
                buffer.write(data, 0, nRead);
            }
            buffer.flush();
            byte[] fileBytes = buffer.toByteArray();

            CloudinaryUploader uploader = new CloudinaryUploader();
            String finalDisplayName = displayName;
            uploader.uploadDocument(fileBytes, displayName, new CloudinaryUploader.UploadCallback() {
                @Override
                public void onSuccess(String fileUrl) {
                    sendDocumentMessage(finalDisplayName, fileUrl);
                }

                @Override
                public void onError(String error) {
                    Toast.makeText(PharmacyMessagesActivity.this,
                            "Failed to upload document: " + error,
                            Toast.LENGTH_SHORT).show();
                }
            });
        } catch (IOException e) {
            Toast.makeText(this, "Failed to read document", Toast.LENGTH_SHORT).show();
        }
    }

    private void sendDocumentMessage(String fileName, String fileUrl) {
        if (currentPharmacyId == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(fileUrl)) {
            Toast.makeText(this, "Invalid document URL", Toast.LENGTH_SHORT).show();
            return;
        }

        java.util.Map<String, Object> msg = new java.util.HashMap<>();
        msg.put("text", fileName + " (" + fileUrl + ")");
        msg.put("senderRole", "PHARMACY");
        msg.put("timestamp", System.currentTimeMillis());

        db.collection("pharmacyAdminChats")
                .document(currentPharmacyId)
                .collection("messages")
                .add(msg)
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to send document: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void sendImageMessage(String imageUrl) {
        if (TextUtils.isEmpty(imageUrl) || currentPharmacyId == null) return;

        java.util.Map<String, Object> msg = new java.util.HashMap<>();
        msg.put("text", ""); // optional
        msg.put("imageUrl", imageUrl);
        msg.put("senderRole", "PHARMACY");
        msg.put("timestamp", System.currentTimeMillis());

        db.collection("pharmacyAdminChats")
                .document(currentPharmacyId)
                .collection("messages")
                .add(msg)
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to send image: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void loadMessages() {
        if (currentPharmacyId == null) {
            updateEmptyState();
            return;
        }

        db.collection("pharmacyAdminChats")
                .document(currentPharmacyId)
                .collection("messages")
                .orderBy("timestamp")
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        String msg = error.getMessage();
                        // Don't spam user if it's just a permission issue (e.g., after logout)
                        if (msg != null && msg.contains("PERMISSION_DENIED")) {
                            android.util.Log.e("PharmacyMessages", "Error loading messages", error);
                        } else {
                            Toast.makeText(this, "Error loading messages: " + msg, Toast.LENGTH_SHORT).show();
                        }
                        return;
                    }

                    messages.clear();

                    if (snapshot != null && !snapshot.isEmpty()) {
                        for (QueryDocumentSnapshot doc : snapshot) {
                            try {
                                Map<String, Object> data = doc.getData();
                                PharmacyChatAdapter.ChatMessage msg = new PharmacyChatAdapter.ChatMessage();
                                msg.id = doc.getId();
                                msg.text = (String) data.get("text");
                                msg.senderRole = (String) data.get("senderRole");
                                Object deletedObj = data.get("deleted");
                                if (deletedObj instanceof Boolean) {
                                    msg.deleted = (Boolean) deletedObj;
                                }
                                Object imageObj = data.get("imageUrl");
                                if (imageObj instanceof String) {
                                    msg.imageUrl = (String) imageObj;
                                }
                                Object tsObj = data.get("timestamp");
                                if (tsObj instanceof Number) {
                                    msg.timestamp = ((Number) tsObj).longValue();
                                }

                                boolean hasText = !TextUtils.isEmpty(msg.text);
                                boolean hasImage = msg.imageUrl != null && !msg.imageUrl.isEmpty();
                                boolean isDeleted = msg.deleted;

                                if (hasText || hasImage || isDeleted) {
                                    messages.add(msg);
                                }
                            } catch (Exception e) {
                                android.util.Log.e("PharmacyMessages", "Error parsing message " + doc.getId(), e);
                            }
                        }
                    }

                    chatAdapter.submitList(new ArrayList<>(messages));
                    updateEmptyState();

                    if (!messages.isEmpty()) {
                        rvMessages.scrollToPosition(messages.size() - 1);
                    }
                });
    }

    private void updateEmptyState() {
        if (tvEmpty == null) return;
        if (messages.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            tvEmpty.setVisibility(View.GONE);
        }
    }

    private void sendMessage() {
        String text = etMessage != null ? etMessage.getText().toString().trim() : "";
        if (TextUtils.isEmpty(text)) {
            return;
        }
        if (currentPharmacyId == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        if (etMessage != null) {
            etMessage.setText("");
        }

        java.util.Map<String, Object> msg = new java.util.HashMap<>();
        msg.put("text", text);
        msg.put("senderRole", "PHARMACY");
        msg.put("timestamp", System.currentTimeMillis());

        db.collection("pharmacyAdminChats")
                .document(currentPharmacyId)
                .collection("messages")
                .add(msg)
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Failed to send: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void startVoiceRecording() {
        if (currentPharmacyId == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        // Check permission
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{android.Manifest.permission.RECORD_AUDIO},
                    REQUEST_RECORD_AUDIO_PERMISSION);
            return;
        }

        try {
            // Create file for recording
            java.io.File audioDir = new java.io.File(getCacheDir(), "audio");
            if (!audioDir.exists()) {
                audioDir.mkdirs();
            }
            currentAudioFilePath = new java.io.File(audioDir, "voice_" + System.currentTimeMillis() + ".m4a").getAbsolutePath();

            mediaRecorder = new MediaRecorder();
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            mediaRecorder.setOutputFile(currentAudioFilePath);
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            mediaRecorder.setAudioEncodingBitRate(128000);
            mediaRecorder.setAudioSamplingRate(44100);

            mediaRecorder.prepare();
            mediaRecorder.start();
            isRecording = true;

            Toast.makeText(this, "Recording... Release to send", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            android.util.Log.e("PharmacyMessages", "Error starting recording", e);
            Toast.makeText(this, "Failed to start recording: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            isRecording = false;
        }
    }

    private void stopVoiceRecording() {
        if (!isRecording || mediaRecorder == null) {
            return;
        }

        try {
            mediaRecorder.stop();
            mediaRecorder.release();
            mediaRecorder = null;
            isRecording = false;

            if (currentAudioFilePath != null && new java.io.File(currentAudioFilePath).exists()) {
                uploadAndSendAudio(currentAudioFilePath);
            } else {
                Toast.makeText(this, "Recording file not found", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            android.util.Log.e("PharmacyMessages", "Error stopping recording", e);
            Toast.makeText(this, "Failed to stop recording: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            if (mediaRecorder != null) {
                try {
                    mediaRecorder.release();
                } catch (Exception ex) {
                    // Ignore
                }
                mediaRecorder = null;
            }
            isRecording = false;
        }
    }

    private void uploadAndSendAudio(String audioFilePath) {
        try {
            java.io.File audioFile = new java.io.File(audioFilePath);
            if (!audioFile.exists()) {
                Toast.makeText(this, "Audio file not found", Toast.LENGTH_SHORT).show();
                return;
            }

            // Read audio file into bytes
            java.io.FileInputStream fis = new java.io.FileInputStream(audioFile);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] data = new byte[4096];
            int nRead;
            while ((nRead = fis.read(data, 0, data.length)) != -1) {
                buffer.write(data, 0, nRead);
            }
            buffer.flush();
            byte[] audioBytes = buffer.toByteArray();
            fis.close();

            String fileName = audioFile.getName();
            CloudinaryUploader uploader = new CloudinaryUploader();
            uploader.uploadAudio(audioBytes, fileName, new CloudinaryUploader.UploadCallback() {
                @Override
                public void onSuccess(String audioUrl) {
                    sendAudioMessage(fileName, audioUrl);
                    // Clean up temp file
                    try {
                        audioFile.delete();
                    } catch (Exception e) {
                        // Ignore
                    }
                }

                @Override
                public void onError(String error) {
                    Toast.makeText(PharmacyMessagesActivity.this,
                            "Failed to upload audio: " + error,
                            Toast.LENGTH_SHORT).show();
                    // Clean up temp file
                    try {
                        audioFile.delete();
                    } catch (Exception e) {
                        // Ignore
                    }
                }
            });
        } catch (Exception e) {
            android.util.Log.e("PharmacyMessages", "Error uploading audio", e);
            Toast.makeText(this, "Failed to upload audio: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void sendAudioMessage(String fileName, String audioUrl) {
        if (currentPharmacyId == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(audioUrl)) {
            Toast.makeText(this, "Invalid audio URL", Toast.LENGTH_SHORT).show();
            return;
        }

        java.util.Map<String, Object> msg = new java.util.HashMap<>();
        msg.put("text", "🎤 " + fileName + " (" + audioUrl + ")");
        msg.put("senderRole", "PHARMACY");
        msg.put("timestamp", System.currentTimeMillis());

        db.collection("pharmacyAdminChats")
                .document(currentPharmacyId)
                .collection("messages")
                .add(msg)
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to send audio: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_RECORD_AUDIO_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoiceRecording();
            } else {
                Toast.makeText(this, "Microphone permission is required for voice recording", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (isRecording && mediaRecorder != null) {
            try {
                mediaRecorder.stop();
                mediaRecorder.release();
            } catch (Exception e) {
                // Ignore
            }
            mediaRecorder = null;
            isRecording = false;
        }
    }
}



