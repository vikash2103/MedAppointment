package com.app1.makemedicalappointment;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

/**
 * Admin Login Activity - Only allows users with role="ADMIN" in Firestore to login
 */
public class AdminLoginActivity extends AppCompatActivity {

    private static final String TAG = "AdminLogin";
    private EditText etEmail, etPassword;
    private Button btnLogin;
    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_login);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);

        // Back button
        if (findViewById(R.id.btnBack) != null) {
            findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        }

        btnLogin.setOnClickListener(v -> doLogin());
    }

    private void doLogin() {
        String email = safe(etEmail);
        String pwd = safe(etPassword);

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

        if (TextUtils.isEmpty(pwd)) {
            etPassword.setError("Password is required");
            etPassword.requestFocus();
            return;
        }

        btnLogin.setEnabled(false);
        etEmail.setError(null);
        etPassword.setError(null);

        auth.signInWithEmailAndPassword(email, pwd)
                .addOnCompleteListener(task -> {
                    btnLogin.setEnabled(true);

                    if (!task.isSuccessful()) {
                        Exception e = task.getException();
                        String errorMsg = "Login failed";
                        if (e != null) {
                            if (e instanceof com.google.firebase.auth.FirebaseAuthException) {
                                String errorCode = ((com.google.firebase.auth.FirebaseAuthException) e).getErrorCode();
                                switch (errorCode) {
                                    case "ERROR_USER_NOT_FOUND":
                                        errorMsg = "No account found with this email";
                                        break;
                                    case "ERROR_WRONG_PASSWORD":
                                        errorMsg = "Incorrect password";
                                        break;
                                    default:
                                        errorMsg = "Login failed: " + errorCode;
                                }
                            } else {
                                errorMsg = "Login failed: " + e.getMessage();
                            }
                        }
                        Toast.makeText(this, errorMsg, Toast.LENGTH_LONG).show();
                        return;
                    }

                    // Login successful - verify admin role
                    FirebaseUser user = auth.getCurrentUser();
                    if (user != null) {
                        String uid = user.getUid();
                        Log.d(TAG, "Login successful, checking admin role for uid: " + uid);

                        // Check role from Firestore
                        db.collection("users").document(uid).get(Source.SERVER)
                                .addOnCompleteListener(roleTask -> {
                                    if (roleTask.isSuccessful() && roleTask.getResult() != null
                                            && roleTask.getResult().exists()) {
                                        String role = roleTask.getResult().getString("role");
                                        if ("ADMIN".equals(role)) {
                                            // User is admin - proceed to admin dashboard
                                            Log.d(TAG, "Admin role confirmed");
                                            Intent i = new Intent(this, AdminDashboardActivity.class);
                                            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                                            try {
                                                startActivity(i);
                                                finish();
                                            } catch (Exception e) {
                                                Log.e(TAG, "Error starting AdminDashboardActivity", e);
                                                Toast.makeText(this, "Error opening dashboard: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                            }
                                        } else {
                                            // User is not admin - sign out and show error
                                            Log.w(TAG, "User is not admin, role: " + role);
                                            auth.signOut();
                                            Toast.makeText(this, "Access denied. Admin privileges required.", Toast.LENGTH_LONG).show();
                                        }
                                    } else {
                                        // No profile found
                                        auth.signOut();
                                        Toast.makeText(this, "Admin profile not found.", Toast.LENGTH_LONG).show();
                                    }
                                });
                    } else {
                        Toast.makeText(this, "Login failed: User data is null", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private String safe(EditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }
}

