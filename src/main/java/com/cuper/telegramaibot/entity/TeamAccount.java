package com.cuper.telegramaibot.entity;

import jakarta.persistence.*;

@Entity
@Table(name="team_accounts")
public class TeamAccount {
    public enum Role { MANAGER, MASTER }
    @Id @Column(length=40) public String login;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=16) public Role role;
    @Column(unique=true) public String staff;
    @Column(nullable=false) public boolean enabled;
    @Column(nullable=false) public long generation;
    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(nullable=false) public String passwordHash;
}
