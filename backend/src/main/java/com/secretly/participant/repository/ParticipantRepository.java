package com.secretly.participant.repository;

import java.util.List;
import com.secretly.participant.entity.Participant;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
import java.util.Optional;

public interface ParticipantRepository
                extends JpaRepository<Participant, UUID> {
        Optional<Participant> findByAccessTokenHash(
                        String accessTokenHash);

        List<Participant> findAllByEvent_IdOrderByCreatedAtAscIdAsc(
                        UUID eventId);

        Optional<Participant> findByIdAndEvent_Id(
                        UUID participantId,
                        UUID eventId);

        Optional<Participant> findByEvent_IdAndUser_Email(
                        UUID eventId,
                        String email);
}