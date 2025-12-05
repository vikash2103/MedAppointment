package com.app1.makemedicalappointment.model;

public class DoctorModel {
    public String uid;
    public String name;
    public String email;
    public String specialization;
    public String address; // Clinic/Hospital address
    public boolean isOnLeave; // True if doctor is currently on leave
    public boolean isDayOffToday; // True if today is not in doctor's availability days

    public DoctorModel() {}
}

