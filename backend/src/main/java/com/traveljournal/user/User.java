package com.traveljournal.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {
    @Id private UUID id;
    @Column(nullable = false, unique = true, length = 320) private String email;
    @Column(name = "password_hash", nullable = false, length = 100) private String passwordHash;
    @Column(name = "display_name", nullable = false, length = 100) private String displayName;
    @Column(length = 100) private String country;
    @Column(length = 500) private String bio;
    @Column(length = 30) private String phone;
    @Column(nullable = false) private boolean placeholder;
    @Column(name = "pearl_balance", nullable = false) private int pearlBalance;
    @Column(name = "equipped_avatar", nullable = false, length = 40) private String equippedAvatar = "letter";
    @Column(name = "equipped_theme", nullable = false, length = 40) private String equippedTheme = "default";
    @Column(name = "equipped_badge", length = 40) private String equippedBadge;
    @Column(name = "equipped_frame", length = 40) private String equippedFrame;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected User() {}
    public User(String email, String passwordHash, String displayName) {
        this.id = UUID.randomUUID(); this.email = email; this.passwordHash = passwordHash; this.displayName = displayName;
    }
    public static User placeholder(String displayName, String phone, String passwordHash) {
        User user = new User("guest-" + UUID.randomUUID() + "@placeholder.invalid", passwordHash, displayName);
        user.phone = phone; user.placeholder = true; return user;
    }
    public static String normalizePhone(String value) {
        if (value == null || value.isBlank()) return null;
        String phone = value.trim().replaceAll("[\\s().-]", "");
        if (!phone.matches("\\+?[0-9]{8,15}")) throw new IllegalArgumentException("Phone number is invalid");
        return phone;
    }
    @PrePersist void onCreate() { createdAt = Instant.now(); updatedAt = createdAt; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getDisplayName() { return displayName; }
    public String getCountry() { return country; }
    public String getBio() { return bio; }
    public String getPhone() { return phone; }
    public boolean isPlaceholder() { return placeholder; }
    public int getPearlBalance() { return pearlBalance; }
    public String getEquippedAvatar() { return equippedAvatar; }
    public String getEquippedTheme() { return equippedTheme; }
    public String getEquippedBadge() { return equippedBadge; }
    public String getEquippedFrame() { return equippedFrame; }
    public void updateProfile(String displayName, String country, String bio, String phone) {
        this.displayName = displayName; this.country = country; this.bio = bio; this.phone = phone;
    }
    public void addPearls(int amount) { this.pearlBalance += amount; }
    public void spendPearls(int amount) {
        if (amount <= 0 || pearlBalance < amount) throw new IllegalArgumentException("Not enough pearls");
        this.pearlBalance -= amount;
    }
    public void equip(String avatar, String theme, String badge, String frame) {
        this.equippedAvatar = avatar; this.equippedTheme = theme; this.equippedBadge = badge; this.equippedFrame = frame;
    }
}
