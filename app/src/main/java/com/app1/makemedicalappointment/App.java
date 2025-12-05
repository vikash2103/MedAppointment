package com.app1.makemedicalappointment;

import android.app.Application;
import android.util.Log;
import com.google.firebase.FirebaseApp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;

public class App extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            Log.e("APP_CRASH", "Uncaught in " + t.getName() + ": " + e.getMessage(), e);
        });
        try {
            FirebaseApp.initializeApp(this);
            FirebaseFirestore.getInstance().setFirestoreSettings(
                    new FirebaseFirestoreSettings.Builder().setPersistenceEnabled(true).build()
            );
            Log.d("APP", "App.onCreate OK");
        } catch (Exception e) {
            Log.e("APP", "App.onCreate FAILED: " + e.getMessage(), e);
        }
    }
}
