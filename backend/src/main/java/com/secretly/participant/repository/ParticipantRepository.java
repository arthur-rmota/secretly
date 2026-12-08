package com.secretly.participant.repository;

import com.secretly.participant.entity.Participant;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ParticipantRepository
        extends JpaRepository<Participant, UUID> {
}