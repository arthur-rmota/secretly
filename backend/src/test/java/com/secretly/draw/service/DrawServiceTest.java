package com.secretly.draw.service;

import com.secretly.event.dto.CreateEventRequest;
import com.secretly.event.enums.BudgetMode;
import com.secretly.event.enums.EventStatus;
import com.secretly.event.repository.EventRepository;
import com.secretly.event.service.EventService;
import com.secretly.participant.entity.Participant;
import com.secretly.participant.repository.ParticipantRepository;
import com.secretly.user.entity.User;
import com.secretly.user.repository.UserRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class DrawServiceTest {

    @Autowired
    private DrawService drawService;

    @Autowired
    private EventService eventService;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private ParticipantRepository participantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private User createHost() {
        return userRepository.saveAndFlush(
                new User(
                        "Anfitrião de teste",
                        UUID.randomUUID() + "@example.com",
                        passwordEncoder.encode("SenhaTeste123")));
    }

    private UUID createEvent(User host, int totalParticipants) {

        var response = eventService.create(
                host.getEmail(),
                new CreateEventRequest(
                        "Amigo secreto",
                        null,
                        null,
                        BudgetMode.NONE,
                        null,
                        null));

        var event = eventRepository
                .findById(response.id())
                .orElseThrow();

        for (int i = 1; i < totalParticipants; i++) {
            participantRepository.save(
                    new Participant(
                            event,
                            "Convidado " + i,
                            UUID.randomUUID().toString()));
        }

        entityManager.flush();

        return event.getId();
    }

    private long countResults(UUID eventId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM draw_results WHERE event_id = ?",
                Long.class,
                eventId);
    }

    @Test
    void shouldCloseRegistrations() {

        User host = createHost();
        UUID eventId = createEvent(host, 3);

        eventService.closeRegistrations(
                host.getEmail(), eventId);

        entityManager.flush();
        entityManager.clear();

        var event = eventRepository
                .findById(eventId)
                .orElseThrow();

        assertEquals(
                EventStatus.REGISTRATION_CLOSED,
                event.getStatus());

        assertEquals(0L, countResults(eventId));
    }

    @Test
    void shouldDrawWithoutDuplicateOrSelfAssignments() {

        User host = createHost();
        UUID eventId = createEvent(host, 4);

        eventService.closeRegistrations(
                host.getEmail(), eventId);

        drawService.draw(host.getEmail(), eventId);

        entityManager.flush();
        entityManager.clear();

        var event = eventRepository
                .findById(eventId)
                .orElseThrow();

        assertEquals(EventStatus.DRAWN, event.getStatus());
        assertEquals(4L, countResults(eventId));

        Long distinctGivers = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(DISTINCT giver_id)
                        FROM draw_results
                        WHERE event_id = ?
                        """,
                Long.class,
                eventId);

        Long distinctReceivers = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(DISTINCT receiver_id)
                        FROM draw_results
                        WHERE event_id = ?
                        """,
                Long.class,
                eventId);

        Long selfAssignments = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM draw_results
                        WHERE event_id = ?
                        AND giver_id = receiver_id
                        """,
                Long.class,
                eventId);

        assertEquals(4L, distinctGivers.longValue());
        assertEquals(4L, distinctReceivers.longValue());
        assertEquals(0L, selfAssignments.longValue());
    }

    @Test
    void shouldRejectDrawWithOpenRegistrations() {

        User host = createHost();
        UUID eventId = createEvent(host, 3);

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> drawService.draw(
                        host.getEmail(), eventId));

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode());

        assertEquals(0L, countResults(eventId));
    }

    @Test
    void shouldRejectDrawWithLessThanThreeParticipants() {

        User host = createHost();
        UUID eventId = createEvent(host, 2);

        eventService.closeRegistrations(
                host.getEmail(), eventId);

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> drawService.draw(
                        host.getEmail(), eventId));

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode());

        assertEquals(0L, countResults(eventId));
    }

    @Test
    void shouldRejectDrawByAnotherHost() {

        User host = createHost();
        User anotherHost = createHost();

        UUID eventId = createEvent(host, 3);

        eventService.closeRegistrations(
                host.getEmail(), eventId);

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> drawService.draw(
                        anotherHost.getEmail(), eventId));

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        assertEquals(0L, countResults(eventId));
    }

    @Test
    void shouldRejectSecondDraw() {

        User host = createHost();
        UUID eventId = createEvent(host, 3);

        eventService.closeRegistrations(
                host.getEmail(), eventId);

        drawService.draw(host.getEmail(), eventId);

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> drawService.draw(
                        host.getEmail(), eventId));

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode());

        assertEquals(3L, countResults(eventId));
    }
}