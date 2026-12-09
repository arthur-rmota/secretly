package com.secretly.participant.entity;

import com.secretly.event.entity.Event;
import com.secretly.user.entity.User;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "participants")
public class Participant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "access_token_hash", length = 64, unique = true)
    private String accessTokenHash;

    protected Participant() {
    }

    public Participant(
            Event event,
            User user,
            String name) {
        this.event = event;
        this.user = user;
        this.name = name;
    }

    public Participant(
            Event event,
            String name,
            String accessTokenHash) {

        this.event = event;
        this.user = null;
        this.name = name;
        this.accessTokenHash = accessTokenHash;
    }

    @PrePersist
    private void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    private void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Event getEvent() {
        return event;
    }

    public User getUser() {
        return user;
    }

    public String getName() {
        return name;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public String getAccessTokenHash() {
        return accessTokenHash;
    }

    public void rename(String name) {
        this.name = name;
    }
}