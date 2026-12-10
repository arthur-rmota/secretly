package com.secretly.event.entity;

import com.secretly.event.enums.EventStatus;
import com.secretly.user.entity.User;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "events")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "invite_code", nullable = false, unique = true, updatable = false)
    private UUID inviteCode = UUID.randomUUID();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)

    @JoinColumn(name = "host_id", nullable = false)
    private User host;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(name = "exchange_date")
    private LocalDate exchangeDate;

    @Column(name = "cover_image_key", length = 500)
    private String coverImageKey;

    @Column(name = "budget_min", precision = 12, scale = 2)
    private BigDecimal budgetMin;

    @Column(name = "budget_max", precision = 12, scale = 2)
    private BigDecimal budgetMax;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private EventStatus status = EventStatus.OPEN;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Event() {
    }

    public Event(
            User host,
            String name,
            String description,
            LocalDate exchangeDate,
            String coverImageKey,
            BigDecimal budgetMin,
            BigDecimal budgetMax) {
        this.host = host;
        this.name = name;
        this.description = description;
        this.exchangeDate = exchangeDate;
        this.coverImageKey = coverImageKey;
        this.budgetMin = budgetMin;
        this.budgetMax = budgetMax;
        this.status = EventStatus.OPEN;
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

    public User getHost() {
        return host;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public LocalDate getExchangeDate() {
        return exchangeDate;
    }

    public String getCoverImageKey() {
        return coverImageKey;
    }

    public BigDecimal getBudgetMin() {
        return budgetMin;
    }

    public BigDecimal getBudgetMax() {
        return budgetMax;
    }

    public EventStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public UUID getInviteCode() {
        return inviteCode;
    }

    public void updateInformation(
            String name,
            String description,
            LocalDate exchangeDate,
            BigDecimal budgetMin,
            BigDecimal budgetMax) {
        this.name = name;
        this.description = description;
        this.exchangeDate = exchangeDate;
        this.budgetMin = budgetMin;
        this.budgetMax = budgetMax;
    }

    public void updateCover(String coverImageKey) {
        this.coverImageKey = coverImageKey;
    }

    public void closeRegistrations() {
        this.status = EventStatus.REGISTRATION_CLOSED;
    }

    public void markAsDrawn() {
        this.status = EventStatus.DRAWN;
    }

    public void close() {
        this.status = EventStatus.CLOSED;
    }
}