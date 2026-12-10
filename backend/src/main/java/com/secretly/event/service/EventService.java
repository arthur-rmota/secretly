package com.secretly.event.service;

import com.secretly.event.dto.PublicInviteResponse;
import com.secretly.event.dto.EventInviteResponse;
import com.secretly.event.dto.CreateEventRequest;
import com.secretly.event.dto.CreateEventResponse;
import com.secretly.event.entity.Event;
import com.secretly.event.repository.EventRepository;
import com.secretly.common.storage.ImageStorageService;
import org.springframework.web.multipart.MultipartFile;
import com.secretly.participant.entity.Participant;
import com.secretly.participant.repository.ParticipantRepository;
import java.util.UUID;
import com.secretly.user.entity.User;
import com.secretly.user.repository.UserRepository;
import com.secretly.event.dto.EventSummaryResponse;
import com.secretly.event.enums.BudgetMode;
import com.secretly.event.enums.EventStatus;
import java.util.Objects;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.secretly.event.enums.CoverAction;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;

@Service
public class EventService {
        private final ImageStorageService imageStorageService;
        private final EventRepository eventRepository;
        private final ParticipantRepository participantRepository;
        private final UserRepository userRepository;

        public EventService(
                        EventRepository eventRepository,
                        ParticipantRepository participantRepository,
                        UserRepository userRepository,
                        ImageStorageService imageStorageService) {
                this.eventRepository = eventRepository;
                this.participantRepository = participantRepository;
                this.userRepository = userRepository;
                this.imageStorageService = imageStorageService;
        }

        @Transactional
        public CreateEventResponse create(
                        String hostEmail,
                        CreateEventRequest request) {
                return create(hostEmail, request, null);
        }

        @Transactional
        public CreateEventResponse create(
                        String hostEmail,
                        CreateEventRequest request,
                        MultipartFile cover) {
                User host = userRepository.findByEmail(hostEmail)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.UNAUTHORIZED,
                                                "Usuário não autenticado."));

                validateExchangeDate(request.exchangeDate());

                validateBudget(request);

                String coverImageKey = cover != null
                                ? imageStorageService.uploadEventCover(cover)
                                : null;

                Event event = new Event(
                                host,
                                request.name().strip(),
                                normalizeOptionalText(request.description()),
                                request.exchangeDate(),
                                coverImageKey,
                                request.budgetMin(),
                                request.budgetMax());

                Event savedEvent = eventRepository.save(event);

                Participant hostParticipant = new Participant(
                                savedEvent,
                                host,
                                host.getName());

                Participant savedParticipant = participantRepository.saveAndFlush(hostParticipant);

                return new CreateEventResponse(
                                savedEvent.getId(),
                                savedEvent.getName(),
                                savedEvent.getDescription(),
                                savedEvent.getExchangeDate(),
                                request.budgetMode(),
                                savedEvent.getBudgetMin(),
                                savedEvent.getBudgetMax(),
                                savedEvent.getStatus(),
                                savedParticipant.getId(),
                                savedEvent.getCreatedAt());
        }

        @Transactional(readOnly = true)
        public ImageStorageService.StoredImage getCover(
                        String hostEmail,
                        UUID eventId) {
                Event event = findOwnedEvent(hostEmail, eventId);

                if (event.getCoverImageKey() == null) {
                        throw new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Evento sem imagem de capa.");
                }

                return imageStorageService.downloadImage(
                                event.getCoverImageKey());
        }

        private void validateExchangeDate(LocalDate exchangeDate) {
                LocalDate today = LocalDate.now(
                                ZoneId.of("America/Sao_Paulo"));

                if (exchangeDate != null && exchangeDate.isBefore(today)) {
                        throw invalidRequest(
                                        "A data da troca não pode estar no passado.");
                }
        }

        private void validateBudget(CreateEventRequest request) {
                BigDecimal min = request.budgetMin();
                BigDecimal max = request.budgetMax();

                if (request.budgetMode() == null) {
                        throw invalidRequest(
                                        "Informe a opção de orçamento.");
                }

                boolean valid = switch (request.budgetMode()) {
                        case NONE -> min == null && max == null;

                        case MINIMUM -> min != null && max == null;

                        case MAXIMUM -> min == null && max != null;

                        case RANGE -> min != null && max != null;
                };

                if (!valid) {
                        throw invalidRequest(
                                        "Os valores não correspondem à opção de orçamento.");
                }

                if ((min != null && min.signum() < 0)
                                || (max != null && max.signum() < 0)) {
                        throw invalidRequest(
                                        "Os valores do orçamento não podem ser negativos.");
                }

                if (min != null && max != null
                                && max.compareTo(min) < 0) {
                        throw invalidRequest(
                                        "O valor máximo não pode ser inferior ao mínimo.");
                }
        }

        private String normalizeOptionalText(String value) {
                if (value == null || value.isBlank()) {
                        return null;
                }

                return value.strip();
        }

        private ResponseStatusException invalidRequest(String message) {
                return new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                message);
        }

        private Event findOwnedEvent(
                        String hostEmail,
                        UUID eventId) {
                return eventRepository
                                .findByIdAndHost_Email(eventId, hostEmail)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Evento não encontrado."));
        }

        @Transactional(readOnly = true)
        public EventSummaryResponse getDetails(
                        String hostEmail,
                        UUID eventId) {
                Event event = findOwnedEvent(hostEmail, eventId);

                return toSummaryResponse(event);
        }

        private EventSummaryResponse toSummaryResponse(Event event) {

                String coverUrl = event.getCoverImageKey() != null
                                ? "/api/events/" + event.getId() + "/cover"
                                : null;

                return new EventSummaryResponse(
                                event.getId(),
                                event.getName(),
                                event.getDescription(),
                                event.getExchangeDate(),
                                coverUrl,
                                resolveBudgetMode(event),
                                event.getBudgetMin(),
                                event.getBudgetMax(),
                                event.getStatus(),
                                event.getCreatedAt());
        }

        private BudgetMode resolveBudgetMode(Event event) {

                boolean hasMinimum = event.getBudgetMin() != null;
                boolean hasMaximum = event.getBudgetMax() != null;

                if (hasMinimum && hasMaximum) {
                        return BudgetMode.RANGE;
                }

                if (hasMinimum) {
                        return BudgetMode.MINIMUM;
                }

                if (hasMaximum) {
                        return BudgetMode.MAXIMUM;
                }

                return BudgetMode.NONE;
        }

        @Transactional(readOnly = true)
        public List<EventSummaryResponse> listMyEvents(
                        String hostEmail) {
                return eventRepository
                                .findAllByHost_EmailOrderByCreatedAtDescIdDesc(hostEmail)
                                .stream()
                                .map(this::toSummaryResponse)
                                .toList();
        }

        @Transactional
        public EventSummaryResponse update(
                        String hostEmail,
                        UUID eventId,
                        CreateEventRequest request) {
                return update(
                                hostEmail,
                                eventId,
                                request,
                                CoverAction.KEEP,
                                null);
        }

        @Transactional
        public EventSummaryResponse update(
                        String hostEmail,
                        UUID eventId,
                        CreateEventRequest request,
                        CoverAction coverAction,
                        MultipartFile cover) {
                Event event = eventRepository
                                .findForUpdateByIdAndHost_Email(eventId, hostEmail)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Evento não encontrado."));

                if (event.getStatus() == EventStatus.CLOSED) {
                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "Eventos encerrados não podem ser editados.");
                }

                if (!Objects.equals(
                                event.getExchangeDate(),
                                request.exchangeDate())) {
                        validateExchangeDate(request.exchangeDate());
                }

                validateBudget(request);
                validateBudgetChange(event, request);
                validateCoverAction(coverAction, cover);

                event.updateInformation(
                                request.name().strip(),
                                normalizeOptionalText(request.description()),
                                request.exchangeDate(),
                                request.budgetMin(),
                                request.budgetMax());

                applyCoverAction(event, coverAction, cover);

                return toSummaryResponse(event);
        }

        private void validateCoverAction(
                        CoverAction action,
                        MultipartFile cover) {
                if (action == null) {
                        throw invalidRequest(
                                        "Informe a operação da imagem de capa.");
                }

                if (action == CoverAction.REPLACE) {
                        if (cover == null || cover.isEmpty()) {
                                throw invalidRequest(
                                                "Selecione uma nova imagem de capa.");
                        }

                        return;
                }

                if (cover != null) {
                        throw invalidRequest(
                                        "A operação selecionada não permite enviar uma imagem.");
                }
        }

        private void applyCoverAction(
                        Event event,
                        CoverAction action,
                        MultipartFile cover) {
                String previousKey = event.getCoverImageKey();

                switch (action) {
                        case KEEP -> {
                                return;
                        }

                        case REMOVE -> {
                                event.updateCover(null);
                        }

                        case REPLACE -> {
                                String newKey = imageStorageService
                                                .uploadEventCover(cover);

                                event.updateCover(newKey);
                        }
                }

                imageStorageService.deleteAfterCommit(previousKey);
        }

        private void validateBudgetChange(
                        Event event,
                        CreateEventRequest request) {
                if (event.getStatus() != EventStatus.DRAWN) {
                        return;
                }

                boolean minimumChanged = !sameAmount(
                                event.getBudgetMin(),
                                request.budgetMin());

                boolean maximumChanged = !sameAmount(
                                event.getBudgetMax(),
                                request.budgetMax());

                if (minimumChanged || maximumChanged) {
                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "O orçamento não pode ser alterado após o sorteio.");
                }
        }

        private boolean sameAmount(
                        BigDecimal first,
                        BigDecimal second) {
                if (first == null || second == null) {
                        return first == second;
                }

                return first.compareTo(second) == 0;
        }

        @Transactional
        public EventSummaryResponse close(
                        String hostEmail,
                        UUID eventId) {

                Event event = eventRepository
                                .findForUpdateByIdAndHost_Email(eventId, hostEmail)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Evento não encontrado."));

                if (event.getStatus() == EventStatus.CLOSED) {
                        return toSummaryResponse(event);
                }

                if (event.getStatus() != EventStatus.DRAWN) {
                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "O evento só pode ser encerrado após o sorteio.");
                }

                event.close();

                return toSummaryResponse(event);
        }

        @Transactional(readOnly = true)
        public EventInviteResponse getInvite(
                        String hostEmail,
                        UUID eventId) {

                Event event = findOwnedEvent(hostEmail, eventId);

                return new EventInviteResponse(
                                event.getInviteCode(),
                                event.getStatus() == EventStatus.OPEN);
        }

        @Transactional(readOnly = true)
        public PublicInviteResponse getPublicInvite(UUID inviteCode) {

                Event event = findInvitedEvent(inviteCode);

                String coverUrl = event.getCoverImageKey() != null
                                ? "/api/invites/" + inviteCode + "/cover"
                                : null;

                return new PublicInviteResponse(
                                event.getName(),
                                event.getDescription(),
                                event.getExchangeDate(),
                                coverUrl,
                                resolveBudgetMode(event),
                                event.getBudgetMin(),
                                event.getBudgetMax(),
                                event.getStatus() == EventStatus.OPEN);
        }

        private Event findInvitedEvent(UUID inviteCode) {

                return eventRepository
                                .findByInviteCode(inviteCode)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Convite não encontrado."));
        }

        @Transactional(readOnly = true)
        public ImageStorageService.StoredImage getPublicInviteCover(
                        UUID inviteCode) {

                Event event = findInvitedEvent(inviteCode);

                if (event.getCoverImageKey() == null) {
                        throw new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Evento sem imagem de capa.");
                }

                return imageStorageService.downloadImage(
                                event.getCoverImageKey());
        }

        @Transactional
        public EventSummaryResponse closeRegistrations(
                        String hostEmail,
                        UUID eventId) {

                Event event = eventRepository
                                .findForUpdateByIdAndHost_Email(eventId, hostEmail)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Evento não encontrado."));

                if (event.getStatus() != EventStatus.OPEN) {
                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "As inscrições não estão abertas.");
                }

                event.closeRegistrations();

                return toSummaryResponse(event);
        }
}