package com.secretly.wish.service;

import com.secretly.common.storage.ImageStorageService;
import com.secretly.event.enums.EventStatus;
import com.secretly.participant.entity.Participant;
import com.secretly.participant.service.ParticipantService;
import com.secretly.wish.dto.CreateWishRequest;
import com.secretly.wish.dto.WishResponse;
import com.secretly.wish.entity.Wish;
import com.secretly.wish.repository.WishRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import com.secretly.wish.enums.ImageAction;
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

                requireEditableEvent(participant);

                String name = normalizeName(request.name());

                String description = normalizeDescription(
                                request.description());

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

        private void requireEditableEvent(Participant participant) {
                if (participant.getEvent().getStatus() == EventStatus.CLOSED) {
                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "Este evento está encerrado.");
                }
        }

        private String normalizeName(String value) {
                String name = value == null ? "" : value.strip();

                if (name.isBlank() || name.length() > 120) {
                        throw new ResponseStatusException(
                                        HttpStatus.BAD_REQUEST,
                                        "Informe um nome válido para o presente.");
                }

                return name;
        }

        private String normalizeDescription(String value) {
                if (value == null) {
                        return null;
                }

                String description = value.strip();

                if (description.length() > 1000) {
                        throw new ResponseStatusException(
                                        HttpStatus.BAD_REQUEST,
                                        "A descrição deve possuir até 1000 caracteres.");
                }

                return description.isBlank() ? null : description;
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

        private List<WishResponse> list(
                        Participant participant) {

                return wishRepository.findAllByParticipant_IdOrderByCreatedAtDescIdDesc(
                                participant.getId())
                                .stream()
                                .map(this::toResponse)
                                .toList();
        }

        private ImageStorageService.StoredImage getImage(
                        Participant participant,
                        UUID wishId) {

                Wish wish = wishRepository
                                .findByIdAndParticipant_Id(
                                                wishId,
                                                participant.getId())
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Desejo não encontrado."));

                String imageKey = wish.getImageKey();

                if (imageKey == null) {
                        throw new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Imagem não encontrada.");
                }

                return imageStorageService.downloadImage(imageKey);
        }

        @Transactional(readOnly = true)
        public List<WishResponse> listForHost(
                        String hostEmail,
                        UUID eventId) {

                Participant participant = participantService
                                .requireHostForRead(hostEmail, eventId);

                return list(participant);
        }

        @Transactional(readOnly = true)
        public List<WishResponse> listForGuest(
                        UUID inviteCode,
                        String accessToken) {

                Participant participant = participantService
                                .requireGuestForRead(inviteCode, accessToken);

                return list(participant);
        }

        @Transactional(readOnly = true)
        public ImageStorageService.StoredImage getImageForHost(
                        String hostEmail,
                        UUID eventId,
                        UUID wishId) {

                Participant participant = participantService
                                .requireHostForRead(hostEmail, eventId);

                return getImage(participant, wishId);
        }

        @Transactional(readOnly = true)
        public ImageStorageService.StoredImage getImageForGuest(
                        UUID inviteCode,
                        String accessToken,
                        UUID wishId) {

                Participant participant = participantService
                                .requireGuestForRead(inviteCode, accessToken);

                return getImage(participant, wishId);
        }

        @Transactional
        public WishResponse updateForHost(
                        String hostEmail,
                        UUID eventId,
                        UUID wishId,
                        CreateWishRequest request,
                        ImageAction imageAction,
                        MultipartFile image) {

                Participant participant = participantService
                                .requireHostForUpdate(hostEmail, eventId);

                return update(
                                participant, wishId, request,
                                imageAction, image);
        }

        @Transactional
        public WishResponse updateForGuest(
                        UUID inviteCode,
                        String accessToken,
                        UUID wishId,
                        CreateWishRequest request,
                        ImageAction imageAction,
                        MultipartFile image) {

                Participant participant = participantService
                                .requireGuestForUpdate(inviteCode, accessToken);

                return update(
                                participant, wishId, request,
                                imageAction, image);
        }

        private WishResponse update(
                        Participant participant,
                        UUID wishId,
                        CreateWishRequest request,
                        ImageAction imageAction,
                        MultipartFile image) {

                Wish wish = wishRepository
                                .findByIdAndParticipant_Id(
                                                wishId,
                                                participant.getId())
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Desejo não encontrado."));

                requireEditableEvent(participant);

                String name = normalizeName(request.name());
                String description = normalizeDescription(
                                request.description());

                validateImageAction(imageAction, image);

                wish.updateInformation(name, description);

                applyImageAction(wish, imageAction, image);

                return toResponse(wishRepository.saveAndFlush(wish));
        }

        private void validateImageAction(
                        ImageAction action,
                        MultipartFile image) {

                if (action == null) {
                        throw new ResponseStatusException(
                                        HttpStatus.BAD_REQUEST,
                                        "Informe a operação da imagem.");
                }

                if (action == ImageAction.REPLACE) {
                        if (image == null || image.isEmpty()) {
                                throw new ResponseStatusException(
                                                HttpStatus.BAD_REQUEST,
                                                "Selecione uma nova imagem.");
                        }

                        return;
                }

                if (image != null) {
                        throw new ResponseStatusException(
                                        HttpStatus.BAD_REQUEST,
                                        "A operação selecionada não permite enviar uma imagem.");
                }
        }

        private void applyImageAction(
                        Wish wish,
                        ImageAction action,
                        MultipartFile image) {

                String previousKey = wish.getImageKey();

                switch (action) {
                        case KEEP -> {
                                return;
                        }

                        case REMOVE -> wish.updateImage(null);

                        case REPLACE -> {
                                String newKey = imageStorageService
                                                .uploadWishImage(image);

                                wish.updateImage(newKey);
                        }
                }

                imageStorageService.deleteAfterCommit(previousKey);
        }

        @Transactional
        public void deleteForHost(
                        String hostEmail,
                        UUID eventId,
                        UUID wishId) {

                Participant participant = participantService
                                .requireHostForUpdate(hostEmail, eventId);

                delete(participant, wishId);
        }

        @Transactional
        public void deleteForGuest(
                        UUID inviteCode,
                        String accessToken,
                        UUID wishId) {

                Participant participant = participantService
                                .requireGuestForUpdate(
                                                inviteCode,
                                                accessToken);

                delete(participant, wishId);
        }

        private void delete(
                        Participant participant,
                        UUID wishId) {

                Wish wish = wishRepository
                                .findByIdAndParticipant_Id(
                                                wishId,
                                                participant.getId())
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Desejo não encontrado."));

                requireEditableEvent(participant);

                String imageKey = wish.getImageKey();

                wishRepository.delete(wish);
                wishRepository.flush();

                imageStorageService.deleteAfterCommit(imageKey);
        }
}