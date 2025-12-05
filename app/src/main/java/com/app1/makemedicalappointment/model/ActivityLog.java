package com.app1.makemedicalappointment.model;

import com.google.firebase.Timestamp;

public class ActivityLog {
    private String id;
    private String action; // e.g., "Created Doctor", "Deleted User"
    private String description; // e.g., "Created doctor account for John Doe"
    private Timestamp timestamp;
    private String adminId;

    public ActivityLog() {
        // Required for Firestore
    }

    public ActivityLog(String action, String description, Timestamp timestamp, String adminId) {
        this.action = action;
        this.description = description;
        this.timestamp = timestamp;
        this.adminId = adminId;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Timestamp getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Timestamp timestamp) {
        this.timestamp = timestamp;
    }

    public String getAdminId() {
        return adminId;
    }

    public void setAdminId(String adminId) {
        this.adminId = adminId;
    }
}
