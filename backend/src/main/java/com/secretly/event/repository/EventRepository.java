package com.secretly.event.repository;

import java.util.Optional;
import com.secretly.event.entity.Event;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EventRepository extends JpaRepository<Event, UUID> {

        List<Event> findAllByHost_EmailOrderByCreatedAtDescIdDesc(
                        String email);

        Optional<Event> findByIdAndHost_Email(
                        UUID id,
                        String email);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        Optional<Event> findForUpdateByIdAndHost_Email(
                        UUID id,
                        String email);

        Optional<Event> findByInviteCode(UUID inviteCode);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        Optional<Event> findForUpdateByInviteCode(
                        UUID inviteCode);
}