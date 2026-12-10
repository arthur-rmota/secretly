package com.secretly.participant.service;

import com.secretly.event.entity.Event;
import com.secretly.event.enums.EventStatus;
import com.secretly.event.repository.EventRepository;
import com.secretly.participant.dto.GuestSessionResponse;
import com.secretly.participant.dto.JoinEventRequest;
import com.secretly.participant.dto.JoinEventResponse;
import com.secretly.participant.entity.Participant;
import com.secretly.participant.repository.ParticipantRepository;
import com.secretly.participant.security.GuestAccessToken;
import java.util.List;
import java.util.Comparator;
import com.secretly.participant.dto.ParticipantSummaryResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.secretly.participant.dto.UpdateParticipantNameRequest;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import com.secretly.wish.repository.WishRepository;
import com.secretly.wish.entity.Wish;
import com.secretly.common.storage.ImageStorageService;

@Service
public class ParticipantService {

        private final ParticipantRepository participantRepository;
        private final EventRepository eventRepository;
        private final WishRepository wishRepository;
        private final ImageStorageService imageStorageService;

        public ParticipantService(
                        ParticipantRepository participantRepository,
                        EventRepository eventRepository,
                        WishRepository wishRepository,
                        ImageStorageService imageStorageService) {

                this.participantRepository = participantRepository;
                this.eventRepository = eventRepository;
                this.wishRepository = wishRepository;
                this.imageStorageService = imageStorageService;
        }

        @Transactional
        public JoinEventResponse join(
                        UUID inviteCode,
                        JoinEventRequest request) {

                Event event = eventRepository
                                .findForUpdateByInviteCode(inviteCode)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Convite não encontrado."));

                if (event.getStatus() != EventStatus.OPEN) {
                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "As inscrições deste evento estão encerradas.");
                }

                String name = request.name().strip();

                if (name.isBlank() || name.length() > 120) {
                        throw new ResponseStatusException(
                                        HttpStatus.BAD_REQUEST,
                                        "Informe um nome válido.");
                }

                String accessToken = GuestAccessToken.generate();

                String accessTokenHash = GuestAccessToken.hash(accessToken);

                Participant participant = new Participant(
                                event,
                                name,
                                accessTokenHash);

                participantRepository.save(participant);

                return new JoinEventResponse(
                                participant.getId(),
                                participant.getName(),
                                event.getName(),
                                accessToken);
        }

        private Participant requireGuest(String accessToken) {

                if (accessToken == null ||
                                !accessToken.matches("[A-Za-z0-9_-]{43}")) {

                        throw new ResponseStatusException(
                                        HttpStatus.UNAUTHORIZED,
                                        "Acesso de convidado inválido.");
                }

                String hash = GuestAccessToken.hash(accessToken);

                return participantRepository
                                .findByAccessTokenHash(hash)
                                .filter(participant -> participant.getUser() == null)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.UNAUTHORIZED,
                                                "Acesso de convidado inválido."));
        }

        private Participant requireGuest(
                        UUID inviteCode,
                        String accessToken) {

                Participant participant = requireGuest(accessToken);

                if (!participant.getEvent()
                                .getInviteCode()
                                .equals(inviteCode)) {

                        throw new ResponseStatusException(
                                        HttpStatus.UNAUTHORIZED,
                                        "Acesso de convidado inválido.");
                }

                return participant;
        }

        private GuestSessionResponse toGuestSessionResponse(
                        Participant participant) {

                Event event = participant.getEvent();

                return new GuestSessionResponse(
                                participant.getId(),
                                participant.getName(),
                                event.getInviteCode(),
                                event.getName(),
                                event.getStatus());
        }

        @Transactional(readOnly = true)
        public GuestSessionResponse getGuestSession(
                        UUID inviteCode,
                        String accessToken) {

                Participant participant = requireGuest(
                                inviteCode, accessToken);

                return toGuestSessionResponse(participant);
        }

        @Transactional(readOnly = true)
        public GuestSessionResponse recoverAccess(
                        String accessToken) {

                Participant participant = requireGuest(accessToken);

                return toGuestSessionResponse(participant);
        }

        @Transactional(readOnly = true)
        public List<ParticipantSummaryResponse> listByEvent(
                        String hostEmail,
                        UUID eventId) {

                Event event = eventRepository
                                .findByIdAndHost_Email(eventId, hostEmail)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Evento não encontrado."));

                return participantRepository
                                .findAllByEvent_IdOrderByCreatedAtAscIdAsc(
                                                event.getId())
                                .stream()
                                .sorted(Comparator.comparing(
                                                participant -> participant.getUser() == null))
                                .map(participant -> new ParticipantSummaryResponse(
                                                participant.getId(),
                                                participant.getName(),
                                                participant.getUser() != null))
                                .toList();
        }

        @Transactional
        public ParticipantSummaryResponse updateName(
                        String hostEmail,
                        UUID eventId,
                        UUID participantId,
                        UpdateParticipantNameRequest request) {

                Event event = eventRepository
                                .findForUpdateByIdAndHost_Email(eventId, hostEmail)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Evento não encontrado."));

                if (event.getStatus() != EventStatus.OPEN &&
                                event.getStatus() != EventStatus.REGISTRATION_CLOSED) {

                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "Não é possível editar participantes após o sorteio.");
                }

                Participant participant = participantRepository
                                .findByIdAndEvent_Id(participantId, eventId)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Participante não encontrado."));

                String name = request.name() == null
                                ? ""
                                : request.name().strip();

                if (name.isBlank() || name.length() > 120) {
                        throw new ResponseStatusException(
                                        HttpStatus.BAD_REQUEST,
                                        "Informe um nome válido.");
                }

                participant.rename(name);

                return new ParticipantSummaryResponse(
                                participant.getId(),
                                participant.getName(),
                                participant.getUser() != null);
        }

        @Transactional
        public void remove(
                        String hostEmail,
                        UUID eventId,
                        UUID participantId) {

                Event event = eventRepository
                                .findForUpdateByIdAndHost_Email(eventId, hostEmail)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Evento não encontrado."));

                if (event.getStatus() != EventStatus.OPEN &&
                                event.getStatus() != EventStatus.REGISTRATION_CLOSED) {

                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "Não é possível remover participantes após o sorteio.");
                }

                Participant participant = participantRepository
                                .findByIdAndEvent_Id(participantId, eventId)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Participante não encontrado."));

                if (participant.getUser() != null) {
                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "O anfitrião não pode ser removido do evento.");
                }

                List<Wish> wishes = wishRepository
                                .findAllByParticipant_IdOrderByCreatedAtDescIdDesc(
                                                participant.getId());

                for (Wish wish : wishes) {
                        String imageKey = wish.getImageKey();

                        if (imageKey != null) {
                                imageStorageService.deleteAfterCommit(imageKey);
                        }
                }

                wishRepository.deleteAll(wishes);
                wishRepository.flush();

                participantRepository.delete(participant);
        }

        @Transactional(propagation = Propagation.MANDATORY)
        public Participant requireHostForUpdate(
                        String hostEmail,
                        UUID eventId) {

                Event event = eventRepository
                                .findForUpdateByIdAndHost_Email(eventId, hostEmail)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Evento não encontrado."));

                return participantRepository
                                .findByEvent_IdAndUser_Email(
                                                event.getId(),
                                                hostEmail)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Participação não encontrada."));
        }

        @Transactional(propagation = Propagation.MANDATORY)
        public Participant requireGuestForUpdate(
                        UUID inviteCode,
                        String accessToken) {

                if (accessToken == null ||
                                !accessToken.matches("[A-Za-z0-9_-]{43}")) {

                        throw new ResponseStatusException(
                                        HttpStatus.UNAUTHORIZED,
                                        "Acesso de convidado inválido.");
                }

                eventRepository
                                .findForUpdateByInviteCode(inviteCode)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.UNAUTHORIZED,
                                                "Acesso de convidado inválido."));

                return requireGuest(inviteCode, accessToken);
        }

        @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
        public Participant requireHostForRead(
                        String hostEmail,
                        UUID eventId) {

                Event event = eventRepository
                                .findByIdAndHost_Email(eventId, hostEmail)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Evento não encontrado."));

                return participantRepository
                                .findByEvent_IdAndUser_Email(
                                                event.getId(),
                                                hostEmail)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Participação não encontrada."));
        }

        @Transactional(propagation = Propagation.MANDATORY, readOnly = true)
        public Participant requireGuestForRead(
                        UUID inviteCode,
                        String accessToken) {

                return requireGuest(inviteCode, accessToken);
        }
}