package com.secretly.event.service;

import com.secretly.event.dto.CreateEventRequest;
import com.secretly.event.entity.Event;
import com.secretly.event.enums.BudgetMode;
import com.secretly.event.enums.EventStatus;
import com.secretly.event.repository.EventRepository;
import com.secretly.participant.entity.Participant;
import com.secretly.participant.repository.ParticipantRepository;
import com.secretly.user.entity.User;
import com.secretly.user.repository.UserRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class EventServiceTest {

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

    @PersistenceContext
    private EntityManager entityManager;

    private User createHost(String name) {
        return userRepository.saveAndFlush(
                new User(
                        name,
                        UUID.randomUUID() + "@example.com",
                        passwordEncoder.encode("SenhaTeste123")
                )
        );
    }

    private LocalDate today() {
        return LocalDate.now(ZoneId.of("America/Sao_Paulo"));
    }

    @ParameterizedTest
    @CsvSource(
            value = {
                    "NONE, NULL, NULL",
                    "MINIMUM, 50.00, NULL",
                    "MAXIMUM, NULL, 100.00",
                    "RANGE, 50.00, 100.00"
            },
            nullValues = "NULL"
    )
    void shouldCreateEventAndHostParticipant(
            BudgetMode mode,
            BigDecimal min,
            BigDecimal max
    ) {
        User host = createHost("Anfitrião de teste");

        CreateEventRequest request = new CreateEventRequest(
                "  Amigo Secreto  ",
                "  Confraternização  ",
                today().plusDays(10),
                mode,
                min,
                max
        );

        var response = eventService.create(
                host.getEmail(),
                request
        );

        entityManager.flush();
        entityManager.clear();

        Event event = eventRepository
                .findById(response.id())
                .orElseThrow();

        Participant participant = participantRepository
                .findById(response.hostParticipantId())
                .orElseThrow();

        assertEquals("Amigo Secreto", event.getName());
        assertEquals("Confraternização", event.getDescription());

        assertEquals(
                request.exchangeDate(),
                event.getExchangeDate()
        );

        assertEquals(EventStatus.OPEN, event.getStatus());
        assertEquals(mode, response.budgetMode());

        assertEquals(min, event.getBudgetMin());
        assertEquals(max, event.getBudgetMax());

        assertEquals(host.getId(), event.getHost().getId());
        assertEquals(host.getId(), participant.getUser().getId());
        assertEquals(event.getId(), participant.getEvent().getId());
        assertEquals(host.getName(), participant.getName());

        assertNull(event.getCoverImageKey());
        assertNotNull(event.getCreatedAt());
        assertNotNull(participant.getCreatedAt());

        Long participantCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM participants WHERE event_id = ?",
                Long.class,
                event.getId()
        );

        assertEquals(1L, participantCount.longValue());
    }

    @ParameterizedTest
    @CsvSource(
            value = {
                    "NONE, 10.00, NULL",
                    "MINIMUM, NULL, NULL",
                    "MAXIMUM, 10.00, 20.00",
                    "RANGE, 100.00, 50.00",
                    "RANGE, 50.00, NULL",
                    "MINIMUM, -1.00, NULL"
            },
            nullValues = "NULL"
    )
    void shouldRejectInvalidBudget(
            BudgetMode mode,
            BigDecimal min,
            BigDecimal max
    ) {
        User host = createHost("Anfitrião de teste");

        CreateEventRequest request = new CreateEventRequest(
                "Amigo Secreto",
                null,
                null,
                mode,
                min,
                max
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> eventService.create(host.getEmail(), request)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldRejectPastExchangeDate() {
        User host = createHost("Anfitrião de teste");

        CreateEventRequest request = new CreateEventRequest(
                "Amigo Secreto",
                null,
                today().minusDays(1),
                BudgetMode.NONE,
                null,
                null
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> eventService.create(host.getEmail(), request)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldRejectUnknownHost() {
        CreateEventRequest request = new CreateEventRequest(
                "Amigo Secreto",
                null,
                null,
                BudgetMode.NONE,
                null,
                null
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> eventService.create(
                        UUID.randomUUID() + "@example.com",
                        request
                )
        );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void shouldRollbackEventWhenParticipantCreationFails() {
        User host = createHost(" ");

        try {
            CreateEventRequest request = new CreateEventRequest(
                    "Evento de teste",
                    null,
                    null,
                    BudgetMode.NONE,
                    null,
                    null
            );

            assertThrows(
                    DataIntegrityViolationException.class,
                    () -> eventService.create(
                            host.getEmail(),
                            request
                    )
            );

            Long eventCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM events WHERE host_id = ?",
                    Long.class,
                    host.getId()
            );

            assertEquals(0L, eventCount.longValue());

        } finally {
            jdbcTemplate.update(
                    "DELETE FROM events WHERE host_id = ?",
                    host.getId()
            );

            userRepository.deleteById(host.getId());
        }
    }
}