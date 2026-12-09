package com.secretly.event.repository;

import com.secretly.event.entity.Event;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EventRepository extends JpaRepository<Event, UUID> {

    List<Event> findAllByHost_EmailOrderByCreatedAtDescIdDesc(
            String email
    );
}