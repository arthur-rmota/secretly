package com.secretly.draw.service;

import com.secretly.draw.entity.DrawResult;
import com.secretly.draw.repository.DrawResultRepository;
import com.secretly.event.entity.Event;
import com.secretly.event.enums.EventStatus;
import com.secretly.event.repository.EventRepository;
import com.secretly.participant.entity.Participant;
import com.secretly.participant.repository.ParticipantRepository;
import com.secretly.draw.dto.DrawResultResponse;
import com.secretly.participant.service.ParticipantService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class DrawService {

    private final EventRepository eventRepository;
    private final ParticipantRepository participantRepository;
    private final DrawResultRepository drawResultRepository;
    private final ParticipantService participantService;

    private final SecureRandom random = new SecureRandom();

    public DrawService(
            EventRepository eventRepository,
            ParticipantRepository participantRepository,
            DrawResultRepository drawResultRepository,
            ParticipantService participantService) {

        this.eventRepository = eventRepository;
        this.participantRepository = participantRepository;
        this.drawResultRepository = drawResultRepository;
        this.participantService = participantService;
    }

    @Transactional
    public void draw(String hostEmail, UUID eventId) {

        Event event = eventRepository
                .findForUpdateByIdAndHost_Email(eventId, hostEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Evento não encontrado."));

        if (event.getStatus() != EventStatus.REGISTRATION_CLOSED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "As inscrições precisam estar fechadas para realizar o sorteio.");
        }

        if (drawResultRepository.existsByEvent_Id(eventId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Este evento já possui um sorteio.");
        }

        List<Participant> participants = participantRepository
                .findAllByEvent_IdOrderByCreatedAtAscIdAsc(eventId);

        if (participants.size() < 3) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "São necessários pelo menos três participantes.");
        }

        List<Participant> receivers = shuffleReceivers(participants);

        List<DrawResult> results = new ArrayList<>();

        for (int i = 0; i < participants.size(); i++) {

            Participant giver = participants.get(i);
            Participant receiver = receivers.get(i);

            results.add(new DrawResult(
                    event,
                    giver,
                    receiver));
        }

        drawResultRepository.saveAllAndFlush(results);

        event.markAsDrawn();
    }

    @Transactional(readOnly = true)
    public DrawResultResponse getResultForHost(
            String hostEmail,
            UUID eventId) {

        Participant participant = participantService
                .requireHostForRead(hostEmail, eventId);

        return getResult(participant);
    }

    @Transactional(readOnly = true)
    public DrawResultResponse getResultForGuest(
            UUID inviteCode,
            String accessToken) {

        Participant participant = participantService
                .requireGuestForRead(inviteCode, accessToken);

        return getResult(participant);
    }

    private DrawResultResponse getResult(
            Participant participant) {

        Event event = participant.getEvent();

        if (event.getStatus() != EventStatus.DRAWN &&
                event.getStatus() != EventStatus.CLOSED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "O sorteio ainda não foi realizado.");
        }

        DrawResult result = drawResultRepository
                .findByEvent_IdAndGiver_Id(
                        event.getId(),
                        participant.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Resultado não encontrado."));

        return new DrawResultResponse(
                result.getReceiver().getName());
    }

    private List<Participant> shuffleReceivers(
            List<Participant> participants) {

        List<Participant> receivers = new ArrayList<>(participants);

        do {
            Collections.shuffle(receivers, random);
        } while (hasSelfDraw(participants, receivers));

        return receivers;
    }

    private boolean hasSelfDraw(
            List<Participant> participants,
            List<Participant> receivers) {

        for (int i = 0; i < participants.size(); i++) {

            if (participants.get(i).getId()
                    .equals(receivers.get(i).getId())) {

                return true;
            }
        }

        return false;
    }
}