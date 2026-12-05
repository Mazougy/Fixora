package com.adamOmar.fixora.models;

public class User {
    public String id;
    public String fullName;
    public String email;
    public String role;
    public String institutionalId;
    public boolean verified;

    public User() { }

    public User(String fullName, String email, String role,
                String institutionalId, boolean verified) {
        this.fullName = fullName;
        this.email = email;
        this.role = role;
        this.institutionalId = institutionalId;
        this.verified = verified;
    }

    public User(String id, String fullName, String email, String role,
                String institutionalId, boolean verified) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.role = role;
        this.institutionalId = institutionalId;
        this.verified = verified;
    }
}
