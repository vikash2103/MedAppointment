package com.app1.makemedicalappointment;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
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
import android.provider.MediaStore;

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
 * Chat screen between Doctor and Admin.
 * Uses collection doctorAdminChats/{doctorId}/messages.
 */
public class DoctorMessagesActivity extends AppCompatActivity {

    private static final String TAG = "DoctorMessages";

    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private FirebaseUser currentUser;

    private RecyclerView recyclerViewMessages;
    private LinearLayout layoutEmptyState;
    private EditText etMessage;
    private ImageView btnSend;
    private ImageView btnCamera;
    private ImageView btnGallery;
    private ImageView btnAttach;
    private ImageView btnVoice;
    private ImageView ivAvatar;
    private TextView tvStatus;
    private TextView tvTitle;

    private PharmacyChatAdapter chatAdapter;
    private final List<PharmacyChatAdapter.ChatMessage> messageList = new ArrayList<>();

    private String currentDoctorId;

    private static final int REQUEST_CAMERA = 2001;
    private static final int REQUEST_GALLERY = 2002;
    private static final int REQUEST_DOCUMENT = 2003;
    private static final int REQUEST_RECORD_AUDIO_PERMISSION = 2004;
    
    private MediaRecorder mediaRecorder;
    private boolean isRecording = false;
    private String currentAudioFilePath;
    
    // Recording UI
    private View recordingOverlay;
    private TextView tvRecordingTimer;
    private TextView tvWaveform;
    private ImageView btnDeleteRecording;
    private ImageView btnSendRecording;
    private android.os.Handler recordingHandler;
    private Runnable recordingRunnable;
    private int recordingSeconds = 0;
    
    // Audio playback
    private android.media.MediaPlayer mediaPlayer;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_doctor_messages);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        currentUser = auth.getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        currentDoctorId = currentUser.getUid();

        recyclerViewMessages = findViewById(R.id.rvMessages);
        layoutEmptyState = findViewById(R.id.layoutEmptyState);
        etMessage = findViewById(R.id.etMessage);
        btnSend = findViewById(R.id.btnSend);
        btnCamera = findViewById(R.id.btnCamera);
        btnGallery = findViewById(R.id.btnGallery);
        btnAttach = findViewById(R.id.btnAttach);
        btnVoice = findViewById(R.id.btnVoice);
        ivAvatar = findViewById(R.id.ivAvatar);
        tvStatus = findViewById(R.id.tvStatus);
        tvTitle = findViewById(R.id.tvTitle);

        // Back button
        View btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        // Setup RecyclerView
        if (recyclerViewMessages != null) {
            chatAdapter = new PharmacyChatAdapter();
            chatAdapter.setMyRole("DOCTOR");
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
                    playAudioMessage(message.audioUrl);
                }
            });
            recyclerViewMessages.setLayoutManager(new LinearLayoutManager(this));
            recyclerViewMessages.setAdapter(chatAdapter);
        }

        // Bottom navigation (4 buttons)
        View btnNavHome = findViewById(R.id.btnNavHome);
        View btnNavApplyLeave = findViewById(R.id.btnNavApplyLeave);
        View btnNavActivity = findViewById(R.id.btnNavActivity);
        View btnNavMessages = findViewById(R.id.btnNavMessages);

        if (btnNavHome != null) {
            btnNavHome.setOnClickListener(v -> {
                Intent intent = new Intent(this, DoctorDashboardActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                finish();
            });
        }

        if (btnNavApplyLeave != null) {
            btnNavApplyLeave.setOnClickListener(v -> {
                startActivity(new Intent(this, ApplyLeaveActivity.class));
            });
        }

        if (btnNavActivity != null) {
            btnNavActivity.setOnClickListener(v -> {
                Intent intent = new Intent(this, DoctorActivityActivity.class);
                startActivity(intent);
                finish();
            });
        }

        if (btnNavMessages != null) {
            // Already on Messages – do nothing
            btnNavMessages.setOnClickListener(v -> {});
        }

        if (btnSend != null) {
            btnSend.setOnClickListener(v -> sendMessage());
        }

        // Load admin avatar and header
        loadAdminHeader();

        if (tvStatus != null) {
            tvStatus.setText("Active now");
        }

        // Camera: open and send image
        if (btnCamera != null) btnCamera.setOnClickListener(v -> openCamera());

        // Gallery: pick from device and send
        if (btnGallery != null) btnGallery.setOnClickListener(v -> openGallery());

        // Documents: pick any document and send
        if (btnAttach != null) btnAttach.setOnClickListener(v -> openDocumentPicker());

        // Initialize recording overlay - add it above the input area
        View rootView = findViewById(android.R.id.content);
        if (rootView instanceof ViewGroup) {
            recordingOverlay = getLayoutInflater().inflate(R.layout.layout_voice_recording, (ViewGroup) rootView, false);
            ((ViewGroup) rootView).addView(recordingOverlay);
            recordingOverlay.setVisibility(View.GONE);
            
            // Position it above the input area (you may need to adjust based on your layout)
            android.widget.RelativeLayout.LayoutParams params = 
                new android.widget.RelativeLayout.LayoutParams(
                    android.widget.RelativeLayout.LayoutParams.MATCH_PARENT,
                    android.widget.RelativeLayout.LayoutParams.WRAP_CONTENT);
            params.addRule(android.widget.RelativeLayout.ALIGN_PARENT_BOTTOM);
            recordingOverlay.setLayoutParams(params);
        }
        
        if (recordingOverlay != null) {
            tvRecordingTimer = recordingOverlay.findViewById(R.id.tvRecordingTimer);
            tvWaveform = recordingOverlay.findViewById(R.id.tvWaveform);
            btnDeleteRecording = recordingOverlay.findViewById(R.id.btnDeleteRecording);
            btnSendRecording = recordingOverlay.findViewById(R.id.btnSendRecording);
            
            if (btnDeleteRecording != null) {
                btnDeleteRecording.setOnClickListener(v -> cancelRecording());
            }
            if (btnSendRecording != null) {
                btnSendRecording.setOnClickListener(v -> {
                    if (isRecording) {
                        stopVoiceRecording();
                    }
                });
            }
        }
        
        // Voice recording: click to show recording UI
        if (btnVoice != null) {
            btnVoice.setOnClickListener(v -> {
                if (!isRecording) {
                    startVoiceRecording();
                }
            });
        }

        loadMessages();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadMessages();
    }

    private void loadMessages() {
        if (currentDoctorId == null) {
            updateEmptyState();
            return;
        }

        db.collection("doctorAdminChats")
                .document(currentDoctorId)
                .collection("messages")
                .orderBy("timestamp")
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        String msg = error.getMessage();
                        // Avoid spamming user for permission issues
                        if (msg != null && msg.contains("PERMISSION_DENIED")) {
                            android.util.Log.e(TAG, "Error loading messages", error);
                        } else {
                            Toast.makeText(this, "Error loading messages: " + msg, Toast.LENGTH_SHORT).show();
                        }
                        return;
                    }

                    messageList.clear();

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
                                    messageList.add(msg);
                                }
                            } catch (Exception e) {
                                android.util.Log.e(TAG, "Error parsing message " + doc.getId(), e);
                            }
                        }
                    }

                    if (chatAdapter != null) {
                        chatAdapter.submitList(new ArrayList<>(messageList));
                    }
                    updateEmptyState();

                    if (!messageList.isEmpty()) {
                        recyclerViewMessages.scrollToPosition(messageList.size() - 1);
                    }
                });
    }

    private void sendMessage() {
        String text = etMessage != null ? etMessage.getText().toString().trim() : "";
        if (TextUtils.isEmpty(text)) {
            return;
        }
        if (currentDoctorId == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        if (etMessage != null) {
            etMessage.setText("");
        }

        java.util.Map<String, Object> msg = new java.util.HashMap<>();
        msg.put("text", text);
        msg.put("senderRole", "DOCTOR");
        msg.put("timestamp", System.currentTimeMillis());

        db.collection("doctorAdminChats")
                .document(currentDoctorId)
                .collection("messages")
                .add(msg)
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Failed to send: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    /**
     * Loads the single admin user's name and profile image for the chat header.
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
        if (db == null || currentDoctorId == null || TextUtils.isEmpty(message.id)) return;

        if (message.deleted) {
            // Second delete: remove the message completely
            db.collection("doctorAdminChats")
                    .document(currentDoctorId)
                    .collection("messages")
                    .document(message.id)
                    .delete()
                    .addOnFailureListener(e ->
                            Toast.makeText(this, "Failed to delete message: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        } else {
            // First delete: show placeholder
            java.util.Map<String, Object> updates = new java.util.HashMap<>();
            updates.put("text", "Message deleted");
            updates.put("deleted", true);

            db.collection("doctorAdminChats")
                    .document(currentDoctorId)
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
                Bitmap bitmap = (Bitmap) extras.get("data");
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
        if (currentDoctorId == null) {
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
                Toast.makeText(DoctorMessagesActivity.this,
                        "Failed to upload image: " + errorMessage,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void handlePickedDocument(Uri uri) {
        if (currentDoctorId == null) {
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
                    Toast.makeText(DoctorMessagesActivity.this,
                            "Failed to upload document: " + error,
                            Toast.LENGTH_SHORT).show();
                }
            });
        } catch (IOException e) {
            Toast.makeText(this, "Failed to read document", Toast.LENGTH_SHORT).show();
        }
    }

    private void sendDocumentMessage(String fileName, String fileUrl) {
        if (currentDoctorId == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(fileUrl)) {
            Toast.makeText(this, "Invalid document URL", Toast.LENGTH_SHORT).show();
            return;
        }

        java.util.Map<String, Object> msg = new java.util.HashMap<>();
        msg.put("text", fileName + " (" + fileUrl + ")");
        msg.put("senderRole", "DOCTOR");
        msg.put("timestamp", System.currentTimeMillis());

        db.collection("doctorAdminChats")
                .document(currentDoctorId)
                .collection("messages")
                .add(msg)
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to send document: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void sendImageMessage(String imageUrl) {
        if (TextUtils.isEmpty(imageUrl) || currentDoctorId == null) return;

        java.util.Map<String, Object> msg = new java.util.HashMap<>();
        msg.put("text", "");
        msg.put("imageUrl", imageUrl);
        msg.put("senderRole", "DOCTOR");
        msg.put("timestamp", System.currentTimeMillis());

        db.collection("doctorAdminChats")
                .document(currentDoctorId)
                .collection("messages")
                .add(msg)
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Failed to send image: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void updateEmptyState() {
        if (layoutEmptyState != null && recyclerViewMessages != null) {
            if (messageList.isEmpty()) {
                layoutEmptyState.setVisibility(View.VISIBLE);
                recyclerViewMessages.setVisibility(View.GONE);
            } else {
                layoutEmptyState.setVisibility(View.GONE);
                recyclerViewMessages.setVisibility(View.VISIBLE);
            }
        }
    }

    private void startVoiceRecording() {
        if (currentDoctorId == null) {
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
            recordingSeconds = 0;

            // Show recording overlay
            if (recordingOverlay != null) {
                recordingOverlay.setVisibility(View.VISIBLE);
            }
            
            // Start timer
            startRecordingTimer();
            
            // Start waveform animation
            startWaveformAnimation();
        } catch (Exception e) {
            android.util.Log.e(TAG, "Error starting recording", e);
            Toast.makeText(this, "Failed to start recording: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            isRecording = false;
        }
    }

    private void stopVoiceRecording() {
        if (!isRecording || mediaRecorder == null) {
            return;
        }

        // Hide recording overlay
        if (recordingOverlay != null) {
            recordingOverlay.setVisibility(View.GONE);
        }
        stopRecordingTimer();
        stopWaveformAnimation();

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
            android.util.Log.e(TAG, "Error stopping recording", e);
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

    private void cancelRecording() {
        if (isRecording && mediaRecorder != null) {
            try {
                mediaRecorder.stop();
                mediaRecorder.release();
            } catch (Exception e) {
                // Ignore
            }
            mediaRecorder = null;
        }
        isRecording = false;
        
        // Hide recording overlay
        if (recordingOverlay != null) {
            recordingOverlay.setVisibility(View.GONE);
        }
        stopRecordingTimer();
        stopWaveformAnimation();
        
        // Delete recording file
        if (currentAudioFilePath != null) {
            java.io.File file = new java.io.File(currentAudioFilePath);
            if (file.exists()) {
                file.delete();
            }
        }
        currentAudioFilePath = null;
    }

    private void startRecordingTimer() {
        recordingSeconds = 0;
        if (recordingHandler == null) {
            recordingHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        }
        recordingRunnable = new Runnable() {
            @Override
            public void run() {
                if (isRecording && tvRecordingTimer != null) {
                    recordingSeconds++;
                    int minutes = recordingSeconds / 60;
                    int seconds = recordingSeconds % 60;
                    tvRecordingTimer.setText(String.format("%02d:%02d", minutes, seconds));
                    recordingHandler.postDelayed(this, 1000);
                }
            }
        };
        recordingHandler.post(recordingRunnable);
    }

    private void stopRecordingTimer() {
        if (recordingHandler != null && recordingRunnable != null) {
            recordingHandler.removeCallbacks(recordingRunnable);
        }
        recordingSeconds = 0;
    }

    private void startWaveformAnimation() {
        if (tvWaveform == null) return;
        
        android.os.Handler waveformHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        Runnable waveformRunnable = new Runnable() {
            private int frame = 0;
            private final String[] waveforms = {
                "●○○○○", "○●○○○", "○○●○○", "○○○●●", "○○●●○", "○●●○○", "●●○○○"
            };
            
            @Override
            public void run() {
                if (isRecording && tvWaveform != null) {
                    tvWaveform.setText(waveforms[frame % waveforms.length]);
                    frame++;
                    waveformHandler.postDelayed(this, 200);
                }
            }
        };
        waveformHandler.post(waveformRunnable);
    }

    private void stopWaveformAnimation() {
        if (tvWaveform != null) {
            tvWaveform.setText("●●●●●");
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
                    Toast.makeText(DoctorMessagesActivity.this,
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
            android.util.Log.e(TAG, "Error uploading audio", e);
            Toast.makeText(this, "Failed to upload audio: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void sendAudioMessage(String fileName, String audioUrl) {
        if (currentDoctorId == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(audioUrl)) {
            Toast.makeText(this, "Invalid audio URL", Toast.LENGTH_SHORT).show();
            return;
        }

        java.util.Map<String, Object> msg = new java.util.HashMap<>();
        msg.put("text", "🎤 " + fileName + " (" + audioUrl + ")");
        msg.put("senderRole", "DOCTOR");
        msg.put("timestamp", System.currentTimeMillis());

        db.collection("doctorAdminChats")
                .document(currentDoctorId)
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

    private void playAudioMessage(String audioUrl) {
        try {
            // Stop any currently playing audio
            if (mediaPlayer != null) {
                mediaPlayer.stop();
                mediaPlayer.release();
                mediaPlayer = null;
            }

            mediaPlayer = new android.media.MediaPlayer();
            mediaPlayer.setDataSource(audioUrl);
            mediaPlayer.prepareAsync();
            mediaPlayer.setOnPreparedListener(mp -> {
                mp.start();
                Toast.makeText(this, "Playing audio...", Toast.LENGTH_SHORT).show();
            });
            mediaPlayer.setOnCompletionListener(mp -> {
                mp.release();
                mediaPlayer = null;
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                Toast.makeText(this, "Error playing audio", Toast.LENGTH_SHORT).show();
                mp.release();
                mediaPlayer = null;
                return true;
            });
        } catch (Exception e) {
            android.util.Log.e(TAG, "Error playing audio", e);
            Toast.makeText(this, "Cannot play audio: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            if (mediaPlayer != null) {
                mediaPlayer.release();
                mediaPlayer = null;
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
        if (mediaPlayer != null) {
            try {
                mediaPlayer.stop();
                mediaPlayer.release();
            } catch (Exception e) {
                // Ignore
            }
            mediaPlayer = null;
        }
    }
}


