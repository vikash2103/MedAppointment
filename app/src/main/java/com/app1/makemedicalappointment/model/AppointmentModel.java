package com.app1.makemedicalappointment.model;

import java.util.HashMap;
import java.util.Map;

public class AppointmentModel {
    public String id;
    public String patientId;
    public String patientName;
    public String doctorId;
    public String doctorName;
    public String specialization;
    public String reason;
    public String reasonForVisit; // Detailed reason for visit
    public String status;
    public long createdAt;
    public Long scheduledTime; // Actual appointment time set by doctor
    public Long requestedAvailability; // Patient's preferred time (optional)
    public String requestedDay; // Day of week (Monday-Sunday) or specific date
    public String notes;
    public String doctorAddress; // Clinic/Hospital address
    public String pharmacyId; // Selected pharmacy ID
    public String pharmacyName; // Selected pharmacy name
    public String pharmacyAddress; // Selected pharmacy address
    public boolean deletedByDoctor;   // True if doctor deleted this appointment
    public boolean deletedByPatient;  // True if patient cancelled this appointment (for history)
    public boolean deletedFromPatientDashboard; // True if patient hid this appointment from their dashboard
    public Long deletedAt;            // Timestamp when deletion flag was last set
    public String deletionMessage;    // Message shown on the other side (patient/doctor)
    public boolean prescriptionOnly;  // True if this is a prescription-only request (no visit needed)

    public AppointmentModel() {}

    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("patientId", patientId);
        map.put("patientName", patientName);
        map.put("doctorId", doctorId);
        map.put("doctorName", doctorName);
        map.put("specialization", specialization);
        map.put("reason", reason);
        map.put("reasonForVisit", reasonForVisit);
        map.put("status", status);
        map.put("createdAt", createdAt);
        map.put("scheduledTime", scheduledTime);
        map.put("requestedAvailability", requestedAvailability);
        map.put("requestedDay", requestedDay);
        map.put("notes", notes);
        map.put("doctorAddress", doctorAddress);
        map.put("pharmacyId", pharmacyId != null ? pharmacyId : "");
        map.put("pharmacyName", pharmacyName != null ? pharmacyName : "");
        map.put("pharmacyAddress", pharmacyAddress != null ? pharmacyAddress : "");
        map.put("deletedByDoctor", deletedByDoctor);
        map.put("deletedByPatient", deletedByPatient);
        map.put("deletedFromPatientDashboard", deletedFromPatientDashboard);
        map.put("deletedAt", deletedAt);
        map.put("deletionMessage", deletionMessage);
        map.put("prescriptionOnly", prescriptionOnly);
        return map;
    }

    public static AppointmentModel fromMap(Map<String, Object> map, String id) {
        AppointmentModel model = new AppointmentModel();
        model.id = id;
        model.patientId = (String) map.get("patientId");
        model.patientName = (String) map.get("patientName");
        model.doctorId = (String) map.get("doctorId");
        model.doctorName = (String) map.get("doctorName");
        model.specialization = (String) map.get("specialization");
        model.reason = (String) map.get("reason");
        model.reasonForVisit = (String) map.get("reasonForVisit");
        model.status = (String) map.get("status");
        model.doctorAddress = (String) map.get("doctorAddress");
        model.pharmacyId = (String) map.get("pharmacyId");
        model.pharmacyName = (String) map.get("pharmacyName");
        model.pharmacyAddress = (String) map.get("pharmacyAddress");
        model.requestedDay = (String) map.get("requestedDay");
        model.deletionMessage = (String) map.get("deletionMessage");
        Object deletedByDoctorObj = map.get("deletedByDoctor");
        if (deletedByDoctorObj instanceof Boolean) {
            model.deletedByDoctor = (Boolean) deletedByDoctorObj;
        }
        Object deletedByPatientObj = map.get("deletedByPatient");
        if (deletedByPatientObj instanceof Boolean) {
            model.deletedByPatient = (Boolean) deletedByPatientObj;
        }
        Object deletedFromPatientDashboardObj = map.get("deletedFromPatientDashboard");
        if (deletedFromPatientDashboardObj instanceof Boolean) {
            model.deletedFromPatientDashboard = (Boolean) deletedFromPatientDashboardObj;
        }
        Object deletedAtObj = map.get("deletedAt");
        if (deletedAtObj instanceof Number) {
            model.deletedAt = ((Number) deletedAtObj).longValue();
        }
        Object createdObj = map.get("createdAt");
        if (createdObj instanceof Number) {
            model.createdAt = ((Number) createdObj).longValue();
        }
        Object scheduledObj = map.get("scheduledTime");
        if (scheduledObj instanceof Number) {
            model.scheduledTime = ((Number) scheduledObj).longValue();
        }
        Object requestedAvailabilityObj = map.get("requestedAvailability");
        if (requestedAvailabilityObj instanceof Number) {
            model.requestedAvailability = ((Number) requestedAvailabilityObj).longValue();
        }
        Object prescriptionOnlyObj = map.get("prescriptionOnly");
        if (prescriptionOnlyObj instanceof Boolean) {
            model.prescriptionOnly = (Boolean) prescriptionOnlyObj;
        }
        model.notes = (String) map.get("notes");
        return model;
    }
}

