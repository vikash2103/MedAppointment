package com.app1.makemedicalappointment.reminders;

import android.content.Context;
import android.util.Log;

import androidx.lifecycle.LiveData;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

public class ReminderRepository {
    private static final String TAG = "REMINDER_REPO";
    private final ReminderDao dao;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public ReminderRepository(Context c) {
        this.dao = AppDatabase.get(c).reminderDao();
    }

    public LiveData<List<Reminder>> watchAll() {
        return dao.watchAll();
    }

    public void add(Context c, String title, long whenMillis) {
        Executors.newSingleThreadExecutor().execute(() -> {
            Reminder r = new Reminder(title, whenMillis, false);
            long id = dao.insert(r);
            r.id = id;

            // schedule local notification
            ReminderScheduler.schedule(c, r.id, r.title, r.triggerAtMillis);

            // mirror to Firestore (best-effort; will cache offline too)
            tryMirror(r);
        });
    }

    public void tryMirror(Reminder r) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();

        Map<String, Object> m = new HashMap<>();
        m.put("title", r.title);
        m.put("triggerAtMillis", r.triggerAtMillis);
        m.put("localId", r.id);

        db.collection("users").document(uid).collection("reminders")
                .add(m)
                .addOnSuccessListener(ref -> {
                    r.synced = true;
                    Executors.newSingleThreadExecutor().execute(() -> dao.update(r));
                    Log.d(TAG, "Synced reminder localId=" + r.id + " -> " + ref.getId());
                })
                .addOnFailureListener(e -> Log.w(TAG, "Mirror failed localId=" + r.id + " " + e.getMessage()));
    }

    public void pushUnsynced() {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<Reminder> list = dao.findUnsynced();
            for (Reminder r : list) {
                tryMirror(r);
            }
        });
    }
}
