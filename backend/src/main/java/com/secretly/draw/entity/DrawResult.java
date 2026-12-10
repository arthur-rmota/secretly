package com.secretly.draw.entity;

import com.secretly.event.entity.Event;
import com.secretly.participant.entity.Participant;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "draw_results")
public class DrawResult {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "giver_id", nullable = false)
    private Participant giver;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receiver_id", nullable = false)
    private Participant receiver;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected DrawResult() {
    }

    public DrawResult(
            Event event,
            Participant giver,
            Participant receiver) {

        this.event = event;
        this.giver = giver;
        this.receiver = receiver;
    }

    @PrePersist
    private void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Event getEvent() {
        return event;
    }

    public Participant getGiver() {
        return giver;
    }

    public Participant getReceiver() {
        return receiver;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}