package com.app1.makemedicalappointment.reminders;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.app.NotificationCompat;

import com.app1.makemedicalappointment.R;

public class ReminderReceiver extends BroadcastReceiver {
    private static final String CH_ID = "medappointment_reminders";

    @Override
    public void onReceive(Context context, Intent intent) {
        String title = intent.getStringExtra("title");

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(
                        CH_ID, "Medicine Reminders", NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }

            NotificationCompat.Builder b = new NotificationCompat.Builder(context, CH_ID)
                    .setSmallIcon(R.drawable.ic_notification) // add a 24x24dp icon in drawable
                    .setContentTitle("Medicine Reminder")
                    .setContentText(title)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH);

            nm.notify((int) System.currentTimeMillis(), b.build());
        }
    }
}
