package com.app1.makemedicalappointment;

public class UserModel {
    public String uid;
    public String name;
    public String phone;
    public String email;
    public String role;  // PATIENT | DOCTOR | PHARMACY
    public long createdAt;

    public UserModel() {}
    public UserModel(String uid, String name, String phone, String email, String role, long createdAt) {
        this.uid = uid; this.name = name; this.phone = phone; this.email = email; this.role = role; this.createdAt = createdAt;
    }
}
