package com.secretly.event.service;

import com.secretly.wish.service.WishService;
import com.secretly.wish.repository.WishRepository;
import com.secretly.wish.dto.CreateWishRequest;
import com.secretly.event.dto.CreateEventRequest;
import com.secretly.event.entity.Event;
import com.secretly.event.enums.BudgetMode;
import com.secretly.event.enums.EventStatus;
import com.secretly.event.repository.EventRepository;
import com.secretly.participant.entity.Participant;
import com.secretly.participant.repository.ParticipantRepository;
import com.secretly.user.entity.User;
import com.secretly.user.repository.UserRepository;
import com.secretly.event.dto.EventSummaryResponse;
import java.util.List;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import com.secretly.participant.dto.JoinEventRequest;
import com.secretly.participant.service.ParticipantService;
import com.secretly.participant.security.GuestAccessToken;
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
import com.secretly.participant.dto.UpdateParticipantNameRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import com.secretly.wish.enums.ImageAction;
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
                                                passwordEncoder.encode("SenhaTeste123")));
        }

        private LocalDate today() {
                return LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        }

        @ParameterizedTest
        @CsvSource(value = {
                        "NONE, NULL, NULL",
                        "MINIMUM, 50.00, NULL",
                        "MAXIMUM, NULL, 100.00",
                        "RANGE, 50.00, 100.00"
        }, nullValues = "NULL")
        void shouldCreateEventAndHostParticipant(
                        BudgetMode mode,
                        BigDecimal min,
                        BigDecimal max) {
                User host = createHost("Anfitrião de teste");

                CreateEventRequest request = new CreateEventRequest(
                                "  Amigo Secreto  ",
                                "  Confraternização  ",
                                today().plusDays(10),
                                mode,
                                min,
                                max);

                var response = eventService.create(
                                host.getEmail(),
                                request);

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
                                event.getExchangeDate());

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
                                event.getId());

                assertEquals(1L, participantCount.longValue());
        }

        @ParameterizedTest
        @CsvSource(value = {
                        "NONE, 10.00, NULL",
                        "MINIMUM, NULL, NULL",
                        "MAXIMUM, 10.00, 20.00",
                        "RANGE, 100.00, 50.00",
                        "RANGE, 50.00, NULL",
                        "MINIMUM, -1.00, NULL"
        }, nullValues = "NULL")
        void shouldRejectInvalidBudget(
                        BudgetMode mode,
                        BigDecimal min,
                        BigDecimal max) {
                User host = createHost("Anfitrião de teste");

                CreateEventRequest request = new CreateEventRequest(
                                "Amigo Secreto",
                                null,
                                null,
                                mode,
                                min,
                                max);

                ResponseStatusException exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.create(host.getEmail(), request));

                assertEquals(
                                HttpStatus.BAD_REQUEST,
                                exception.getStatusCode());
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
                                null);

                ResponseStatusException exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.create(host.getEmail(), request));

                assertEquals(
                                HttpStatus.BAD_REQUEST,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectUnknownHost() {
                CreateEventRequest request = new CreateEventRequest(
                                "Amigo Secreto",
                                null,
                                null,
                                BudgetMode.NONE,
                                null,
                                null);

                ResponseStatusException exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.create(
                                                UUID.randomUUID() + "@example.com",
                                                request));

                assertEquals(
                                HttpStatus.UNAUTHORIZED,
                                exception.getStatusCode());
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
                                        null);

                        assertThrows(
                                        DataIntegrityViolationException.class,
                                        () -> eventService.create(
                                                        host.getEmail(),
                                                        request));

                        Long eventCount = jdbcTemplate.queryForObject(
                                        "SELECT COUNT(*) FROM events WHERE host_id = ?",
                                        Long.class,
                                        host.getId());

                        assertEquals(0L, eventCount.longValue());

                } finally {
                        jdbcTemplate.update(
                                        "DELETE FROM events WHERE host_id = ?",
                                        host.getId());

                        userRepository.deleteById(host.getId());
                }
        }

        private Event createTestEvent(
                        User host,
                        String name,
                        String coverImageKey,
                        BigDecimal min,
                        BigDecimal max) {
                return eventRepository.saveAndFlush(
                                new Event(
                                                host,
                                                name,
                                                null,
                                                null,
                                                coverImageKey,
                                                min,
                                                max));
        }

        @Test
        void shouldListOnlyEventsOwnedByAuthenticatedHost() {
                User firstHost = createHost("Primeiro anfitrião");
                User secondHost = createHost("Segundo anfitrião");

                Event firstEvent = createTestEvent(
                                firstHost,
                                "Evento da família",
                                null,
                                null,
                                null);

                Event secondEvent = createTestEvent(
                                firstHost,
                                "Evento dos amigos",
                                null,
                                null,
                                null);

                Event privateEvent = createTestEvent(
                                secondHost,
                                "Evento de outro anfitrião",
                                null,
                                null,
                                null);

                entityManager.clear();

                List<EventSummaryResponse> events = eventService.listMyEvents(firstHost.getEmail());

                List<UUID> ids = events.stream()
                                .map(event -> event.id())
                                .toList();

                assertEquals(2, events.size());

                assertTrue(ids.contains(firstEvent.getId()));
                assertTrue(ids.contains(secondEvent.getId()));

                assertFalse(ids.contains(privateEvent.getId()));
        }

        @Test
        void shouldListMostRecentEventsFirst() {
                User host = createHost("Anfitrião");

                Event older = createTestEvent(
                                host, "Evento antigo", null, null, null);

                Event newer = createTestEvent(
                                host, "Evento recente", null, null, null);

                jdbcTemplate.update(
                                """
                                                UPDATE events
                                                SET created_at = CURRENT_TIMESTAMP - INTERVAL '1 day'
                                                WHERE id = ?
                                                """,
                                older.getId());

                entityManager.clear();

                List<EventSummaryResponse> events = eventService.listMyEvents(host.getEmail());

                assertEquals(2, events.size());
                assertEquals(newer.getId(), events.get(0).id());
                assertEquals(older.getId(), events.get(1).id());
        }

        @Test
        void shouldReturnEmptyListWhenHostHasNoEvents() {
                User host = createHost("Anfitrião sem eventos");

                List<EventSummaryResponse> events = eventService.listMyEvents(host.getEmail());

                assertNotNull(events);
                assertTrue(events.isEmpty());
        }

        @ParameterizedTest
        @CsvSource(value = {
                        "NONE, NULL, NULL",
                        "MINIMUM, 50.00, NULL",
                        "MAXIMUM, NULL, 100.00",
                        "RANGE, 50.00, 100.00"
        }, nullValues = "NULL")
        void shouldResolveBudgetModeWhenListingEvents(
                        BudgetMode mode,
                        BigDecimal min,
                        BigDecimal max) {
                User host = createHost("Anfitrião");

                createTestEvent(
                                host,
                                "Amigo secreto",
                                null,
                                min,
                                max);

                entityManager.clear();

                var events = eventService.listMyEvents(host.getEmail());

                assertEquals(1, events.size());

                var event = events.getFirst();

                assertEquals(mode, event.budgetMode());
                assertEquals(min, event.budgetMin());
                assertEquals(max, event.budgetMax());
        }

        @Test
        void shouldReturnProtectedCoverUrl() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host,
                                "Evento com capa",
                                "events/covers/test-image.png",
                                null,
                                null);

                var events = eventService.listMyEvents(host.getEmail());

                assertEquals(1, events.size());

                assertEquals(
                                "/api/events/" + event.getId() + "/cover",
                                events.getFirst().coverUrl());
        }

        @Test
        void shouldReturnNullCoverUrlWhenEventHasNoCover() {
                User host = createHost("Anfitrião");

                createTestEvent(
                                host,
                                "Evento sem capa",
                                null,
                                null,
                                null);

                var events = eventService.listMyEvents(host.getEmail());

                assertEquals(1, events.size());
                assertNull(events.getFirst().coverUrl());
        }

        @Test
        void shouldReturnOwnedEventDetails() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host,
                                "Amigo Secreto",
                                "events/covers/test.png",
                                new BigDecimal("50.00"),
                                new BigDecimal("100.00"));

                entityManager.clear();

                var response = eventService.getDetails(
                                host.getEmail(),
                                event.getId());

                assertEquals(event.getId(), response.id());
                assertEquals("Amigo Secreto", response.name());
                assertEquals(EventStatus.OPEN, response.status());
                assertEquals(BudgetMode.RANGE, response.budgetMode());

                assertEquals(
                                "/api/events/" + event.getId() + "/cover",
                                response.coverUrl());
        }

        @Test
        void shouldRejectAccessToAnotherHostEvent() {
                User owner = createHost("Organizador");
                User otherHost = createHost("Outro anfitrião");

                Event event = createTestEvent(
                                owner,
                                "Evento privado",
                                null,
                                null,
                                null);

                entityManager.clear();

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.getDetails(
                                                otherHost.getEmail(),
                                                event.getId()));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectNonexistentEvent() {
                User host = createHost("Anfitrião");

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.getDetails(
                                                host.getEmail(),
                                                UUID.randomUUID()));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Test
        void shouldUpdateOwnedEvent() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Evento antigo", null, null, null);

                var request = new CreateEventRequest(
                                "  Evento atualizado  ",
                                "Nova descrição",
                                today().plusDays(10),
                                BudgetMode.MINIMUM,
                                new BigDecimal("150.00"),
                                null);

                eventService.update(host.getEmail(), event.getId(), request);

                entityManager.flush();
                entityManager.clear();

                Event updated = eventRepository
                                .findById(event.getId())
                                .orElseThrow();

                assertEquals("Evento atualizado", updated.getName());
                assertEquals("Nova descrição", updated.getDescription());
                assertEquals(request.exchangeDate(), updated.getExchangeDate());
                assertEquals(new BigDecimal("150.00"), updated.getBudgetMin());
                assertEquals(EventStatus.OPEN, updated.getStatus());
                assertEquals(host.getId(), updated.getHost().getId());
        }

        @Test
        void shouldRejectUpdatingAnotherHostEvent() {
                User owner = createHost("Organizador");
                User otherHost = createHost("Outro anfitrião");

                Event event = createTestEvent(
                                owner, "Evento privado", null, null, null);

                var request = new CreateEventRequest(
                                "Nome alterado",
                                null,
                                null,
                                BudgetMode.NONE,
                                null,
                                null);

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.update(
                                                otherHost.getEmail(),
                                                event.getId(),
                                                request));

                assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        }

        @ParameterizedTest
        @CsvSource({
                        "CLOSED",
                        "DRAWN"
        })
        void shouldRejectForbiddenEventUpdate(EventStatus status) {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                jdbcTemplate.update(
                                "UPDATE events SET status = ? WHERE id = ?",
                                status.name(),
                                event.getId());

                entityManager.clear();

                var request = new CreateEventRequest(
                                "Evento atualizado",
                                null,
                                null,
                                BudgetMode.MINIMUM,
                                new BigDecimal("100.00"),
                                null);

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.update(
                                                host.getEmail(),
                                                event.getId(),
                                                request));

                assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        }

        @Test
        void shouldAllowUpdatingInformationAfterDraw() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host,
                                "Evento original",
                                null,
                                new BigDecimal("100.00"),
                                null);

                jdbcTemplate.update(
                                "UPDATE events SET status = 'DRAWN' WHERE id = ?",
                                event.getId());

                entityManager.clear();

                var request = new CreateEventRequest(
                                "Novo nome",
                                "Nova descrição",
                                null,
                                BudgetMode.MINIMUM,
                                new BigDecimal("100.0"),
                                null);

                var response = eventService.update(
                                host.getEmail(),
                                event.getId(),
                                request);

                assertEquals("Novo nome", response.name());
                assertEquals(EventStatus.DRAWN, response.status());
                assertEquals(0, response.budgetMin().compareTo(
                                new BigDecimal("100.00")));
        }

        @Test
        void shouldCloseDrawnEvent() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                jdbcTemplate.update(
                                "UPDATE events SET status = 'DRAWN' WHERE id = ?",
                                event.getId());

                entityManager.clear();

                var response = eventService.close(
                                host.getEmail(),
                                event.getId());

                entityManager.flush();
                entityManager.clear();

                Event closed = eventRepository
                                .findById(event.getId())
                                .orElseThrow();

                assertEquals(EventStatus.CLOSED, response.status());
                assertEquals(EventStatus.CLOSED, closed.getStatus());
                assertEquals(event.getName(), closed.getName());
        }

        @ParameterizedTest
        @CsvSource({
                        "OPEN",
                        "REGISTRATION_CLOSED"
        })
        void shouldRejectClosingEventBeforeDraw(EventStatus status) {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                jdbcTemplate.update(
                                "UPDATE events SET status = ? WHERE id = ?",
                                status.name(),
                                event.getId());

                entityManager.clear();

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.close(
                                                host.getEmail(),
                                                event.getId()));

                assertEquals(
                                HttpStatus.CONFLICT,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectClosingAnotherHostEvent() {
                User owner = createHost("Organizador");
                User otherHost = createHost("Outro anfitrião");

                Event event = createTestEvent(
                                owner, "Evento privado", null, null, null);

                jdbcTemplate.update(
                                "UPDATE events SET status = 'DRAWN' WHERE id = ?",
                                event.getId());

                entityManager.clear();

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.close(
                                                otherHost.getEmail(),
                                                event.getId()));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Test
        void shouldAllowClosingAlreadyClosedEvent() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                jdbcTemplate.update(
                                "UPDATE events SET status = 'CLOSED' WHERE id = ?",
                                event.getId());

                entityManager.clear();

                var response = eventService.close(
                                host.getEmail(),
                                event.getId());

                assertEquals(EventStatus.CLOSED, response.status());
        }

        @Test
        void shouldGenerateUniqueInviteCodes() {
                User host = createHost("Anfitrião");

                Event first = createTestEvent(
                                host, "Evento 1", null, null, null);

                Event second = createTestEvent(
                                host, "Evento 2", null, null, null);

                entityManager.clear();

                var firstInvite = eventService.getInvite(
                                host.getEmail(), first.getId());

                var secondInvite = eventService.getInvite(
                                host.getEmail(), second.getId());

                assertNotNull(firstInvite.inviteCode());
                assertNotNull(secondInvite.inviteCode());

                assertNotEquals(
                                firstInvite.inviteCode(),
                                secondInvite.inviteCode());

                assertTrue(firstInvite.acceptingParticipants());
        }

        @Test
        void shouldRejectInviteAccessFromAnotherHost() {
                User owner = createHost("Organizador");
                User other = createHost("Outro anfitrião");

                Event event = createTestEvent(
                                owner, "Evento privado", null, null, null);

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.getInvite(
                                                other.getEmail(), event.getId()));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @ParameterizedTest
        @CsvSource({
                        "OPEN, true",
                        "REGISTRATION_CLOSED, false",
                        "DRAWN, false",
                        "CLOSED, false"
        })
        void shouldValidateInviteAvailability(
                        EventStatus status,
                        boolean acceptingParticipants) {

                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                jdbcTemplate.update(
                                "UPDATE events SET status = ? WHERE id = ?",
                                status.name(),
                                event.getId());

                entityManager.clear();

                var response = eventService.getPublicInvite(
                                event.getInviteCode());

                assertEquals("Amigo secreto", response.name());

                assertEquals(
                                acceptingParticipants,
                                response.acceptingParticipants());

                assertNull(response.coverUrl());
        }

        @Test
        void shouldRejectUnknownInvite() {
                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> eventService.getPublicInvite(
                                                UUID.randomUUID()));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Test
        void shouldReturnPublicCoverUrl() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Evento com capa", "test-cover.png",
                                null, null);

                var response = eventService.getPublicInvite(
                                event.getInviteCode());

                assertEquals(
                                "/api/invites/" + event.getInviteCode() + "/cover",
                                response.coverUrl());
        }

        @Autowired
        private ParticipantService participantService;

        @Test
        void shouldJoinEventWithoutUserAccount() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var response = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("  João Silva  "));

                entityManager.flush();
                entityManager.clear();

                Participant participant = participantRepository
                                .findById(response.participantId())
                                .orElseThrow();

                assertEquals("João Silva", participant.getName());
                assertEquals(event.getId(), participant.getEvent().getId());
                assertNull(participant.getUser());

                assertNotNull(response.accessToken());
                assertEquals(43, response.accessToken().length());

                assertEquals(
                                GuestAccessToken.hash(response.accessToken()),
                                participant.getAccessTokenHash());

                assertNotEquals(
                                response.accessToken(),
                                participant.getAccessTokenHash());
        }

        @ParameterizedTest
        @CsvSource({
                        "REGISTRATION_CLOSED",
                        "DRAWN",
                        "CLOSED"
        })
        void shouldRejectJoiningUnavailableEvent(EventStatus status) {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                jdbcTemplate.update(
                                "UPDATE events SET status = ? WHERE id = ?",
                                status.name(),
                                event.getId());

                entityManager.clear();

                long before = participantRepository.count();

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.join(
                                                event.getInviteCode(),
                                                new JoinEventRequest("Convidado")));

                assertEquals(
                                HttpStatus.CONFLICT,
                                exception.getStatusCode());

                assertEquals(before, participantRepository.count());
        }

        @Test
        void shouldRejectJoiningUnknownInvite() {
                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.join(
                                                UUID.randomUUID(),
                                                new JoinEventRequest("Convidado")));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Test
        void shouldGenerateDifferentTokensForDifferentEvents() {
                User host = createHost("Anfitrião");

                Event first = createTestEvent(
                                host, "Evento 1", null, null, null);

                Event second = createTestEvent(
                                host, "Evento 2", null, null, null);

                var firstParticipant = participantService.join(
                                first.getInviteCode(),
                                new JoinEventRequest("Arthur"));

                var secondParticipant = participantService.join(
                                second.getInviteCode(),
                                new JoinEventRequest("Arthur"));

                assertNotEquals(
                                firstParticipant.participantId(),
                                secondParticipant.participantId());

                assertNotEquals(
                                firstParticipant.accessToken(),
                                secondParticipant.accessToken());
        }

        @Test
        void shouldRecognizeGuestWithValidToken() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var participant = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Arthur"));

                entityManager.flush();
                entityManager.clear();

                var session = participantService.getGuestSession(
                                event.getInviteCode(),
                                participant.accessToken());

                assertEquals(
                                participant.participantId(),
                                session.participantId());

                assertEquals("Arthur", session.name());
                assertEquals(event.getInviteCode(), session.inviteCode());
                assertEquals("Amigo secreto", session.eventName());
                assertEquals(EventStatus.OPEN, session.eventStatus());
        }

        @Test
        void shouldRejectGuestWithoutToken() {
                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.getGuestSession(
                                                UUID.randomUUID(), null));

                assertEquals(
                                HttpStatus.UNAUTHORIZED,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectInvalidGuestToken() {
                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.getGuestSession(
                                                UUID.randomUUID(), "invalid-token"));

                assertEquals(
                                HttpStatus.UNAUTHORIZED,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectUnknownGuestToken() {
                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.getGuestSession(
                                                UUID.randomUUID(),
                                                GuestAccessToken.generate()));

                assertEquals(
                                HttpStatus.UNAUTHORIZED,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectGuestAccessToAnotherEvent() {
                User host = createHost("Anfitrião");

                Event first = createTestEvent(
                                host, "Evento 1", null, null, null);

                Event second = createTestEvent(
                                host, "Evento 2", null, null, null);

                var participant = participantService.join(
                                first.getInviteCode(),
                                new JoinEventRequest("Arthur"));

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.getGuestSession(
                                                second.getInviteCode(),
                                                participant.accessToken()));

                assertEquals(
                                HttpStatus.UNAUTHORIZED,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectAccessFromRemovedParticipant() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var participant = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Arthur"));

                participantRepository.deleteById(
                                participant.participantId());

                entityManager.flush();
                entityManager.clear();

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.getGuestSession(
                                                event.getInviteCode(),
                                                participant.accessToken()));

                assertEquals(
                                HttpStatus.UNAUTHORIZED,
                                exception.getStatusCode());
        }

        @Test
        void shouldRecoverExistingGuestWithoutCreatingParticipant() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var participant = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Arthur"));

                entityManager.flush();
                entityManager.clear();

                long before = participantRepository.count();

                var session = participantService.recoverAccess(
                                participant.accessToken());

                var secondSession = participantService.recoverAccess(
                                participant.accessToken());

                assertEquals(
                                participant.participantId(),
                                session.participantId());

                assertEquals(session, secondSession);
                assertEquals("Arthur", session.name());
                assertEquals(event.getInviteCode(), session.inviteCode());

                assertEquals(before, participantRepository.count());
        }

        @Test
        void shouldRejectRecoveryWithUnknownToken() {
                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.recoverAccess(
                                                GuestAccessToken.generate()));

                assertEquals(
                                HttpStatus.UNAUTHORIZED,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectRecoveryOfRemovedParticipant() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var participant = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Arthur"));

                participantRepository.deleteById(
                                participant.participantId());

                entityManager.flush();
                entityManager.clear();

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.recoverAccess(
                                                participant.accessToken()));

                assertEquals(
                                HttpStatus.UNAUTHORIZED,
                                exception.getStatusCode());
        }

        @ParameterizedTest
        @CsvSource({
                        "REGISTRATION_CLOSED",
                        "DRAWN",
                        "CLOSED"
        })
        void shouldRecoverGuestRegardlessOfEventStatus(
                        EventStatus status) {

                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var participant = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Arthur"));

                entityManager.flush();

                jdbcTemplate.update(
                                "UPDATE events SET status = ? WHERE id = ?",
                                status.name(),
                                event.getId());

                entityManager.clear();

                var session = participantService.recoverAccess(
                                participant.accessToken());

                assertEquals(
                                participant.participantId(),
                                session.participantId());

                assertEquals(status, session.eventStatus());
        }

        @Test
        void shouldListHostAndGuestsFromOwnedEvent() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                participantRepository.saveAndFlush(
                                new Participant(event, host, "Anfitrião"));

                var guest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Arthur"));

                Event otherEvent = createTestEvent(
                                host, "Outro evento", null, null, null);

                participantService.join(
                                otherEvent.getInviteCode(),
                                new JoinEventRequest("Outro convidado"));

                entityManager.flush();
                entityManager.clear();

                var participants = participantService.listByEvent(
                                host.getEmail(),
                                event.getId());

                assertEquals(2, participants.size());

                assertEquals("Anfitrião", participants.get(0).name());
                assertTrue(participants.get(0).host());

                assertEquals("Arthur", participants.get(1).name());
                assertFalse(participants.get(1).host());

                assertEquals(
                                guest.participantId(),
                                participants.get(1).id());
        }

        @Test
        void shouldRejectParticipantListingFromAnotherHost() {
                User owner = createHost("Proprietário");
                User otherHost = createHost("Outro anfitrião");

                Event event = createTestEvent(
                                owner, "Evento privado", null, null, null);

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.listByEvent(
                                                otherHost.getEmail(),
                                                event.getId()));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectParticipantListingFromUnknownEvent() {
                User host = createHost("Anfitrião");

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.listByEvent(
                                                host.getEmail(),
                                                UUID.randomUUID()));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Test
        void shouldRenameGuestWithoutChangingPrivateAccess() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var guest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Nome antigo"));

                var updated = participantService.updateName(
                                host.getEmail(),
                                event.getId(),
                                guest.participantId(),
                                new UpdateParticipantNameRequest("  Felipe  "));

                entityManager.flush();
                entityManager.clear();

                assertEquals(guest.participantId(), updated.id());
                assertEquals("Felipe", updated.name());
                assertFalse(updated.host());

                var session = participantService.recoverAccess(
                                guest.accessToken());

                assertEquals(guest.participantId(), session.participantId());
                assertEquals("Felipe", session.name());

                var stored = participantRepository
                                .findById(guest.participantId())
                                .orElseThrow();

                assertEquals(
                                GuestAccessToken.hash(guest.accessToken()),
                                stored.getAccessTokenHash());
        }

        @ParameterizedTest
        @CsvSource({
                        "OPEN, true",
                        "REGISTRATION_CLOSED, true",
                        "DRAWN, false",
                        "CLOSED, false"
        })
        void shouldRespectEventStatusWhenRenaming(
                        EventStatus status,
                        boolean allowed) {

                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var guest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Arthur"));

                entityManager.flush();

                jdbcTemplate.update(
                                "UPDATE events SET status = ? WHERE id = ?",
                                status.name(),
                                event.getId());

                entityManager.clear();

                var request = new UpdateParticipantNameRequest("Felipe");

                if (allowed) {
                        var updated = participantService.updateName(
                                        host.getEmail(),
                                        event.getId(),
                                        guest.participantId(),
                                        request);

                        assertEquals("Felipe", updated.name());
                } else {
                        var exception = assertThrows(
                                        ResponseStatusException.class,
                                        () -> participantService.updateName(
                                                        host.getEmail(),
                                                        event.getId(),
                                                        guest.participantId(),
                                                        request));

                        assertEquals(
                                        HttpStatus.CONFLICT,
                                        exception.getStatusCode());
                }
        }

        @Test
        void shouldRejectRenamingByAnotherHost() {
                User owner = createHost("Proprietário");
                User otherHost = createHost("Outro anfitrião");

                Event event = createTestEvent(
                                owner, "Amigo secreto", null, null, null);

                var guest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Arthur"));

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.updateName(
                                                otherHost.getEmail(),
                                                event.getId(),
                                                guest.participantId(),
                                                new UpdateParticipantNameRequest("Felipe")));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectRenamingParticipantFromAnotherEvent() {
                User host = createHost("Anfitrião");

                Event firstEvent = createTestEvent(
                                host, "Primeiro evento", null, null, null);

                Event secondEvent = createTestEvent(
                                host, "Segundo evento", null, null, null);

                var guest = participantService.join(
                                secondEvent.getInviteCode(),
                                new JoinEventRequest("Arthur"));

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.updateName(
                                                host.getEmail(),
                                                firstEvent.getId(),
                                                guest.participantId(),
                                                new UpdateParticipantNameRequest("Felipe")));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Test
        void shouldRemoveGuestAndInvalidatePrivateAccess() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var guest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                participantService.remove(
                                host.getEmail(),
                                event.getId(),
                                guest.participantId());

                entityManager.flush();
                entityManager.clear();

                assertFalse(
                                participantRepository.existsById(
                                                guest.participantId()));

                var newGuest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                assertNotEquals(
                                guest.participantId(),
                                newGuest.participantId());

                assertNotEquals(
                                guest.accessToken(),
                                newGuest.accessToken());

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.recoverAccess(
                                                guest.accessToken()));

                assertEquals(
                                HttpStatus.UNAUTHORIZED,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectHostRemoval() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                Participant participant = participantRepository
                                .saveAndFlush(
                                                new Participant(event, host, "Anfitrião"));

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.remove(
                                                host.getEmail(),
                                                event.getId(),
                                                participant.getId()));

                assertEquals(
                                HttpStatus.CONFLICT,
                                exception.getStatusCode());

                assertTrue(
                                participantRepository.existsById(
                                                participant.getId()));
        }

        @ParameterizedTest
        @CsvSource({
                        "OPEN, true",
                        "REGISTRATION_CLOSED, true",
                        "DRAWN, false",
                        "CLOSED, false"
        })
        void shouldRespectEventStatusWhenRemoving(
                        EventStatus status,
                        boolean allowed) {

                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var guest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                entityManager.flush();

                jdbcTemplate.update(
                                "UPDATE events SET status = ? WHERE id = ?",
                                status.name(),
                                event.getId());

                entityManager.clear();

                if (allowed) {
                        participantService.remove(
                                        host.getEmail(),
                                        event.getId(),
                                        guest.participantId());

                        entityManager.flush();

                        assertFalse(
                                        participantRepository.existsById(
                                                        guest.participantId()));
                } else {
                        var exception = assertThrows(
                                        ResponseStatusException.class,
                                        () -> participantService.remove(
                                                        host.getEmail(),
                                                        event.getId(),
                                                        guest.participantId()));

                        assertEquals(
                                        HttpStatus.CONFLICT,
                                        exception.getStatusCode());
                }
        }

        @Test
        void shouldRejectRemovalByAnotherHost() {
                User owner = createHost("Proprietário");
                User otherHost = createHost("Outro anfitrião");

                Event event = createTestEvent(
                                owner, "Amigo secreto", null, null, null);

                var guest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.remove(
                                                otherHost.getEmail(),
                                                event.getId(),
                                                guest.participantId()));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectRemovalFromAnotherEvent() {
                User host = createHost("Anfitrião");

                Event firstEvent = createTestEvent(
                                host, "Primeiro evento", null, null, null);

                Event secondEvent = createTestEvent(
                                host, "Segundo evento", null, null, null);

                var guest = participantService.join(
                                secondEvent.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> participantService.remove(
                                                host.getEmail(),
                                                firstEvent.getId(),
                                                guest.participantId()));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Autowired
        private WishService wishService;

        @Autowired
        private WishRepository wishRepository;

        @Test
        void shouldCreateWishesForHostAndGuestSeparately() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                Participant hostParticipant = participantRepository
                                .saveAndFlush(
                                                new Participant(event, host, "Anfitrião"));

                var guest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                var hostWish = wishService.createForHost(
                                host.getEmail(),
                                event.getId(),
                                new CreateWishRequest("  Fone de ouvido  ", null),
                                null);

                var guestWish = wishService.createForGuest(
                                event.getInviteCode(),
                                guest.accessToken(),
                                new CreateWishRequest("Livro", "Qualquer edição"),
                                null);

                entityManager.flush();
                entityManager.clear();

                var hostWishes = wishRepository
                                .findAllByParticipant_IdOrderByCreatedAtDescIdDesc(
                                                hostParticipant.getId());

                var guestWishes = wishRepository
                                .findAllByParticipant_IdOrderByCreatedAtDescIdDesc(
                                                guest.participantId());

                assertEquals(1, hostWishes.size());
                assertEquals(1, guestWishes.size());

                assertEquals(hostWish.id(), hostWishes.get(0).getId());
                assertEquals(guestWish.id(), guestWishes.get(0).getId());

                assertEquals("Fone de ouvido", hostWish.name());
                assertNull(hostWish.description());
                assertFalse(hostWish.hasImage());
        }

        @ParameterizedTest
        @CsvSource({
                        "OPEN, true",
                        "REGISTRATION_CLOSED, true",
                        "DRAWN, true",
                        "CLOSED, false"
        })
        void shouldRespectEventStatusWhenCreatingWishes(
                        EventStatus status,
                        boolean allowed) {

                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var guest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                entityManager.flush();

                jdbcTemplate.update(
                                "UPDATE events SET status = ? WHERE id = ?",
                                status.name(),
                                event.getId());

                entityManager.clear();

                var request = new CreateWishRequest("Livro", null);

                if (allowed) {
                        var wish = wishService.createForGuest(
                                        event.getInviteCode(),
                                        guest.accessToken(),
                                        request,
                                        null);

                        assertNotNull(wish.id());
                } else {
                        var exception = assertThrows(
                                        ResponseStatusException.class,
                                        () -> wishService.createForGuest(
                                                        event.getInviteCode(),
                                                        guest.accessToken(),
                                                        request,
                                                        null));

                        assertEquals(
                                        HttpStatus.CONFLICT,
                                        exception.getStatusCode());
                }
        }

        @Test
        void shouldRejectWishCreationWithTokenFromAnotherEvent() {
                User host = createHost("Anfitrião");

                Event firstEvent = createTestEvent(
                                host, "Primeiro evento", null, null, null);

                Event secondEvent = createTestEvent(
                                host, "Segundo evento", null, null, null);

                var guest = participantService.join(
                                firstEvent.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> wishService.createForGuest(
                                                secondEvent.getInviteCode(),
                                                guest.accessToken(),
                                                new CreateWishRequest("Livro", null),
                                                null));

                assertEquals(
                                HttpStatus.UNAUTHORIZED,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectWishCreationByAnotherHost() {
                User owner = createHost("Proprietário");
                User otherHost = createHost("Outro anfitrião");

                Event event = createTestEvent(
                                owner, "Amigo secreto", null, null, null);

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> wishService.createForHost(
                                                otherHost.getEmail(),
                                                event.getId(),
                                                new CreateWishRequest("Livro", null),
                                                null));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectBlankWishName() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                participantRepository.saveAndFlush(
                                new Participant(event, host, "Anfitrião"));

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> wishService.createForHost(
                                                host.getEmail(),
                                                event.getId(),
                                                new CreateWishRequest("   ", null),
                                                null));

                assertEquals(
                                HttpStatus.BAD_REQUEST,
                                exception.getStatusCode());
        }

        @Test
        void shouldDeleteWishesWhenParticipantIsRemoved() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var guest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                var wish = wishService.createForGuest(
                                event.getInviteCode(),
                                guest.accessToken(),
                                new CreateWishRequest("Livro", null),
                                null);

                participantService.remove(
                                host.getEmail(),
                                event.getId(),
                                guest.participantId());

                entityManager.flush();
                entityManager.clear();

                assertFalse(wishRepository.existsById(wish.id()));

                var newGuest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                assertTrue(
                                wishRepository
                                                .findAllByParticipant_IdOrderByCreatedAtDescIdDesc(
                                                                newGuest.participantId())
                                                .isEmpty());
        }

        @Test
        void shouldReturnEmptyWishList() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                participantRepository.saveAndFlush(
                                new Participant(event, host, "Anfitrião"));

                var guest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                assertTrue(wishService.listForHost(
                                host.getEmail(),
                                event.getId()).isEmpty());

                assertTrue(wishService.listForGuest(
                                event.getInviteCode(),
                                guest.accessToken()).isEmpty());
        }

        @Test
        void shouldListOnlyOwnWishes() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                participantRepository.saveAndFlush(
                                new Participant(event, host, "Anfitrião"));

                var firstGuest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                var secondGuest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Maria"));

                var hostWish = wishService.createForHost(
                                host.getEmail(),
                                event.getId(),
                                new CreateWishRequest("Fone de ouvido", null),
                                null);

                var firstWish = wishService.createForGuest(
                                event.getInviteCode(),
                                firstGuest.accessToken(),
                                new CreateWishRequest("Livro", null),
                                null);

                var secondWish = wishService.createForGuest(
                                event.getInviteCode(),
                                secondGuest.accessToken(),
                                new CreateWishRequest("Chocolate", null),
                                null);

                entityManager.flush();
                entityManager.clear();

                var hostWishes = wishService.listForHost(
                                host.getEmail(),
                                event.getId());

                var firstWishes = wishService.listForGuest(
                                event.getInviteCode(),
                                firstGuest.accessToken());

                var secondWishes = wishService.listForGuest(
                                event.getInviteCode(),
                                secondGuest.accessToken());

                assertEquals(1, hostWishes.size());
                assertEquals(1, firstWishes.size());
                assertEquals(1, secondWishes.size());

                assertEquals(hostWish.id(), hostWishes.get(0).id());
                assertEquals(firstWish.id(), firstWishes.get(0).id());
                assertEquals(secondWish.id(), secondWishes.get(0).id());
        }

        @Test
        void shouldRejectWishListFromAnotherHost() {
                User owner = createHost("Proprietário");
                User otherHost = createHost("Outro anfitrião");

                Event event = createTestEvent(
                                owner, "Amigo secreto", null, null, null);

                participantRepository.saveAndFlush(
                                new Participant(event, owner, "Proprietário"));

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> wishService.listForHost(
                                                otherHost.getEmail(),
                                                event.getId()));

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectWishListWithTokenFromAnotherEvent() {
                User host = createHost("Anfitrião");

                Event firstEvent = createTestEvent(
                                host, "Primeiro evento", null, null, null);

                Event secondEvent = createTestEvent(
                                host, "Segundo evento", null, null, null);

                var guest = participantService.join(
                                firstEvent.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> wishService.listForGuest(
                                                secondEvent.getInviteCode(),
                                                guest.accessToken()));

                assertEquals(
                                HttpStatus.UNAUTHORIZED,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectWishListWithoutGuestToken() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> wishService.listForGuest(
                                                event.getInviteCode(),
                                                null));

                assertEquals(
                                HttpStatus.UNAUTHORIZED,
                                exception.getStatusCode());
        }

        @ParameterizedTest
        @CsvSource({
                        "OPEN, true",
                        "REGISTRATION_CLOSED, true",
                        "DRAWN, true",
                        "CLOSED, false"
        })
        void shouldRespectEventStatusWhenUpdatingWishes(
                        EventStatus status, boolean allowed) {

                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var guest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                var wish = wishService.createForGuest(
                                event.getInviteCode(),
                                guest.accessToken(),
                                new CreateWishRequest("Livro", null),
                                null);

                entityManager.flush();

                jdbcTemplate.update(
                                "UPDATE events SET status = ? WHERE id = ?",
                                status.name(),
                                event.getId());

                entityManager.clear();

                var request = new CreateWishRequest(
                                "  Teclado  ", "  Mecânico  ");

                if (allowed) {
                        var updated = wishService.updateForGuest(
                                        event.getInviteCode(),
                                        guest.accessToken(),
                                        wish.id(),
                                        request,
                                        ImageAction.KEEP,
                                        null);

                        assertEquals(wish.id(), updated.id());
                        assertEquals("Teclado", updated.name());
                        assertEquals("Mecânico", updated.description());

                        entityManager.flush();
                        entityManager.clear();

                        var wishes = wishService.listForGuest(
                                        event.getInviteCode(),
                                        guest.accessToken());

                        assertEquals(1, wishes.size());
                        assertEquals("Teclado", wishes.get(0).name());

                } else {
                        var exception = assertThrows(
                                        ResponseStatusException.class,
                                        () -> wishService.updateForGuest(
                                                        event.getInviteCode(),
                                                        guest.accessToken(),
                                                        wish.id(),
                                                        request,
                                                        ImageAction.KEEP,
                                                        null));

                        assertEquals(
                                        HttpStatus.CONFLICT,
                                        exception.getStatusCode());
                }
        }

        @Test
        void shouldUpdateHostWish() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                participantRepository.saveAndFlush(
                                new Participant(event, host, "Anfitrião"));

                var wish = wishService.createForHost(
                                host.getEmail(),
                                event.getId(),
                                new CreateWishRequest("Livro", "Descrição antiga"),
                                null);

                wishService.updateForHost(
                                host.getEmail(),
                                event.getId(),
                                wish.id(),
                                new CreateWishRequest("Teclado", null),
                                ImageAction.KEEP,
                                null);

                entityManager.flush();
                entityManager.clear();

                var updated = wishService.listForHost(
                                host.getEmail(), event.getId()).get(0);

                assertEquals(wish.id(), updated.id());
                assertEquals("Teclado", updated.name());
                assertNull(updated.description());
        }

        @ParameterizedTest
        @CsvSource({ "true", "false" })
        void shouldRejectUpdatingAnotherParticipantWish(
                        boolean asHost) {

                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                participantRepository.saveAndFlush(
                                new Participant(event, host, "Anfitrião"));

                var firstGuest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                var secondGuest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Maria"));

                var wish = wishService.createForGuest(
                                event.getInviteCode(),
                                firstGuest.accessToken(),
                                new CreateWishRequest("Livro", null),
                                null);

                var request = new CreateWishRequest("Teclado", null);

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> {
                                        if (asHost) {
                                                wishService.updateForHost(
                                                                host.getEmail(),
                                                                event.getId(),
                                                                wish.id(),
                                                                request,
                                                                ImageAction.KEEP,
                                                                null);
                                        } else {
                                                wishService.updateForGuest(
                                                                event.getInviteCode(),
                                                                secondGuest.accessToken(),
                                                                wish.id(),
                                                                request,
                                                                ImageAction.KEEP,
                                                                null);
                                        }
                                });

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectBlankNameWhenUpdatingWish() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                participantRepository.saveAndFlush(
                                new Participant(event, host, "Anfitrião"));

                var wish = wishService.createForHost(
                                host.getEmail(),
                                event.getId(),
                                new CreateWishRequest("Livro", null),
                                null);

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> wishService.updateForHost(
                                                host.getEmail(),
                                                event.getId(),
                                                wish.id(),
                                                new CreateWishRequest("   ", null),
                                                ImageAction.KEEP,
                                                null));

                assertEquals(
                                HttpStatus.BAD_REQUEST,
                                exception.getStatusCode());
        }

        @ParameterizedTest
        @CsvSource({
                        "OPEN, true, true",
                        "REGISTRATION_CLOSED, true, true",
                        "DRAWN, true, true",
                        "CLOSED, true, false",
                        "OPEN, false, true",
                        "REGISTRATION_CLOSED, false, true",
                        "DRAWN, false, true",
                        "CLOSED, false, false"
        })
        void shouldRespectEventStatusWhenDeletingWishes(
                        EventStatus status,
                        boolean asHost,
                        boolean allowed) {

                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                participantRepository.saveAndFlush(
                                new Participant(event, host, "Anfitrião"));

                var guest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                var request = new CreateWishRequest("Livro", null);

                var wish = asHost
                                ? wishService.createForHost(
                                                host.getEmail(), event.getId(), request, null)
                                : wishService.createForGuest(
                                                event.getInviteCode(), guest.accessToken(), request, null);

                entityManager.flush();

                jdbcTemplate.update(
                                "UPDATE events SET status = ? WHERE id = ?",
                                status.name(),
                                event.getId());

                entityManager.clear();

                Runnable deletion = () -> {
                        if (asHost) {
                                wishService.deleteForHost(
                                                host.getEmail(), event.getId(), wish.id());
                        } else {
                                wishService.deleteForGuest(
                                                event.getInviteCode(), guest.accessToken(), wish.id());
                        }
                };

                if (allowed) {
                        deletion.run();

                        entityManager.flush();
                        entityManager.clear();

                        assertFalse(wishRepository.existsById(wish.id()));

                        var wishes = asHost
                                        ? wishService.listForHost(
                                                        host.getEmail(), event.getId())
                                        : wishService.listForGuest(
                                                        event.getInviteCode(), guest.accessToken());

                        assertTrue(wishes.isEmpty());

                } else {
                        var exception = assertThrows(
                                        ResponseStatusException.class,
                                        deletion::run);

                        assertEquals(
                                        HttpStatus.CONFLICT,
                                        exception.getStatusCode());
                }
        }

        @ParameterizedTest
        @CsvSource({ "true", "false" })
        void shouldRejectDeletingAnotherParticipantWish(
                        boolean asHost) {

                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                participantRepository.saveAndFlush(
                                new Participant(event, host, "Anfitrião"));

                var firstGuest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Felipe"));

                var secondGuest = participantService.join(
                                event.getInviteCode(),
                                new JoinEventRequest("Maria"));

                var wish = wishService.createForGuest(
                                event.getInviteCode(),
                                firstGuest.accessToken(),
                                new CreateWishRequest("Livro", null),
                                null);

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> {
                                        if (asHost) {
                                                wishService.deleteForHost(
                                                                host.getEmail(),
                                                                event.getId(),
                                                                wish.id());
                                        } else {
                                                wishService.deleteForGuest(
                                                                event.getInviteCode(),
                                                                secondGuest.accessToken(),
                                                                wish.id());
                                        }
                                });

                assertEquals(
                                HttpStatus.NOT_FOUND,
                                exception.getStatusCode());
        }

        @Test
        void shouldRejectWishDeletionWithoutGuestToken() {
                User host = createHost("Anfitrião");

                Event event = createTestEvent(
                                host, "Amigo secreto", null, null, null);

                var exception = assertThrows(
                                ResponseStatusException.class,
                                () -> wishService.deleteForGuest(
                                                event.getInviteCode(),
                                                null,
                                                UUID.randomUUID()));

                assertEquals(
                                HttpStatus.UNAUTHORIZED,
                                exception.getStatusCode());
        }
}