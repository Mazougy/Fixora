package com.adamOmar.fixora.models;

public class User {
    public String id;
    public String fullName;
    public String email;
    public String role;
    public String institutionalId;
    public boolean verified;
    public String verificationStatus;

    public User() { }

    public User(String fullName, String email, String role,
                String institutionalId, boolean verified) {
        this.fullName = fullName;
        this.email = email;
        this.role = role;
        this.institutionalId = institutionalId;
        this.verified = verified;
        this.verificationStatus = verified ? "VERIFIED" : "PENDING";
    }

    public User(String id, String fullName, String email, String role,
                String institutionalId, boolean verified) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.role = role;
        this.institutionalId = institutionalId;
        this.verified = verified;
        this.verificationStatus = verified ? "VERIFIED" : "PENDING";
    }

    public User(String id, String fullName, String email, String role,
                String institutionalId, boolean verified, String verificationStatus) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.role = role;
        this.institutionalId = institutionalId;
        this.verified = verified;
        this.verificationStatus = verificationStatus;
    }
}
