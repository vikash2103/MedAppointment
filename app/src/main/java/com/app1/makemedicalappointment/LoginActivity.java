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
import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.Source;

/**
 * Login Activity - Handles login for Patient, Doctor, and Pharmacy roles
 * Patients can register, but Doctor and Pharmacy cannot
 */
public class LoginActivity extends AppCompatActivity {

    private static final String TAG = "LoginActivity";
    private static final int RC_GOOGLE_SIGN_IN = 9001;
    
    private EditText etEmail, etPassword;
    private Button btnLogin;
    private ImageButton btnGoogleLogin, btnFacebookLogin, btnTogglePassword;
    private TextView tvRegisterLink, tvForgetPassword;
    private boolean isPasswordVisible = false;
    
    private GoogleSignInClient googleSignInClient;
    private FirebaseAuth firebaseAuth;
    
    private ActivityResultLauncher<Intent> googleSignInLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);

        firebaseAuth = FirebaseAuth.getInstance();
        
        // Configure Google Sign-In - Use default configuration
        try {
            GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                    .requestEmail()
                    .requestProfile()
                    .build();
            googleSignInClient = GoogleSignIn.getClient(this, gso);
            Log.d(TAG, "Google Sign-In configured");
        } catch (Exception e) {
            Log.e(TAG, "Error configuring Google Sign-In", e);
        }
        
        // Google Sign-In launcher
        googleSignInLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    Log.d(TAG, "Google Sign-In result received. Result code: " + result.getResultCode());
                    Intent data = result.getData();
                    
                    if (data != null) {
                        // Always try to get the account, even if result code is not RESULT_OK
                        Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
                        handleGoogleSignInResult(task);
                    } else {
                        // User might have cancelled or there was an error
                        if (result.getResultCode() == RESULT_CANCELED) {
                            Log.d(TAG, "User cancelled Google Sign-In");
                            // Don't show toast for user cancellation
                        } else {
                            Log.e(TAG, "Google Sign-In result data is null, result code: " + result.getResultCode());
                            // Only show error if it's not a cancellation
                            if (result.getResultCode() != RESULT_CANCELED) {
                                toast("Google Sign-In failed. Please try again.");
                            }
                        }
                    }
                });

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        btnGoogleLogin = findViewById(R.id.btnGoogleLogin);
        btnFacebookLogin = findViewById(R.id.btnFacebookLogin);
        tvRegisterLink = findViewById(R.id.tvRegisterLink);
        tvForgetPassword = findViewById(R.id.tvForgetPassword);
        btnTogglePassword = findViewById(R.id.btnTogglePassword);

        // Pre-fill email if passed from ResetPasswordActivity
        String prefilledEmail = getIntent().getStringExtra("email");
        if (prefilledEmail != null && !prefilledEmail.isEmpty() && etEmail != null) {
            etEmail.setText(prefilledEmail);
        }

        // Password visibility toggle
        if (btnTogglePassword != null) {
            btnTogglePassword.setOnClickListener(v -> togglePasswordVisibility());
        }

        // Forget password link - redirect to ResetPasswordActivity
        if (tvForgetPassword != null) {
            tvForgetPassword.setOnClickListener(v -> {
                Intent intent = new Intent(this, ResetPasswordActivity.class);
                // Pre-fill email if available
                if (etEmail != null && etEmail.getText() != null) {
                    String currentEmail = etEmail.getText().toString().trim();
                    if (!currentEmail.isEmpty()) {
                        intent.putExtra("email", currentEmail);
                    }
                }
                startActivity(intent);
            });
        }

        // Register link - only patients can register
        if (tvRegisterLink != null) {
            tvRegisterLink.setOnClickListener(v -> {
                Intent i = new Intent(this, RegisterActivity.class);
                startActivity(i);
            });
        }

        // Social login buttons
        if (btnGoogleLogin != null) {
            btnGoogleLogin.setOnClickListener(v -> signInWithGoogle());
        }

        if (btnFacebookLogin != null) {
            btnFacebookLogin.setOnClickListener(v -> signInWithFacebook());
        }

        btnLogin.setOnClickListener(v -> doLogin());
    }

    private void doLogin() {
        String email = safe(etEmail);
        String pwd   = safe(etPassword);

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

        FirebaseUtils.auth().signInWithEmailAndPassword(email, pwd)
                .addOnCompleteListener(task -> {
                    btnLogin.setEnabled(true);
                    
                    if (!task.isSuccessful()) {
                        Exception e = task.getException();
                        String errorMsg = "Login failed";
                        
                        if (e != null) {
                            if (e instanceof com.google.firebase.auth.FirebaseAuthException) {
                                String errorCode = ((com.google.firebase.auth.FirebaseAuthException) e).getErrorCode();
                                Log.e("LOGIN", "Auth error code: " + errorCode);
                                
                                switch (errorCode) {
                                    case "ERROR_USER_NOT_FOUND":
                                        errorMsg = "No account found with this email";
                                        etEmail.setError(errorMsg);
                                        break;
                                    case "ERROR_WRONG_PASSWORD":
                                        errorMsg = "Incorrect password";
                                        etPassword.setError(errorMsg);
                                        break;
                                    case "ERROR_INVALID_EMAIL":
                                        errorMsg = "Invalid email format";
                                        etEmail.setError(errorMsg);
                                        break;
                                    case "ERROR_USER_DISABLED":
                                        errorMsg = "This account has been disabled";
                                        break;
                                    case "ERROR_TOO_MANY_REQUESTS":
                                        errorMsg = "Too many login attempts. Try again later";
                                        break;
                                    default:
                                        errorMsg = "Login failed: " + errorCode;
                                }
                            } else if (e instanceof com.google.firebase.FirebaseNetworkException) {
                                errorMsg = "Network error. Check your internet connection.";
                            } else {
                                errorMsg = "Login failed: " + e.getMessage();
                            }
                        }
                        toast(errorMsg);
                        return;
                    }

                    // Login successful
                    var authResult = task.getResult();
                    if (authResult != null && authResult.getUser() != null) {
                        String uid = authResult.getUser().getUid();
                        Log.d("LOGIN", "Login successful, uid: " + uid);

                        // Try server first, fallback to cache (for offline)
                        FirebaseUtils.userDoc(uid).get(Source.SERVER)
                                .addOnCompleteListener(serverTask -> {
                                    if (serverTask.isSuccessful() && serverTask.getResult() != null 
                                            && serverTask.getResult().exists()) {
                                        String userRole = serverTask.getResult().getString("role");
                                        if (userRole != null) {
                                            route(userRole);
                                        } else {
                                            // Fallback: try cache
                                            loadFromCache(uid);
                                        }
                                    } else {
                                        // Fallback to cache
                                        loadFromCache(uid);
                                    }
                                });
                    } else {
                        toast("Login failed: User data is null");
                    }
                });
    }

    private void loadFromCache(String uid) {
        FirebaseUtils.userDoc(uid).get(Source.CACHE)
                .addOnCompleteListener(cacheTask -> {
                    if (cacheTask.isSuccessful() && cacheTask.getResult() != null 
                            && cacheTask.getResult().exists()) {
                        String userRole = cacheTask.getResult().getString("role");
                        if (userRole != null) {
                            route(userRole);
                        } else {
                            toast("Profile missing role. Please re-register.");
                            FirebaseUtils.auth().signOut();
                        }
                    } else {
                        toast("Profile not found. Please register first.");
                        FirebaseUtils.auth().signOut();
                    }
                });
    }

    private void togglePasswordVisibility() {
        if (etPassword == null) return;
        
        if (isPasswordVisible) {
            // Hide password
            etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            btnTogglePassword.setImageResource(android.R.drawable.ic_menu_view);
        } else {
            // Show password
            etPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            btnTogglePassword.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        }
        isPasswordVisible = !isPasswordVisible;
        
        // Move cursor to end
        etPassword.setSelection(etPassword.getText().length());
    }

    private void signInWithGoogle() {
        if (googleSignInClient == null) {
            try {
                GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                        .requestEmail()
                        .requestProfile()
                        .build();
                googleSignInClient = GoogleSignIn.getClient(this, gso);
            } catch (Exception e) {
                Log.e(TAG, "Error initializing Google Sign-In", e);
                toast("Google Sign-In is not available. Please use email login.");
                return;
            }
        }
        
        try {
            Intent signInIntent = googleSignInClient.getSignInIntent();
            googleSignInLauncher.launch(signInIntent);
        } catch (Exception e) {
            Log.e(TAG, "Error launching Google Sign-In", e);
            toast("Error opening Google Sign-In. Please use email login.");
        }
    }
    
    private void handleGoogleSignInResult(Task<GoogleSignInAccount> completedTask) {
        Log.d(TAG, "Handling Google Sign-In result. Task complete: " + completedTask.isComplete() + ", Successful: " + completedTask.isSuccessful());
        
        if (!completedTask.isSuccessful()) {
            Exception exception = completedTask.getException();
            if (exception instanceof ApiException) {
                ApiException apiException = (ApiException) exception;
                int statusCode = apiException.getStatusCode();
                Log.e(TAG, "Google Sign-In failed with status code: " + statusCode);
                
                if (statusCode == 12500) {
                    // Sign-in cancelled by user
                    Log.d(TAG, "User cancelled Google Sign-In");
                    // Don't show toast for cancellation
                    return;
                } else if (statusCode == 10) {
                    toast("Google Sign-In not available. Please configure in Firebase Console.");
                } else {
                    toast("Google Sign-In failed. Please try again.");
                }
            } else {
                Log.e(TAG, "Google Sign-In failed with exception", exception);
                toast("Google Sign-In failed. Please try again.");
            }
            return;
        }
        
        try {
            GoogleSignInAccount account = completedTask.getResult(ApiException.class);
            Log.d(TAG, "Google account received: " + (account != null ? "yes" : "no"));
            
            if (account != null) {
                String email = account.getEmail();
                String name = account.getDisplayName();
                if (name == null || name.isEmpty()) {
                    name = account.getGivenName() != null ? account.getGivenName() : "User";
                }
                
                Log.d(TAG, "Google account email: " + email + ", name: " + name);
                
                if (email != null && !email.isEmpty()) {
                    // Check if user exists in Firestore
                    checkUserAndProceed(email, name);
                } else {
                    Log.e(TAG, "Email is null or empty from Google account");
                    toast("Could not get email from Google account");
                }
            } else {
                Log.e(TAG, "Google Sign-In account is null");
                toast("Could not get Google account information");
            }
        } catch (ApiException e) {
            Log.e(TAG, "Google sign in failed with ApiException", e);
            int statusCode = e.getStatusCode();
            if (statusCode == 12500) {
                // User cancelled
                Log.d(TAG, "User cancelled Google Sign-In");
                // Don't show toast for cancellation
            } else if (statusCode == 10) {
                toast("Google Sign-In not available. Please configure in Firebase Console.");
            } else {
                toast("Google Sign-In failed. Please try again.");
            }
        }
    }
    
    private void checkUserAndProceed(String email, String name) {
        Log.d(TAG, "Checking user with email: " + email);
        
        // Check if user exists in Firestore by email
        FirebaseUtils.db().collection("users")
                .whereEqualTo("email", email)
                .limit(1)
                .get()
                .addOnCompleteListener(task -> {
                    Log.d(TAG, "Firestore query completed. Success: " + task.isSuccessful());
                    
                    if (task.isSuccessful() && task.getResult() != null) {
                        boolean userExists = !task.getResult().isEmpty();
                        Log.d(TAG, "User exists in Firestore: " + userExists);
                        
                        if (userExists) {
                            // User exists in Firestore
                            var doc = task.getResult().getDocuments().get(0);
                            String uid = doc.getId();
                            String role = doc.getString("role");
                            if (role == null) {
                                role = "PATIENT";
                            }
                            
                            Log.d(TAG, "User found in Firestore - UID: " + uid + ", Role: " + role);
                            
                            // Pre-fill email and show message
                            runOnUiThread(() -> {
                                if (etEmail != null) {
                                    etEmail.setText(email);
                                }
                                toast("Account found! Please enter your password to login.");
                                
                                // Focus on password field
                                if (etPassword != null) {
                                    etPassword.requestFocus();
                                }
                            });
                        } else {
                            // User doesn't exist, go to Register page
                            Log.d(TAG, "User not found in Firestore, redirecting to Register");
                            runOnUiThread(() -> {
                                Intent registerIntent = new Intent(this, RegisterActivity.class);
                                registerIntent.putExtra("prefill_email", email);
                                registerIntent.putExtra("prefill_name", name);
                                startActivity(registerIntent);
                            });
                        }
                    } else {
                        Exception exception = task.getException();
                        Log.e(TAG, "Error checking user in Firestore", exception);
                        
                        // On error, go to Register page as fallback
                        runOnUiThread(() -> {
                            toast("Checking account... Redirecting to register.");
                            Intent registerIntent = new Intent(this, RegisterActivity.class);
                            registerIntent.putExtra("prefill_email", email);
                            registerIntent.putExtra("prefill_name", name);
                            startActivity(registerIntent);
                        });
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Firestore query failed", e);
                    // On error, go to Register page as fallback
                    runOnUiThread(() -> {
                        toast("Error checking account. Redirecting to register.");
                        Intent registerIntent = new Intent(this, RegisterActivity.class);
                        registerIntent.putExtra("prefill_email", email);
                        registerIntent.putExtra("prefill_name", name);
                        startActivity(registerIntent);
                    });
                });
    }
    
    private void signInWithFacebook() {
        Toast.makeText(this, "Facebook login coming soon", Toast.LENGTH_SHORT).show();
    }
    
    private void checkAndCreateUserProfile(FirebaseUser user) {
        final String uid = user.getUid();
        final String email = user.getEmail();
        String displayName = user.getDisplayName();
        final String name = (displayName != null && !displayName.isEmpty()) 
                ? displayName 
                : (email != null ? email.split("@")[0] : "User");
        
        // Check if user profile exists
        FirebaseUtils.userDoc(uid).get(Source.SERVER)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful() && task.getResult() != null && task.getResult().exists()) {
                        // User exists, get role and route
                        String role = task.getResult().getString("role");
                        if (role != null) {
                            route(role);
                        } else {
                            // No role found, create default PATIENT profile
                            createUserProfile(uid, email,  name, "PATIENT");
                        }
                    } else {
                        // User doesn't exist, create PATIENT profile
                        createUserProfile(uid, email, name, "PATIENT");
                    }
                });
    }
    
    private void createUserProfile(String uid, String email, String name, String role) {
        java.util.Map<String, Object> userData = new java.util.HashMap<>();
        userData.put("uid", uid);
        userData.put("name", name);
        userData.put("email", email != null ? email : "");
        userData.put("role", role);
        userData.put("phone", "");
        userData.put("createdAt", System.currentTimeMillis());
        
        FirebaseUtils.userDoc(uid).set(userData)
                .addOnSuccessListener(v -> {
                    toast("Account created successfully!");
                    route(role);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error creating user profile", e);
                    toast("Account created but profile save failed. Please try again.");
                    route(role); // Still route even if Firestore save fails
                });
    }

    private String safe(EditText et) { return et.getText()==null ? "" : et.getText().toString().trim(); }
    private void toast(String s){ Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private void route(String role) {
        Intent i;
        if ("ADMIN".equals(role)) {
            i = new Intent(this, AdminDashboardActivity.class);
        } else if ("DOCTOR".equals(role)) {
            i = new Intent(this, DoctorDashboardActivity.class);
        } else if ("PHARMACY".equals(role)) {
            i = new Intent(this, PharmacyDashboardActivity.class);
        } else {
            // Default to Patient
            i = new Intent(this, PatientDashboardActivity.class);
        }
        startActivity(i);
        finish();
    }
}
