package com.app1.makemedicalappointment;

import java.util.HashMap;
import java.util.Map;

public class Appointment {
    public String id; // Firestore document ID
    public String patientId;
    public String patientName;
    public String patientEmail;
    public String patientPhone;
    public String doctorId; // Can be null/empty for "any available doctor"
    public String doctorName; // Optional
    public long appointmentDateMillis;
    public String reason; // Appointment reason/purpose
    public String status; // PENDING, CONFIRMED, CANCELLED, COMPLETED
    public long createdAtMillis;
    public String notes; // Doctor's notes (optional)

    public Appointment() {
        // Default constructor for Firestore
    }

    public Appointment(String patientId, String patientName, String patientEmail, 
                      String patientPhone, long appointmentDateMillis, String reason) {
        this.patientId = patientId;
        this.patientName = patientName;
        this.patientEmail = patientEmail;
        this.patientPhone = patientPhone;
        this.appointmentDateMillis = appointmentDateMillis;
        this.reason = reason;
        this.status = "PENDING";
        this.createdAtMillis = System.currentTimeMillis();
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("patientId", patientId);
        map.put("patientName", patientName);
        map.put("patientEmail", patientEmail);
        map.put("patientPhone", patientPhone);
        map.put("doctorId", doctorId != null ? doctorId : "");
        map.put("doctorName", doctorName != null ? doctorName : "");
        map.put("appointmentDateMillis", appointmentDateMillis);
        map.put("reason", reason);
        map.put("status", status);
        map.put("createdAtMillis", createdAtMillis);
        map.put("notes", notes != null ? notes : "");
        return map;
    }

    public static Appointment fromMap(Map<String, Object> map) {
        Appointment a = new Appointment();
        a.id = (String) map.get("id");
        a.patientId = (String) map.get("patientId");
        a.patientName = (String) map.get("patientName");
        a.patientEmail = (String) map.get("patientEmail");
        a.patientPhone = (String) map.get("patientPhone");
        a.doctorId = (String) map.get("doctorId");
        a.doctorName = (String) map.get("doctorName");
        
        Object dateObj = map.get("appointmentDateMillis");
        if (dateObj instanceof Long) {
            a.appointmentDateMillis = (Long) dateObj;
        } else if (dateObj instanceof Number) {
            a.appointmentDateMillis = ((Number) dateObj).longValue();
        }
        
        a.reason = (String) map.get("reason");
        a.status = (String) map.get("status");
        
        Object createdAtObj = map.get("createdAtMillis");
        if (createdAtObj instanceof Long) {
            a.createdAtMillis = (Long) createdAtObj;
        } else if (createdAtObj instanceof Number) {
            a.createdAtMillis = ((Number) createdAtObj).longValue();
        }
        
        a.notes = (String) map.get("notes");
        return a;
    }
}

