package com.lifeadmin.model;

import java.time.LocalDateTime;

/** An account. The password is only ever kept as a hash. */
public class User {

    private long id;
    private String email;
    private String rollNumber;
    private String name;
    private String passwordHash;
    private Role role;
    private boolean verified;
    private LocalDateTime createdAt = LocalDateTime.now();

    public User() {
    }

    public User(String email, String rollNumber, String name, String passwordHash, Role role, boolean verified) {
        this.email = email;
        this.rollNumber = rollNumber;
        this.name = name;
        this.passwordHash = passwordHash;
        this.role = role;
        this.verified = verified;
    }

    public boolean isStudent() {
        return role == Role.STUDENT;
    }

    public boolean isAuthority() {
        return role == Role.AUTHORITY;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    /** Null for authority accounts. */
    public String getRollNumber() { return rollNumber; }
    public void setRollNumber(String rollNumber) { this.rollNumber = rollNumber; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    @Override
    public String toString() {
        return email + " (" + role + ")"; // never include the hash
    }
}
