package com.app1.makemedicalappointment.util;

import android.graphics.Bitmap;
import android.util.Log;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

    /**
     * CloudinaryUploader handles image uploads to Cloudinary CDN
     * Uses Cloudinary's unsigned upload API with preset (simpler and more reliable)
     */
public class  CloudinaryUploader {
    
    private static final String TAG = "CloudinaryUploader";
    
    // Cloudinary credentials
    private static final String CLOUD_NAME = "dikimxqwf";
    private static final String API_KEY = "948674969979357";
    private static final String API_SECRET = "pwW70ThgHG8CmNzbuCx8IsV0GuI";
    
    // Cloudinary upload endpoints
    private static final String UPLOAD_URL_IMAGE = "https://api.cloudinary.com/v1_1/" + CLOUD_NAME + "/image/upload";
    // Use 'auto' resource type for documents to work with default UI presets
    private static final String UPLOAD_URL_AUTO = "https://api.cloudinary.com/v1_1/" + CLOUD_NAME + "/auto/upload";
    
    // Upload presets for unsigned uploads (MUST be created in Cloudinary dashboard)
    // Go to: Settings > Upload > Upload presets > Add upload preset
    // Name: ml_profile_images, Signing mode: Unsigned
    private static final String UPLOAD_PRESET_IMAGE = "ml_profile_images";
    // For documents/files – you need to create this preset in Cloudinary
    private static final String UPLOAD_PRESET_DOCUMENT = "ml_documents";
    
    private final OkHttpClient client;
    
    public CloudinaryUploader() {
        this.client = new OkHttpClient();
    }
    
    /**
     * Uploads a Bitmap image to Cloudinary
     * @param bitmap The image bitmap to upload
     * @param callback Callback to handle upload result (success with URL or error)
     */
    public void uploadImage(Bitmap bitmap, UploadCallback callback) {
        if (bitmap == null) {
            callback.onError("Bitmap is null");
            return;
        }
        
        try {
            // Convert bitmap to byte array (JPEG format)
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream);
            byte[] imageBytes = outputStream.toByteArray();

            uploadBytes(imageBytes,
                    "image/jpeg",
                    "profile_image.jpg",
                    "profile_images",
                    "profile_",
                    UPLOAD_PRESET_IMAGE,
                    UPLOAD_URL_IMAGE,
                    callback,
                    "ml_profile_images");

        } catch (Exception e) {
            Log.e(TAG, "Error preparing upload", e);
            callback.onError("Error preparing upload: " + e.getMessage());
        }
    }

    /**
     * Uploads arbitrary document/file bytes to Cloudinary as a raw resource.
     * You must create an unsigned upload preset named "ml_documents" in Cloudinary.
     * 
     * To create the preset:
     * 1. Go to Cloudinary Dashboard > Settings > Upload > Upload presets
     * 2. Create a new preset named "ml_documents"
     * 3. Set Signing mode to "Unsigned"
     * 4. Set Resource type to "Raw" or "Auto"
     */
    public void uploadDocument(byte[] fileBytes, String fileName, UploadCallback callback) {
        if (fileBytes == null || fileBytes.length == 0) {
            callback.onError("File data is empty");
            return;
        }
        if (fileName == null || fileName.isEmpty()) {
            fileName = "document_" + System.currentTimeMillis();
        }

        // Determine MIME type from file extension
        String mimeType = "application/octet-stream";
        if (fileName.contains(".")) {
            String ext = fileName.substring(fileName.lastIndexOf(".") + 1).toLowerCase();
            switch (ext) {
                case "pdf":
                    mimeType = "application/pdf";
                    break;
                case "doc":
                case "docx":
                    mimeType = "application/msword";
                    break;
                case "txt":
                    mimeType = "text/plain";
                    break;
                case "xls":
                case "xlsx":
                    mimeType = "application/vnd.ms-excel";
                    break;
            }
        }

        try {
            Log.d(TAG, "Uploading document: " + fileName + " (" + fileBytes.length + " bytes)");
            uploadBytes(fileBytes,
                    mimeType,
                    fileName,
                    "documents",
                    "doc_",
                    UPLOAD_PRESET_DOCUMENT,
                    UPLOAD_URL_AUTO,
                    callback,
                    "ml_documents");
        } catch (Exception e) {
            Log.e(TAG, "Error preparing document upload", e);
            callback.onError("Error preparing document upload: " + e.getMessage());
        }
    }

    /**
     * Uploads audio file bytes to Cloudinary.
     * Uses the same preset as documents (ml_documents).
     */
    public void uploadAudio(byte[] audioBytes, String fileName, UploadCallback callback) {
        if (audioBytes == null || audioBytes.length == 0) {
            callback.onError("Audio data is empty");
            return;
        }
        if (fileName == null || fileName.isEmpty()) {
            fileName = "voice_" + System.currentTimeMillis() + ".m4a";
        }

        // Determine MIME type from file extension
        String mimeType = "audio/mp4"; // Default to M4A
        if (fileName.contains(".")) {
            String ext = fileName.substring(fileName.lastIndexOf(".") + 1).toLowerCase();
            switch (ext) {
                case "m4a":
                case "mp4":
                    mimeType = "audio/mp4";
                    break;
                case "mp3":
                    mimeType = "audio/mpeg";
                    break;
                case "wav":
                    mimeType = "audio/wav";
                    break;
                case "3gp":
                    mimeType = "audio/3gpp";
                    break;
            }
        }

        try {
            Log.d(TAG, "Uploading audio: " + fileName + " (" + audioBytes.length + " bytes)");
            uploadBytes(audioBytes,
                    mimeType,
                    fileName,
                    "audio",
                    "audio_",
                    UPLOAD_PRESET_DOCUMENT,
                    UPLOAD_URL_AUTO,
                    callback,
                    "ml_documents");
        } catch (Exception e) {
            Log.e(TAG, "Error preparing audio upload", e);
            callback.onError("Error preparing audio upload: " + e.getMessage());
        }
    }

    private void uploadBytes(byte[] bytes,
                             String mimeType,
                             String fileName,
                             String folder,
                             String publicPrefix,
                             String uploadPreset,
                             String uploadUrl,
                             UploadCallback callback,
                             String presetNameForError) {
        // Build multipart form data
        RequestBody fileBody = RequestBody.create(MediaType.parse(mimeType), bytes);
        RequestBody requestBody = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", fileName, fileBody)
                .addFormDataPart("upload_preset", uploadPreset) // Required for unsigned upload
                .addFormDataPart("folder", folder) // Optional: organize uploads in folder
                .addFormDataPart("public_id", publicPrefix + System.currentTimeMillis()) // Unique public ID
                .build();

        // Create request
        Request request = new Request.Builder()
                .url(uploadUrl)
                .post(requestBody)
                .build();

        // Execute request asynchronously
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "Upload failed - Network error", e);
                // Run callback on main thread for UI updates
                android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());
                mainHandler.post(() ->
                        callback.onError("Network error: " + e.getMessage() + "\n\nPlease check your internet connection.")
                );
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String responseBody = response.body() != null ? response.body().string() : "";
                if (response.body() != null) {
                    response.body().close();
                }

                // Run callback on main thread for UI updates
                android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());

                if (!response.isSuccessful()) {
                    Log.e(TAG, "Upload failed with code: " + response.code() + " - " + responseBody);
                    String errorMessage = "Upload failed: HTTP " + response.code();
                    
                    // Try to extract error message from response (handle different JSON formats)
                    try {
                        if (responseBody.contains("\"error\"")) {
                            // Try format: {"error":{"message":"..."}}
                            if (responseBody.contains("\"message\"")) {
                                int msgStart = responseBody.indexOf("\"message\":\"") + 11;
                                int msgEnd = responseBody.indexOf("\"", msgStart);
                                if (msgEnd > msgStart) {
                                    errorMessage = responseBody.substring(msgStart, msgEnd);
                                }
                            } else {
                                // Try format: {"error":"..."}
                                int errorStart = responseBody.indexOf("\"error\":\"") + 9;
                                int errorEnd = responseBody.indexOf("\"", errorStart);
                                if (errorEnd > errorStart) {
                                    errorMessage = responseBody.substring(errorStart, errorEnd);
                                }
                            }
                        } else if (responseBody.trim().startsWith("{")) {
                            // If it's JSON but no error field, show the response
                            errorMessage = "Cloudinary error: " + responseBody;
                        } else if (!responseBody.isEmpty()) {
                            errorMessage = responseBody;
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Error parsing error message", e);
                        errorMessage = "Upload failed: HTTP " + response.code() + " - " + responseBody;
                    }
                    
                    final String finalError = errorMessage;
                    String presetHint = "\n\nNote: Make sure upload preset '" + presetNameForError + "' exists in Cloudinary console.\nFor documents, the preset should allow 'Raw' resource type.";
                    mainHandler.post(() ->
                            callback.onError(finalError + presetHint)
                    );
                    return;
                }

                Log.d(TAG, "Upload response: " + responseBody);

                // Parse response to extract secure_url or url (works for both images and raw files)
                String url = extractFileUrl(responseBody);

                if (url != null && !url.isEmpty()) {
                    Log.d(TAG, "Upload successful: " + url);
                    mainHandler.post(() -> callback.onSuccess(url));
                } else {
                    Log.e(TAG, "Failed to extract URL from response: " + responseBody);
                    mainHandler.post(() ->
                            callback.onError("Failed to extract file URL from Cloudinary response.\n\nResponse: " + responseBody)
                    );
                }
            }
        });
    }
    
    /**
     * Extracts file URL from Cloudinary JSON response (works for both images and raw files)
     */
    private String extractFileUrl(String jsonResponse) {
        try {
            // Simple JSON parsing for secure_url or url field
            // Format: {"secure_url":"https://res.cloudinary.com/...","url":"http://..."}
            int secureUrlIndex = jsonResponse.indexOf("\"secure_url\":\"");
            if (secureUrlIndex != -1) {
                int start = secureUrlIndex + 14; // Length of "secure_url":"
                int end = jsonResponse.indexOf("\"", start);
                if (end != -1) {
                    return jsonResponse.substring(start, end);
                }
            }
            
            // Fallback to url field
            int urlIndex = jsonResponse.indexOf("\"url\":\"");
            if (urlIndex != -1) {
                int start = urlIndex + 7; // Length of "url":"
                int end = jsonResponse.indexOf("\"", start);
                if (end != -1) {
                    return jsonResponse.substring(start, end);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error extracting URL from response", e);
        }
        return null;
    }
    
    /**
     * Callback interface for upload results
     */
    public interface UploadCallback {
        void onSuccess(String imageUrl);
        void onError(String error);
    }
}

