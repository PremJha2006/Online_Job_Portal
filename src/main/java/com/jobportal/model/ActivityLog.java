package com.jobportal.model;

public class ActivityLog {
    private String id;
    private String action;
    private String user;
    private String role;
    private String details;
    private String timestamp;

    public ActivityLog() {}

    public ActivityLog(String id, String action, String user, String role, String details, String timestamp) {
        this.id = id;
        this.action = action;
        this.user = user;
        this.role = role;
        this.details = details;
        this.timestamp = timestamp;
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public String getUser() { return user; }
    public void setUser(String user) { this.user = user; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }

    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
}
