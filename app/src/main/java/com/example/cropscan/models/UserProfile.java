package com.example.cropscan.models;

public class UserProfile {
    public String name;
    public String email;
    public String profilePicUrl;
    public int totalScans;

    public UserProfile() {
    }

    public UserProfile(String name, String email, String profilePicUrl, int totalScans) {
        this.name = name;
        this.email = email;
        this.profilePicUrl = profilePicUrl;
        this.totalScans = totalScans;
    }
}
