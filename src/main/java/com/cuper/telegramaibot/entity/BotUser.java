package com.cuper.telegramaibot.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;


@Entity
@org.hibernate.annotations.DynamicUpdate
@Table(name = "users")
public class BotUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, updatable = false)
    private Long telegramId;

    @Column(length = 5) private String birthday;
    private Boolean crmConsent;
    private Long crmVersion;
    private java.time.Instant consentAt;

    public boolean hasConsent() { return Boolean.TRUE.equals(crmConsent); }
    public long crmVersion() { return crmVersion == null ? 0 : crmVersion; }
    public String birthday() { return birthday; }
    public java.time.Instant consentAt() { return consentAt; }
    public void preferences(String day, boolean consent, java.time.Instant now) {
        birthday = day;
        if (consent != hasConsent()) consentAt = now;
        crmConsent = consent;
        crmVersion = crmVersion() + 1;
    }

    private String profileName;
    private String contactPhone;
    @Column(length = 2000) private String notes;
    @Column(length = 1000) private String preferences;

    public void profile(String name, String phone, String notes, String preferences) {
        this.profileName = name;
        this.contactPhone = phone;
        this.notes = notes;
        this.preferences = preferences;
    }
    public String getProfileName() { return profileName; }
    public String getContactPhone() { return contactPhone; }
    public String getNotes() { return notes; }
    public String getPreferences() { return preferences; }

    private String username;

    private String firstName;

    private String lastName;

    private String languageCode;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime lastActivity;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ChatMessage> messages = new ArrayList<>();

    public BotUser() {
        this.createdAt = LocalDateTime.now();
    }

    public BotUser(Long telegramId, String username, String firstName, String lastName, String languageCode, LocalDateTime lastActivity) {
        this();                               // вызывает конструктор без параметров и устанавливает дату и время создания пользователя
        this.telegramId = telegramId;
        this.username = username;
        this.firstName = firstName;
        this.lastName = lastName;
        this.languageCode = languageCode;
        this.lastActivity = lastActivity;
    }

    public Long getId() {
        return id;
    }

    public Long getTelegramId() {
        return telegramId;
    }

    public void setTelegramId(Long telegramId) {
        this.telegramId = telegramId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLanguageCode() {
        return languageCode;
    }

    public void setLanguageCode(String languageCode) {
        this.languageCode = languageCode;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getLastActivity() {
        return lastActivity;
    }

    public void setLastActivity(LocalDateTime lastActivity) {
        this.lastActivity = lastActivity;
    }

    public List<ChatMessage> getMessages() {
        return messages;
    }
}





