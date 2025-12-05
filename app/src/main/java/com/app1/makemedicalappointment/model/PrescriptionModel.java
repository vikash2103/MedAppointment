package com.app1.makemedicalappointment.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PrescriptionModel {
    public String id;
    public String patientId;
    public String patientName;
    public String doctorId;
    public String doctorName;
    public String appointmentId;
    public String reason; // Reason for visit
    public String status;
    public long issuedAt;
    public Long fulfilledAt;
    public String pharmacyId; // Selected pharmacy ID
    public String pharmacyName; // Selected pharmacy name
    public String pharmacyAddress; // Pharmacy address (shown after fulfillment)
    public String patientMessage; // Doctor's message/instructions for the patient
    public boolean showMessageToPharmacy; // Whether to show the message to pharmacy
    // True when this prescription is an update created from a COMPLETED visit
    // (doctor has already issued at least one prescription for this appointment)
    public boolean updated;
    public List<Medication> medications = new ArrayList<>();
    // Patient-side soft delete: hide from dashboard but keep in history
    public boolean deletedFromPatientDashboard;
    public Long deletedAt;

    public static class Medication {
        public String name;
        public String dosage;
        public String duration; // e.g., "1 day", "2 days", "1 week", "2 weeks", "1 year"

        public Medication() {}

        public Medication(String name, String dosage, String duration) {
            this.name = name;
            this.dosage = dosage;
            this.duration = duration;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> map = new HashMap<>();
            map.put("name", name);
            map.put("dosage", dosage);
            map.put("duration", duration);
            return map;
        }
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("patientId", patientId);
        map.put("patientName", patientName);
        map.put("doctorId", doctorId);
        map.put("doctorName", doctorName);
        map.put("appointmentId", appointmentId);
        map.put("reason", reason);
        map.put("status", status);
        map.put("issuedAt", issuedAt);
        map.put("fulfilledAt", fulfilledAt);
        map.put("pharmacyId", pharmacyId != null ? pharmacyId : "");
        map.put("pharmacyName", pharmacyName != null ? pharmacyName : "");
        map.put("pharmacyAddress", pharmacyAddress != null ? pharmacyAddress : "");
        map.put("patientMessage", patientMessage != null ? patientMessage : "");
        map.put("showMessageToPharmacy", showMessageToPharmacy);
        map.put("updated", updated);
        map.put("deletedFromPatientDashboard", deletedFromPatientDashboard);
        map.put("deletedAt", deletedAt);

        List<Map<String, Object>> meds = new ArrayList<>();
        for (Medication med : medications) {
            meds.add(med.toMap());
        }
        map.put("medications", meds);
        return map;
    }

    @SuppressWarnings("unchecked")
    public static PrescriptionModel fromMap(Map<String, Object> map, String id) {
        PrescriptionModel model = new PrescriptionModel();
        model.id = id;
        model.patientId = (String) map.get("patientId");
        model.patientName = (String) map.get("patientName");
        model.doctorId = (String) map.get("doctorId");
        model.doctorName = (String) map.get("doctorName");
        model.appointmentId = (String) map.get("appointmentId");
        model.reason = (String) map.get("reason");
        model.status = (String) map.get("status");

        Object issued = map.get("issuedAt");
        if (issued instanceof Number) {
            model.issuedAt = ((Number) issued).longValue();
        }
        Object fulfilled = map.get("fulfilledAt");
        if (fulfilled instanceof Number) {
            model.fulfilledAt = ((Number) fulfilled).longValue();
        }
        model.pharmacyId = (String) map.get("pharmacyId");
        model.pharmacyName = (String) map.get("pharmacyName");
        model.pharmacyAddress = (String) map.get("pharmacyAddress");
        model.patientMessage = (String) map.get("patientMessage");
        Object showMessageObj = map.get("showMessageToPharmacy");
        if (showMessageObj instanceof Boolean) {
            model.showMessageToPharmacy = (Boolean) showMessageObj;
        } else {
            model.showMessageToPharmacy = false; // Default to false if not set
        }
        Object updatedObj = map.get("updated");
        if (updatedObj instanceof Boolean) {
            model.updated = (Boolean) updatedObj;
        } else {
            model.updated = false;
        }
        Object deletedDashObj = map.get("deletedFromPatientDashboard");
        if (deletedDashObj instanceof Boolean) {
            model.deletedFromPatientDashboard = (Boolean) deletedDashObj;
        } else {
            model.deletedFromPatientDashboard = false;
        }
        Object deletedAtObj = map.get("deletedAt");
        if (deletedAtObj instanceof Number) {
            model.deletedAt = ((Number) deletedAtObj).longValue();
        }

        Object medsObj = map.get("medications");
        if (medsObj instanceof List) {
            List<Map<String, Object>> meds = (List<Map<String, Object>>) medsObj;
            for (Map<String, Object> medMap : meds) {
                Medication med = new Medication();
                med.name = (String) medMap.get("name");
                med.dosage = (String) medMap.get("dosage");
                med.duration = (String) medMap.get("duration");
                model.medications.add(med);
            }
        }
        return model;
    }
}

