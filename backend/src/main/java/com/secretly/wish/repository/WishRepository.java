package com.secretly.wish.repository;

import com.secretly.wish.entity.Wish;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WishRepository
        extends JpaRepository<Wish, UUID> {

    List<Wish> findAllByParticipant_IdOrderByCreatedAtDescIdDesc(
            UUID participantId);

    Optional<Wish> findByIdAndParticipant_Id(
            UUID wishId,
            UUID participantId);
}