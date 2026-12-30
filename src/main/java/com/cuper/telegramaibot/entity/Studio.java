package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "salon_settings")
public class Studio {
    @Id private Long id = 1L;
    private long revision;
    private Integer reminderMinutes;
    public int getReminderMinutes() { return reminderMinutes == null ? 1440 : reminderMinutes; }
    public void setReminderMinutes(int minutes) { reminderMinutes = minutes; }
    private Integer earnPercent;
    private Integer spendPercent;
    private Integer returnDays;
    private Integer inactiveDays;
    private Boolean birthdayEnabled;
    private Boolean reviewEnabled;
    private Boolean returnEnabled;

    public int earnPercent() { return earnPercent == null ? 5 : earnPercent; }
    public int spendPercent() { return spendPercent == null ? 30 : spendPercent; }
    public int returnDays() { return returnDays == null ? 28 : returnDays; }
    public int inactiveDays() { return inactiveDays == null ? 60 : inactiveDays; }
    public boolean birthdays() { return Boolean.TRUE.equals(birthdayEnabled); }
    public boolean reviews() { return Boolean.TRUE.equals(reviewEnabled); }
    public boolean invites() { return Boolean.TRUE.equals(returnEnabled); }

    public void crm(int earn, int spend, int after, int inactive, boolean birthday, boolean review, boolean invite) {
        earnPercent = earn;
        spendPercent = spend;
        returnDays = after;
        inactiveDays = inactive;
        birthdayEnabled = birthday;
        reviewEnabled = review;
        returnEnabled = invite;
    }

    private String title = "Luna Nail Studio";
    private boolean assistant = true;
    @Column(length = 500)
    private String greeting = "Здравствуйте! 🌙 Я помощник Luna Nail Studio. Подскажу цены и помогу оставить заявку. Время визита подтвердит администратор.";
    private String tone = "Дружелюбно";
    @Column(length = 2000)
    private String information = "Студия маникюра в Москве. Работаем с 10:00 до 21:00.";

    public void configure(String title, boolean assistant, String greeting, String tone, String information) {
        this.title = title;
        this.assistant = assistant;
        this.greeting = greeting;
        this.tone = tone;
        this.information = information;
    }
    public void changed() { revision++; }
    public long getRevision() { return revision; }
    public String getTitle() { return title; }
    public String getGreeting() { return greeting; }
    public String getTone() { return tone; }
    public String getInformation() { return information; }
    public boolean isAssistant() { return assistant; }
}
