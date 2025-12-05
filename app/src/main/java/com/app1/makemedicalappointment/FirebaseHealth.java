package com.app1.makemedicalappointment;

import android.app.Activity;
import android.util.Log;

import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

/**
 * Simple diagnostics to prove Firebase + Play Services work on a physical phone.
 */
public final class FirebaseHealth {
    private static final String TAG = "FIREBASE_TEST";
    private FirebaseHealth() {}

    public static void checkPlayServices(Activity a) {
        int status = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(a);
        Log.d(TAG, "GooglePlayServices status=" + status + " (" +
                (status == ConnectionResult.SUCCESS ? "SUCCESS" : "NOT_OK") + ")");
    }

    public static void pingFirestore() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference ref = db.collection("_ping").document("android");
        java.util.Map<String,Object> ping = new java.util.HashMap<>();
        ping.put("t", System.currentTimeMillis());
        ping.put("from", "phone_test");

        ref.set(ping)
                .addOnSuccessListener(v -> Log.d(TAG, "Firestore write OK"))
                .addOnFailureListener(e -> Log.e(TAG, "Firestore write FAIL: " + e.getMessage(), e));
    }
}
