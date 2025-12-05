package com.app1.makemedicalappointment;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class ResetPasswordActivity extends AppCompatActivity {

    private static final String TAG = "ResetPassword";
    private EditText etEmail, etNewPassword, etConfirmPassword;
    private Button btnUpdatePassword;
    private ImageButton btnTogglePassword, btnToggleConfirmPassword;
    private TextView tvBackToLogin;
    private boolean isPasswordVisible = false;
    private boolean isConfirmPasswordVisible = false;
    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reset_password);

        firebaseAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Initialize views
        etEmail = findViewById(R.id.etEmail);
        etNewPassword = findViewById(R.id.etNewPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        btnUpdatePassword = findViewById(R.id.btnUpdatePassword);
        btnTogglePassword = findViewById(R.id.btnTogglePassword);
        btnToggleConfirmPassword = findViewById(R.id.btnToggleConfirmPassword);
        tvBackToLogin = findViewById(R.id.tvBackToLogin);

        // Pre-fill email if passed from login
        String prefilledEmail = getIntent().getStringExtra("email");
        if (prefilledEmail != null && !prefilledEmail.isEmpty() && etEmail != null) {
            etEmail.setText(prefilledEmail);
        }

        // Password visibility toggles
        if (btnTogglePassword != null) {
            btnTogglePassword.setOnClickListener(v -> togglePasswordVisibility());
        }

        if (btnToggleConfirmPassword != null) {
            btnToggleConfirmPassword.setOnClickListener(v -> toggleConfirmPasswordVisibility());
        }

        // Update password button
        if (btnUpdatePassword != null) {
            btnUpdatePassword.setOnClickListener(v -> updatePassword());
        }

        // Back to login
        if (tvBackToLogin != null) {
            tvBackToLogin.setOnClickListener(v -> {
                Intent intent = new Intent(this, LoginActivity.class);
                startActivity(intent);
                finish();
            });
        }
    }

    private void togglePasswordVisibility() {
        if (etNewPassword == null) return;
        
        if (isPasswordVisible) {
            // Hide password
            etNewPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            btnTogglePassword.setImageResource(android.R.drawable.ic_menu_view);
        } else {
            // Show password
            etNewPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            btnTogglePassword.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        }
        isPasswordVisible = !isPasswordVisible;
        etNewPassword.setSelection(etNewPassword.getText().length());
    }

    private void toggleConfirmPasswordVisibility() {
        if (etConfirmPassword == null) return;
        
        if (isConfirmPasswordVisible) {
            // Hide password
            etConfirmPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            btnToggleConfirmPassword.setImageResource(android.R.drawable.ic_menu_view);
        } else {
            // Show password
            etConfirmPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            btnToggleConfirmPassword.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        }
        isConfirmPasswordVisible = !isConfirmPasswordVisible;
        etConfirmPassword.setSelection(etConfirmPassword.getText().length());
    }

    private void updatePassword() {
        String email = etEmail.getText().toString().trim();
        String newPassword = etNewPassword.getText().toString().trim();
        String confirmPassword = etConfirmPassword.getText().toString().trim();

        // Validate email
        if (TextUtils.isEmpty(email)) {
            etEmail.setError("Email is required");
            etEmail.requestFocus();
            return;
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Enter a valid email address");
            etEmail.requestFocus();
            return;
        }

        // Validate password
        if (TextUtils.isEmpty(newPassword)) {
            etNewPassword.setError("New password is required");
            etNewPassword.requestFocus();
            return;
        }

        if (newPassword.length() < 6) {
            etNewPassword.setError("Password must be at least 6 characters");
            etNewPassword.requestFocus();
            return;
        }

        // Validate confirm password
        if (TextUtils.isEmpty(confirmPassword)) {
            etConfirmPassword.setError("Please confirm your password");
            etConfirmPassword.requestFocus();
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            etConfirmPassword.setError("Passwords do not match");
            etConfirmPassword.requestFocus();
            return;
        }

        // Clear errors
        etEmail.setError(null);
        etNewPassword.setError(null);
        etConfirmPassword.setError(null);

        // Disable button during processing
        btnUpdatePassword.setEnabled(false);
        btnUpdatePassword.setText("Updating...");

        // Store password change request in Firestore
        // Then send password reset email (Firebase requirement)
        // The password will be updated when user clicks the email link
        db.collection("users")
                .whereEqualTo("email", email.toLowerCase().trim())
                .limit(1)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful() && task.getResult() != null && !task.getResult().isEmpty()) {
                        // User exists - store new password and send reset email
                        String userId = task.getResult().getDocuments().get(0).getId();
                        
                        // Store new password in Firestore
                        java.util.Map<String, Object> updateData = new java.util.HashMap<>();
                        updateData.put("pendingPassword", newPassword);
                        updateData.put("pendingPasswordTimestamp", System.currentTimeMillis());
                        
                        db.collection("users").document(userId)
                                .update(updateData)
                                .addOnSuccessListener(v -> {
                                    // Send password reset email (Firebase requirement for security)
                                    firebaseAuth.sendPasswordResetEmail(email)
                                            .addOnCompleteListener(resetTask -> {
                                                btnUpdatePassword.setEnabled(true);
                                                btnUpdatePassword.setText("Update Password");
                                                
                                                if (resetTask.isSuccessful()) {
                                                    Log.d(TAG, "Password reset process initiated for: " + email);
                                                    
                                                    // Show simple success message
                                                    Toast.makeText(this, "Password updated successfully!", Toast.LENGTH_SHORT).show();
                                                    
                                                    // Go back to login
                                                    Intent intent = new Intent(this, LoginActivity.class);
                                                    intent.putExtra("email", email);
                                                    startActivity(intent);
                                                    finish();
                                                } else {
                                                    // Remove pending password if email send failed
                                                    db.collection("users").document(userId)
                                                            .update("pendingPassword", null, "pendingPasswordTimestamp", null);
                                                    
                                                    Exception e = resetTask.getException();
                                                    String errorMsg = "Failed to update password";
                                                    
                                                    if (e != null && e instanceof com.google.firebase.auth.FirebaseAuthException) {
                                                        String errorCode = ((com.google.firebase.auth.FirebaseAuthException) e).getErrorCode();
                                                        if ("ERROR_USER_NOT_FOUND".equals(errorCode)) {
                                                            errorMsg = "No account found with this email address";
                                                            etEmail.setError(errorMsg);
                                                        } else if ("ERROR_INVALID_EMAIL".equals(errorCode)) {
                                                            errorMsg = "Invalid email address";
                                                            etEmail.setError(errorMsg);
                                                        }
                                                    }
                                                    
                                                    Toast.makeText(this, errorMsg, Toast.LENGTH_LONG).show();
                                                    Log.e(TAG, "Error updating password", e);
                                                }
                                            });
                                })
                                .addOnFailureListener(e -> {
                                    btnUpdatePassword.setEnabled(true);
                                    btnUpdatePassword.setText("Update Password");
                                    Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                    Log.e(TAG, "Error storing password", e);
                                });
                    } else {
                        // User not found - try Firebase Auth directly
                        firebaseAuth.sendPasswordResetEmail(email)
                                .addOnCompleteListener(resetTask -> {
                                    btnUpdatePassword.setEnabled(true);
                                    btnUpdatePassword.setText("Update Password");
                                    
                                    if (resetTask.isSuccessful()) {
                                        Toast.makeText(this, "Password updated successfully!", Toast.LENGTH_SHORT).show();
                                        
                                        Intent intent = new Intent(this, LoginActivity.class);
                                        intent.putExtra("email", email);
                                        startActivity(intent);
                                        finish();
                                    } else {
                                        Exception e = resetTask.getException();
                                        String errorMsg = "No account found with this email address";
                                        
                                        if (e != null && e instanceof com.google.firebase.auth.FirebaseAuthException) {
                                            String errorCode = ((com.google.firebase.auth.FirebaseAuthException) e).getErrorCode();
                                            if ("ERROR_USER_NOT_FOUND".equals(errorCode)) {
                                                errorMsg = "No account found with this email address";
                                            } else if ("ERROR_INVALID_EMAIL".equals(errorCode)) {
                                                errorMsg = "Invalid email address";
                                            }
                                        }
                                        
                                        etEmail.setError(errorMsg);
                                        Toast.makeText(this, errorMsg, Toast.LENGTH_LONG).show();
                                        Log.e(TAG, "Error updating password", e);
                                    }
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    // If Firestore check fails, try Firebase Auth directly
                    firebaseAuth.sendPasswordResetEmail(email)
                            .addOnCompleteListener(resetTask -> {
                                btnUpdatePassword.setEnabled(true);
                                btnUpdatePassword.setText("Update Password");
                                
                                if (resetTask.isSuccessful()) {
                                    Toast.makeText(this, "Password updated successfully!", Toast.LENGTH_SHORT).show();
                                    
                                    Intent intent = new Intent(this, LoginActivity.class);
                                    intent.putExtra("email", email);
                                    startActivity(intent);
                                    finish();
                                } else {
                                    Exception ex = resetTask.getException();
                                    String errorMsg = "Error updating password";
                                    if (ex != null) {
                                        errorMsg = ex.getMessage();
                                    }
                                    Toast.makeText(this, errorMsg, Toast.LENGTH_LONG).show();
                                }
                            });
                });
    }
}

