package com.app1.makemedicalappointment;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.app1.makemedicalappointment.databinding.ActivityRegisterBinding;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthException;

public class RegisterActivity extends AppCompatActivity {

    private static final String TAG = "AUTH_REGISTER";
    private ActivityRegisterBinding binding;
    private boolean isPasswordVisible = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Role from Welcome - MUST be PATIENT (no registration for Doctor/Pharmacy)
        String role = getIntent().getStringExtra(WelcomeActivity.EXTRA_ROLE);
        if (role == null || !"PATIENT".equals(role)) {
            role = "PATIENT"; // Force PATIENT role
        }

        // Pre-fill email and name from Google Sign-In (if available)
        String prefilledEmail = getIntent().getStringExtra("prefill_email");
        String prefilledName = getIntent().getStringExtra("prefill_name");
        if (prefilledEmail != null && !prefilledEmail.isEmpty() && binding.etEmail != null) {
            binding.etEmail.setText(prefilledEmail);
        }
        if (prefilledName != null && !prefilledName.isEmpty() && binding.etFullName != null) {
            binding.etFullName.setText(prefilledName);
        }

        // Password visibility toggle
        if (binding.btnTogglePassword != null) {
            binding.btnTogglePassword.setOnClickListener(v -> togglePasswordVisibility());
        }

        binding.btnRegister.setOnClickListener(v -> createAccount());

        binding.tvLoginLink.setOnClickListener(v -> {
            Intent i = new Intent(this, LoginActivity.class);
            startActivity(i);
            finish();
        });
    }

    private void togglePasswordVisibility() {
        if (binding.etPassword == null) return;
        
        if (isPasswordVisible) {
            // Hide password
            binding.etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            binding.btnTogglePassword.setImageResource(android.R.drawable.ic_menu_view);
        } else {
            // Show password
            binding.etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            binding.btnTogglePassword.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        }
        isPasswordVisible = !isPasswordVisible;
        
        // Move cursor to end
        binding.etPassword.setSelection(binding.etPassword.getText().length());
    }

    private void createAccount() {
        String name  = safe(binding.etFullName.getText());
        String phone = safe(binding.etPhone.getText());
        String email = safe(binding.etEmail.getText());
        String pwd   = safe(binding.etPassword.getText());
        // Only allow PATIENT registration - this is enforced
        String role  = "PATIENT";

        // Validate email format
        if (TextUtils.isEmpty(email) || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.setError("Enter a valid email address");
            return;
        }

        if (TextUtils.isEmpty(name)) {
            binding.etFullName.setError("Name is required");
            return;
        }

        if (TextUtils.isEmpty(phone)) {
            binding.etPhone.setError("Phone is required");
            return;
        }

        if (TextUtils.isEmpty(pwd) || pwd.length() < 6) {
            binding.etPassword.setError("Password must be at least 6 characters");
            return;
        }

        setEnabled(false);
        Log.d(TAG, "createUserWithEmail start email=" + email + " role=" + role);

        FirebaseUtils.auth().createUserWithEmailAndPassword(email, pwd)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        var authResult = task.getResult();
                        if (authResult != null && authResult.getUser() != null) {
                            String uid = authResult.getUser().getUid();
                            Log.d(TAG, "Auth createUser SUCCESS uid=" + uid);

                            // Create user data as Map for Firestore
                            java.util.Map<String, Object> userData = new java.util.HashMap<>();
                            userData.put("uid", uid);
                            userData.put("name", name);
                            userData.put("phone", phone);
                            userData.put("email", email);
                            userData.put("role", role);
                            userData.put("createdAt", System.currentTimeMillis());

                            // Save to Firestore
                            FirebaseUtils.userDoc(uid).set(userData)
                                    .addOnSuccessListener(v -> {
                                        Log.d(TAG, "Firestore profile write SUCCESS uid=" + uid);
                                        toast("Registered successfully!");
                                        setEnabled(true);
                                        route(role);
                                        finish();
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e(TAG, "Firestore profile write FAIL: " + e.getMessage(), e);
                                        toast("Account created but profile save failed: " + e.getMessage());
                                        setEnabled(true);
                                        // Still route to dashboard even if Firestore fails
                                        route(role);
                                        finish();
                                    });
                        } else {
                            Log.e(TAG, "Auth result or user is null");
                            toast("Registration failed: User creation returned null");
                            setEnabled(true);
                        }
                    } else {
                        setEnabled(true);
                        Exception e = task.getException();
                        String errorMsg = "Registration failed";
                        
                        if (e != null) {
                            if (e instanceof FirebaseAuthException) {
                                String errorCode = ((FirebaseAuthException) e).getErrorCode();
                                Log.e(TAG, "Auth createUser FAIL code=" + errorCode + " msg=" + e.getMessage(), e);
                                
                                switch (errorCode) {
                                    case "ERROR_EMAIL_ALREADY_IN_USE":
                                        errorMsg = "Email already registered. Please login.";
                                        binding.etEmail.setError(errorMsg);
                                        break;
                                    case "ERROR_INVALID_EMAIL":
                                        errorMsg = "Invalid email format";
                                        binding.etEmail.setError(errorMsg);
                                        break;
                                    case "ERROR_WEAK_PASSWORD":
                                        errorMsg = "Password is too weak";
                                        binding.etPassword.setError(errorMsg);
                                        break;
                                    default:
                                        errorMsg = "Registration failed: " + errorCode;
                                }
                            } else if (e instanceof FirebaseNetworkException) {
                                errorMsg = "Network error. Check your internet connection.";
                                Log.e(TAG, "Network error", e);
                            } else {
                                errorMsg = "Registration failed: " + e.getMessage();
                                Log.e(TAG, "Registration error", e);
                            }
                        }
                        toast(errorMsg);
                    }
                });
    }

    private void setEnabled(boolean en) {
        binding.btnRegister.setEnabled(en);
        binding.etFullName.setEnabled(en);
        binding.etPhone.setEnabled(en);
        binding.etEmail.setEnabled(en);
        binding.etPassword.setEnabled(en);
    }

    private String safe(CharSequence cs) { return cs == null ? "" : cs.toString().trim(); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private void route(String role) {
        Intent i;
        if ("DOCTOR".equals(role))      i = new Intent(this, DoctorDashboardActivity.class);
        else if ("PHARMACY".equals(role)) i = new Intent(this, PharmacyDashboardActivity.class);
        else                               i = new Intent(this, PatientDashboardActivity.class);
        startActivity(i);
    }
}
