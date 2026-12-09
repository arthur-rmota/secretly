package com.secretly.wish.service;

import com.secretly.common.storage.ImageStorageService;
import com.secretly.event.enums.EventStatus;
import com.secretly.participant.entity.Participant;
import com.secretly.participant.service.ParticipantService;
import com.secretly.wish.dto.CreateWishRequest;
import com.secretly.wish.dto.WishResponse;
import com.secretly.wish.entity.Wish;
import com.secretly.wish.repository.WishRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class WishService {

    private final WishRepository wishRepository;
    private final ParticipantService participantService;
    private final ImageStorageService imageStorageService;

    public WishService(
            WishRepository wishRepository,
            ParticipantService participantService,
            ImageStorageService imageStorageService) {

        this.wishRepository = wishRepository;
        this.participantService = participantService;
        this.imageStorageService = imageStorageService;
    }

    @Transactional
    public WishResponse createForHost(
            String hostEmail,
            UUID eventId,
            CreateWishRequest request,
            MultipartFile image) {

        Participant participant = participantService
                .requireHostForUpdate(hostEmail, eventId);

        return create(participant, request, image);
    }

    @Transactional
    public WishResponse createForGuest(
            UUID inviteCode,
            String accessToken,
            CreateWishRequest request,
            MultipartFile image) {

        Participant participant = participantService
                .requireGuestForUpdate(
                        inviteCode, accessToken);

        return create(participant, request, image);
    }

    private WishResponse create(
            Participant participant,
            CreateWishRequest request,
            MultipartFile image) {

        if (participant.getEvent().getStatus() == EventStatus.CLOSED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Este evento está encerrado.");
        }

        String name = request.name() == null
                ? ""
                : request.name().strip();

        if (name.isBlank() || name.length() > 120) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Informe um nome válido para o presente.");
        }

        String description = request.description() == null
                ? null
                : request.description().strip();

        if (description != null) {
            if (description.length() > 1000) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "A descrição deve possuir até 1000 caracteres.");
            }

            if (description.isBlank()) {
                description = null;
            }
        }

        String imageKey = null;

        if (image != null && !image.isEmpty()) {
            imageKey = imageStorageService
                    .uploadWishImage(image);
        }

        Wish wish = new Wish(
                participant,
                name,
                description,
                imageKey);

        Wish savedWish = wishRepository.saveAndFlush(wish);

        return toResponse(savedWish);
    }

    private WishResponse toResponse(Wish wish) {
        return new WishResponse(
                wish.getId(),
                wish.getName(),
                wish.getDescription(),
                wish.getImageKey() != null,
                wish.getCreatedAt(),
                wish.getUpdatedAt());
    }
}