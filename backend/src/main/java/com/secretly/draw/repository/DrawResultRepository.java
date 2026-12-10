package com.secretly.draw.repository;

import java.util.Optional;
import com.secretly.draw.entity.DrawResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface DrawResultRepository
        extends JpaRepository<DrawResult, UUID> {

    boolean existsByEvent_Id(UUID eventId);

    Optional<DrawResult> findByEvent_IdAndGiver_Id(
            UUID eventId,
            UUID giverId);
}