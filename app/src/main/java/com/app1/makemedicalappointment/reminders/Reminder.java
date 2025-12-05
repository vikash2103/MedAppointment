package com.app1.makemedicalappointment.reminders;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "reminders")
public class Reminder {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public String title;
    public long triggerAtMillis;
    public boolean synced;

    public Reminder(String title, long triggerAtMillis, boolean synced) {
        this.title = title;
        this.triggerAtMillis = triggerAtMillis;
        this.synced = synced;
    }
}
