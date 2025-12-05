package com.app1.makemedicalappointment.reminders;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface ReminderDao {
    @Insert long insert(Reminder r);
    @Update int update(Reminder r);

    @Query("SELECT * FROM reminders ORDER BY triggerAtMillis ASC")
    LiveData<List<Reminder>> watchAll();

    @Query("SELECT * FROM reminders WHERE synced=0")
    List<Reminder> findUnsynced();
}
