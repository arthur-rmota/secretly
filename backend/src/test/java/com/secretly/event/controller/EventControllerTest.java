package com.secretly.event.controller;

import com.secretly.wish.controller.WishController;
import com.secretly.wish.service.WishService;
import com.secretly.wish.dto.CreateWishRequest;
import com.secretly.wish.dto.WishResponse;
import com.secretly.participant.dto.GuestSessionResponse;
import com.secretly.event.dto.EventInviteResponse;
import com.secretly.event.dto.PublicInviteResponse;
import com.secretly.event.enums.CoverAction;
import com.secretly.auth.controller.AuthController;
import com.secretly.auth.service.AuthService;
import com.secretly.event.dto.CreateEventRequest;
import com.secretly.event.dto.CreateEventResponse;
import com.secretly.event.enums.BudgetMode;
import com.secretly.event.enums.EventStatus;
import com.secretly.event.service.EventService;
import com.secretly.security.config.SecurityConfig;
import com.secretly.user.repository.UserRepository;
import com.secretly.common.storage.ImageStorageService;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import java.nio.charset.StandardCharsets;
import jakarta.servlet.http.Cookie;
import com.secretly.event.dto.EventSummaryResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.server.ResponseStatusException;
import com.secretly.participant.controller.ParticipantController;
import com.secretly.participant.service.ParticipantService;
import com.secretly.participant.dto.JoinEventRequest;
import com.secretly.participant.dto.JoinEventResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import com.secretly.wish.enums.ImageAction;
import org.springframework.http.HttpMethod;
import com.secretly.participant.dto.ParticipantSummaryResponse;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.secretly.participant.dto.UpdateParticipantNameRequest;

@WebMvcTest({
                EventController.class,
                AuthController.class,
                PublicInviteController.class,
                ParticipantController.class,
                WishController.class
})

@Import(SecurityConfig.class)
@WithMockUser(username = "testes@secretly.com", roles = "HOST")
class EventControllerTest {

        @Autowired
        private MockMvc mockMvc;

        @MockitoBean
        private EventService eventService;

        @MockitoBean
        private AuthService authService;

        @MockitoBean
        private UserRepository userRepository;

        private static final String EMAIL = "testes@secretly.com";

        private static final String VALID_REQUEST = """
                        {
                            "name": "Amigo Secreto",
                            "description": "Confraternização",
                            "budgetMode": "RANGE",
                            "budgetMin": 50.00,
                            "budgetMax": 100.00
                        }
                        """;

        private MockHttpServletRequestBuilder createWithCsrf()
                        throws Exception {

                Cookie csrfCookie = mockMvc.perform(get("/api/auth/csrf"))
                                .andExpect(status().isNoContent())
                                .andReturn()
                                .getResponse()
                                .getCookie("XSRF-TOKEN");

                assertNotNull(csrfCookie);

                return post("/api/events")
                                .cookie(csrfCookie)
                                .header("X-XSRF-TOKEN", csrfCookie.getValue())
                                .contentType(MediaType.APPLICATION_JSON);
        }

        @Test
        void shouldCreateEvent() throws Exception {
                UUID eventId = UUID.randomUUID();
                UUID participantId = UUID.randomUUID();

                when(eventService.create(
                                eq(EMAIL),
                                any(CreateEventRequest.class))).thenReturn(new CreateEventResponse(
                                                eventId,
                                                "Amigo Secreto",
                                                "Confraternização",
                                                null,
                                                BudgetMode.RANGE,
                                                new BigDecimal("50.00"),
                                                new BigDecimal("100.00"),
                                                EventStatus.OPEN,
                                                participantId,
                                                Instant.now()));

                mockMvc.perform(createWithCsrf()
                                .content(VALID_REQUEST))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.id")
                                                .value(eventId.toString()))
                                .andExpect(jsonPath("$.name")
                                                .value("Amigo Secreto"))
                                .andExpect(jsonPath("$.status")
                                                .value("OPEN"))
                                .andExpect(jsonPath("$.budgetMode")
                                                .value("RANGE"))
                                .andExpect(jsonPath("$.hostParticipantId")
                                                .value(participantId.toString()))
                                .andExpect(jsonPath("$.passwordHash")
                                                .doesNotExist());

                verify(eventService).create(
                                eq(EMAIL),
                                any(CreateEventRequest.class));
        }

        @Test
        @WithAnonymousUser
        void shouldRejectUnauthenticatedRequest() throws Exception {
                mockMvc.perform(createWithCsrf()
                                .content(VALID_REQUEST))
                                .andExpect(status().isUnauthorized());

                verifyNoInteractions(eventService);
        }

        @Test
        void shouldRejectRequestWithoutCsrf() throws Exception {
                mockMvc.perform(post("/api/events")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(VALID_REQUEST))
                                .andExpect(status().isForbidden());

                verifyNoInteractions(eventService);
        }

        @Test
        void shouldRejectBlankName() throws Exception {
                mockMvc.perform(createWithCsrf()
                                .content("""
                                                {
                                                    "name": " ",
                                                    "budgetMode": "NONE"
                                                }
                                                """))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.errors.name").exists());

                verifyNoInteractions(eventService);
        }

        @Test
        void shouldRejectMissingBudgetMode() throws Exception {
                mockMvc.perform(createWithCsrf()
                                .content("""
                                                {
                                                    "name": "Amigo Secreto"
                                                }
                                                """))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.errors.budgetMode").exists());

                verifyNoInteractions(eventService);
        }

        @Test
        void shouldRejectNegativeBudget() throws Exception {
                mockMvc.perform(createWithCsrf()
                                .content("""
                                                {
                                                    "name": "Amigo Secreto",
                                                    "budgetMode": "MINIMUM",
                                                    "budgetMin": -10.00
                                                }
                                                """))
                                .andExpect(status().isBadRequest());

                verifyNoInteractions(eventService);
        }

        @Test
        void shouldRejectInvalidBudgetPrecision() throws Exception {
                mockMvc.perform(createWithCsrf()
                                .content("""
                                                {
                                                    "name": "Amigo Secreto",
                                                    "budgetMode": "MINIMUM",
                                                    "budgetMin": 10.123
                                                }
                                                """))
                                .andExpect(status().isBadRequest());

                verifyNoInteractions(eventService);
        }

        @Test
        void shouldReturnBadRequestWhenBusinessRuleFails()
                        throws Exception {

                when(eventService.create(
                                eq(EMAIL),
                                any(CreateEventRequest.class))).thenThrow(new ResponseStatusException(
                                                HttpStatus.BAD_REQUEST,
                                                "O valor máximo não pode ser inferior ao mínimo."));

                mockMvc.perform(createWithCsrf()
                                .content("""
                                                {
                                                    "name": "Amigo Secreto",
                                                    "budgetMode": "RANGE",
                                                    "budgetMin": 100.00,
                                                    "budgetMax": 50.00
                                                }
                                                """))
                                .andExpect(status().isBadRequest());
        }

        @Test
        void shouldCreateEventWithCover() throws Exception {
                UUID eventId = UUID.randomUUID();

                when(eventService.create(
                                eq(EMAIL),
                                any(CreateEventRequest.class),
                                any(MultipartFile.class))).thenReturn(new CreateEventResponse(
                                                eventId,
                                                "Amigo Secreto",
                                                "Confraternização",
                                                null,
                                                BudgetMode.RANGE,
                                                new BigDecimal("50.00"),
                                                new BigDecimal("100.00"),
                                                EventStatus.OPEN,
                                                UUID.randomUUID(),
                                                Instant.now()));

                Cookie csrfCookie = mockMvc.perform(get("/api/auth/csrf"))
                                .andExpect(status().isNoContent())
                                .andReturn()
                                .getResponse()
                                .getCookie("XSRF-TOKEN");

                assertNotNull(csrfCookie);

                MockMultipartFile eventPart = new MockMultipartFile(
                                "event",
                                "event.json",
                                "application/json",
                                VALID_REQUEST.getBytes(StandardCharsets.UTF_8));

                MockMultipartFile coverPart = new MockMultipartFile(
                                "cover",
                                "cover.png",
                                "image/png",
                                new byte[] { 1, 2, 3 });

                mockMvc.perform(multipart("/api/events")
                                .file(eventPart)
                                .file(coverPart)
                                .cookie(csrfCookie)
                                .header("X-XSRF-TOKEN", csrfCookie.getValue()))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.id")
                                                .value(eventId.toString()));

                verify(eventService).create(
                                eq(EMAIL),
                                any(CreateEventRequest.class),
                                any(MultipartFile.class));
        }

        @Test
        void shouldReturnEventCover() throws Exception {
                UUID eventId = UUID.randomUUID();

                byte[] image = { 1, 2, 3 };

                when(eventService.getCover(EMAIL, eventId))
                                .thenReturn(new ImageStorageService.StoredImage(
                                                image,
                                                "image/png"));

                mockMvc.perform(get("/api/events/{eventId}/cover", eventId))
                                .andExpect(status().isOk())
                                .andExpect(content().contentType("image/png"))
                                .andExpect(content().bytes(image));
        }

        @Test
        @WithAnonymousUser
        void shouldRejectUnauthenticatedCoverAccess() throws Exception {
                mockMvc.perform(get(
                                "/api/events/{eventId}/cover",
                                UUID.randomUUID()))
                                .andExpect(status().isUnauthorized());

                verifyNoInteractions(eventService);
        }

        @Test
        void shouldListAuthenticatedHostEvents() throws Exception {
                UUID eventId = UUID.randomUUID();

                var event = new EventSummaryResponse(
                                eventId,
                                "Amigo Secreto",
                                "Confraternização",
                                null,
                                "/api/events/" + eventId + "/cover",
                                BudgetMode.RANGE,
                                new BigDecimal("50.00"),
                                new BigDecimal("100.00"),
                                EventStatus.OPEN,
                                Instant.now());

                when(eventService.listMyEvents(EMAIL))
                                .thenReturn(List.of(event));

                mockMvc.perform(get("/api/events"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.length()").value(1))
                                .andExpect(jsonPath("$[0].id")
                                                .value(eventId.toString()))
                                .andExpect(jsonPath("$[0].name")
                                                .value("Amigo Secreto"))
                                .andExpect(jsonPath("$[0].status")
                                                .value("OPEN"))
                                .andExpect(jsonPath("$[0].budgetMode")
                                                .value("RANGE"))
                                .andExpect(jsonPath("$[0].coverImageKey")
                                                .doesNotExist())
                                .andExpect(jsonPath("$[0].passwordHash")
                                                .doesNotExist())
                                .andExpect(jsonPath("$[0].host")
                                                .doesNotExist());

                verify(eventService).listMyEvents(EMAIL);
        }

        @Test
        void shouldReturnEmptyEventList() throws Exception {
                when(eventService.listMyEvents(EMAIL))
                                .thenReturn(List.of());

                mockMvc.perform(get("/api/events"))
                                .andExpect(status().isOk())
                                .andExpect(content().json("[]"));

                verify(eventService).listMyEvents(EMAIL);
        }

        @Test
        @WithAnonymousUser
        void shouldRejectUnauthenticatedEventListing()
                        throws Exception {

                mockMvc.perform(get("/api/events"))
                                .andExpect(status().isUnauthorized());

                verifyNoInteractions(eventService);
        }

        @Test
        void shouldIgnoreHostEmailProvidedByClient()
                        throws Exception {

                when(eventService.listMyEvents(EMAIL))
                                .thenReturn(List.of());

                mockMvc.perform(
                                get("/api/events")
                                                .param("hostEmail", "outro@example.com"))
                                .andExpect(status().isOk())
                                .andExpect(content().json("[]"));

                verify(eventService).listMyEvents(EMAIL);

                verify(eventService, never())
                                .listMyEvents("outro@example.com");
        }

        @Test
        void shouldReturnEventDetails() throws Exception {
                UUID eventId = UUID.randomUUID();

                var event = new EventSummaryResponse(
                                eventId,
                                "Amigo Secreto",
                                "Confraternização",
                                null,
                                null,
                                BudgetMode.NONE,
                                null,
                                null,
                                EventStatus.OPEN,
                                Instant.now());

                when(eventService.getDetails(EMAIL, eventId))
                                .thenReturn(event);

                mockMvc.perform(get("/api/events/{eventId}", eventId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(eventId.toString()))
                                .andExpect(jsonPath("$.name").value("Amigo Secreto"))
                                .andExpect(jsonPath("$.description").value("Confraternização"))
                                .andExpect(jsonPath("$.coverImageKey").doesNotExist())
                                .andExpect(jsonPath("$.host").doesNotExist());

                verify(eventService).getDetails(EMAIL, eventId);
        }

        @Test
        @WithAnonymousUser
        void shouldRejectUnauthenticatedEventDetails() throws Exception {
                mockMvc.perform(
                                get("/api/events/{eventId}", UUID.randomUUID()))
                                .andExpect(status().isUnauthorized());

                verifyNoInteractions(eventService);
        }

        @Test
        void shouldReturnNotFoundForInaccessibleEvent() throws Exception {
                UUID eventId = UUID.randomUUID();

                when(eventService.getDetails(EMAIL, eventId))
                                .thenThrow(new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Evento não encontrado."));

                mockMvc.perform(get("/api/events/{eventId}", eventId))
                                .andExpect(status().isNotFound());
        }

        @Test
        void shouldUpdateEvent() throws Exception {
                UUID eventId = UUID.randomUUID();

                var response = new EventSummaryResponse(
                                eventId,
                                "Evento atualizado",
                                null,
                                null,
                                null,
                                BudgetMode.NONE,
                                null,
                                null,
                                EventStatus.OPEN,
                                Instant.now());

                when(eventService.update(
                                eq(EMAIL),
                                eq(eventId),
                                any(CreateEventRequest.class))).thenReturn(response);

                Cookie csrfCookie = mockMvc.perform(get("/api/auth/csrf"))
                                .andExpect(status().isNoContent())
                                .andReturn()
                                .getResponse()
                                .getCookie("XSRF-TOKEN");

                assertNotNull(csrfCookie);

                mockMvc.perform(
                                put("/api/events/{eventId}", eventId)
                                                .cookie(csrfCookie)
                                                .header("X-XSRF-TOKEN", csrfCookie.getValue())
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("""
                                                                {
                                                                    "name": "Evento atualizado",
                                                                    "budgetMode": "NONE"
                                                                }
                                                                """))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.name").value("Evento atualizado"));
        }

        @Test
        void shouldRejectUpdateWithoutCsrf() throws Exception {
                mockMvc.perform(
                                put("/api/events/{eventId}", UUID.randomUUID())
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(VALID_REQUEST))
                                .andExpect(status().isForbidden());

                verifyNoInteractions(eventService);
        }

        @Test
        void shouldUpdateEventWithCover() throws Exception {
                UUID eventId = UUID.randomUUID();

                var response = new EventSummaryResponse(
                                eventId,
                                "Amigo Secreto",
                                null,
                                null,
                                "/api/events/" + eventId + "/cover",
                                BudgetMode.RANGE,
                                new BigDecimal("50.00"),
                                new BigDecimal("100.00"),
                                EventStatus.OPEN,
                                Instant.now());

                when(eventService.update(
                                eq(EMAIL),
                                eq(eventId),
                                any(CreateEventRequest.class),
                                eq(CoverAction.REPLACE),
                                any(MultipartFile.class))).thenReturn(response);

                Cookie csrfCookie = mockMvc.perform(get("/api/auth/csrf"))
                                .andExpect(status().isNoContent())
                                .andReturn()
                                .getResponse()
                                .getCookie("XSRF-TOKEN");

                assertNotNull(csrfCookie);

                var eventPart = new MockMultipartFile(
                                "event",
                                "event.json",
                                "application/json",
                                VALID_REQUEST.getBytes(StandardCharsets.UTF_8));

                var coverPart = new MockMultipartFile(
                                "cover",
                                "cover.png",
                                "image/png",
                                new byte[] { 1, 2, 3 });

                mockMvc.perform(
                                multipart("/api/events/{eventId}", eventId)
                                                .file(eventPart)
                                                .file(coverPart)
                                                .param("coverAction", "REPLACE")
                                                .cookie(csrfCookie)
                                                .header("X-XSRF-TOKEN", csrfCookie.getValue())
                                                .with(request -> {
                                                        request.setMethod("PUT");
                                                        return request;
                                                }))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.coverUrl").value(
                                                "/api/events/" + eventId + "/cover"));

                verify(eventService).update(
                                eq(EMAIL),
                                eq(eventId),
                                any(CreateEventRequest.class),
                                eq(CoverAction.REPLACE),
                                any(MultipartFile.class));
        }

        @Test
        void shouldCloseEvent() throws Exception {
                UUID eventId = UUID.randomUUID();

                var response = new EventSummaryResponse(
                                eventId,
                                "Amigo secreto",
                                null,
                                null,
                                null,
                                BudgetMode.NONE,
                                null,
                                null,
                                EventStatus.CLOSED,
                                Instant.now());

                when(eventService.close(EMAIL, eventId))
                                .thenReturn(response);

                Cookie csrfCookie = mockMvc.perform(get("/api/auth/csrf"))
                                .andExpect(status().isNoContent())
                                .andReturn()
                                .getResponse()
                                .getCookie("XSRF-TOKEN");

                assertNotNull(csrfCookie);

                mockMvc.perform(
                                post("/api/events/{eventId}/close", eventId)
                                                .cookie(csrfCookie)
                                                .header("X-XSRF-TOKEN", csrfCookie.getValue()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.status").value("CLOSED"));

                verify(eventService).close(EMAIL, eventId);
        }

        @Test
        void shouldRejectClosingEventWithoutCsrf() throws Exception {
                mockMvc.perform(
                                post("/api/events/{eventId}/close", UUID.randomUUID()))
                                .andExpect(status().isForbidden());

                verifyNoInteractions(eventService);
        }

        @Test
        void shouldReturnHostInvite() throws Exception {
                UUID eventId = UUID.randomUUID();
                UUID inviteCode = UUID.randomUUID();

                when(eventService.getInvite(EMAIL, eventId))
                                .thenReturn(new EventInviteResponse(
                                                inviteCode, true));

                mockMvc.perform(
                                get("/api/events/{eventId}/invite", eventId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.inviteCode")
                                                .value(inviteCode.toString()))
                                .andExpect(jsonPath("$.acceptingParticipants")
                                                .value(true));
        }

        @Test
        @WithAnonymousUser
        void shouldRejectAnonymousHostInviteAccess() throws Exception {
                mockMvc.perform(
                                get("/api/events/{eventId}/invite",
                                                UUID.randomUUID()))
                                .andExpect(status().isUnauthorized());

                verifyNoInteractions(eventService);
        }

        @Test
        @WithAnonymousUser
        void shouldAllowPublicInviteAccess() throws Exception {
                UUID inviteCode = UUID.randomUUID();

                when(eventService.getPublicInvite(inviteCode))
                                .thenReturn(new PublicInviteResponse(
                                                "Amigo secreto",
                                                "Confraternização",
                                                null,
                                                null,
                                                BudgetMode.NONE,
                                                null,
                                                null,
                                                true));

                mockMvc.perform(
                                get("/api/invites/{inviteCode}", inviteCode))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.name")
                                                .value("Amigo secreto"))
                                .andExpect(jsonPath("$.acceptingParticipants")
                                                .value(true))
                                .andExpect(jsonPath("$.id").doesNotExist())
                                .andExpect(jsonPath("$.host").doesNotExist())
                                .andExpect(jsonPath("$.participants").doesNotExist())
                                .andExpect(jsonPath("$.results").doesNotExist());
        }

        @Test
        @WithAnonymousUser
        void shouldAllowPublicInviteCoverAccess() throws Exception {
                UUID inviteCode = UUID.randomUUID();

                byte[] image = { 1, 2, 3 };

                when(eventService.getPublicInviteCover(inviteCode))
                                .thenReturn(new ImageStorageService.StoredImage(
                                                image, "image/png"));

                mockMvc.perform(
                                get("/api/invites/{inviteCode}/cover", inviteCode))
                                .andExpect(status().isOk())
                                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                                .andExpect(content().bytes(image));
        }

        @MockitoBean
        private ParticipantService participantService;

        private MockHttpServletRequestBuilder joinWithCsrf(
                        UUID inviteCode) throws Exception {

                Cookie csrfCookie = mockMvc
                                .perform(get("/api/auth/csrf"))
                                .andExpect(status().isNoContent())
                                .andReturn()
                                .getResponse()
                                .getCookie("XSRF-TOKEN");

                assertNotNull(csrfCookie);

                return post("/api/invites/{inviteCode}/join", inviteCode)
                                .cookie(csrfCookie)
                                .header("X-XSRF-TOKEN", csrfCookie.getValue())
                                .contentType(MediaType.APPLICATION_JSON);
        }

        @Test
        @WithAnonymousUser
        void shouldAllowAnonymousGuestToJoin() throws Exception {
                UUID inviteCode = UUID.randomUUID();
                UUID participantId = UUID.randomUUID();

                when(participantService.join(
                                eq(inviteCode),
                                any(JoinEventRequest.class)))
                                .thenReturn(new JoinEventResponse(
                                                participantId,
                                                "Arthur",
                                                "Amigo secreto",
                                                "test-access-token"));

                mockMvc.perform(
                                joinWithCsrf(inviteCode)
                                                .content("""
                                                                {"name":"Arthur"}
                                                                """))
                                .andExpect(status().isCreated())
                                .andExpect(cookie().exists("SECRETLY_GUEST"))
                                .andExpect(cookie().httpOnly("SECRETLY_GUEST", true))
                                .andExpect(cookie().path(
                                                "SECRETLY_GUEST",
                                                "/api/guest/" + inviteCode))
                                .andExpect(cookie().maxAge(
                                                "SECRETLY_GUEST",
                                                90 * 24 * 60 * 60))
                                .andExpect(header().string(
                                                "Cache-Control", "no-store"))
                                .andExpect(jsonPath("$.participantId")
                                                .value(participantId.toString()))
                                .andExpect(jsonPath("$.name").value("Arthur"))
                                .andExpect(jsonPath("$.accessToken")
                                                .value("test-access-token"))
                                .andExpect(jsonPath("$.accessTokenHash")
                                                .doesNotExist());
        }

        @Test
        @WithAnonymousUser
        void shouldRejectJoiningWithoutCsrf() throws Exception {
                mockMvc.perform(
                                post("/api/invites/{inviteCode}/join",
                                                UUID.randomUUID())
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("""
                                                                {"name":"Arthur"}
                                                                """))
                                .andExpect(status().isForbidden());

                verifyNoInteractions(participantService);
        }

        @Test
        @WithAnonymousUser
        void shouldRejectJoiningWithBlankName() throws Exception {
                mockMvc.perform(
                                joinWithCsrf(UUID.randomUUID())
                                                .content("""
                                                                {"name":"   "}
                                                                """))
                                .andExpect(status().isBadRequest());

                verifyNoInteractions(participantService);
        }

        @Test
        @WithAnonymousUser
        void shouldReturnAuthenticatedGuestSession() throws Exception {
                UUID inviteCode = UUID.randomUUID();
                UUID participantId = UUID.randomUUID();

                when(participantService.getGuestSession(
                                inviteCode, "test-token"))
                                .thenReturn(new GuestSessionResponse(
                                                participantId,
                                                "Arthur",
                                                inviteCode,
                                                "Amigo secreto",
                                                EventStatus.OPEN));

                mockMvc.perform(
                                get("/api/guest/{inviteCode}/me", inviteCode)
                                                .cookie(new Cookie(
                                                                "SECRETLY_GUEST",
                                                                "test-token")))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.participantId")
                                                .value(participantId.toString()))
                                .andExpect(jsonPath("$.name").value("Arthur"))
                                .andExpect(jsonPath("$.accessToken").doesNotExist())
                                .andExpect(jsonPath("$.accessTokenHash").doesNotExist())
                                .andExpect(header().string(
                                                "Cache-Control", "no-store"));
        }

        @Test
        @WithAnonymousUser
        void shouldRejectGuestSessionWithoutCookie() throws Exception {
                UUID inviteCode = UUID.randomUUID();

                when(participantService.getGuestSession(
                                inviteCode, null))
                                .thenThrow(new ResponseStatusException(
                                                HttpStatus.UNAUTHORIZED));

                mockMvc.perform(
                                get("/api/guest/{inviteCode}/me", inviteCode))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        @WithAnonymousUser
        void shouldNotGrantHostPermissionsToGuest() throws Exception {
                mockMvc.perform(
                                get("/api/events")
                                                .cookie(new Cookie(
                                                                "SECRETLY_GUEST",
                                                                "test-token")))
                                .andExpect(status().isUnauthorized());

                verifyNoInteractions(eventService);
        }

        private MockHttpServletRequestBuilder recoverWithCsrf()
                        throws Exception {

                Cookie csrfCookie = mockMvc
                                .perform(get("/api/auth/csrf"))
                                .andExpect(status().isNoContent())
                                .andReturn()
                                .getResponse()
                                .getCookie("XSRF-TOKEN");

                assertNotNull(csrfCookie);

                return post("/api/guest/recover")
                                .cookie(csrfCookie)
                                .header("X-XSRF-TOKEN", csrfCookie.getValue())
                                .contentType(MediaType.APPLICATION_JSON);
        }

        @Test
        @WithAnonymousUser
        void shouldRecoverGuestAndRestoreCookie() throws Exception {
                UUID inviteCode = UUID.randomUUID();
                UUID participantId = UUID.randomUUID();

                String token = "a".repeat(43);

                when(participantService.recoverAccess(token))
                                .thenReturn(new GuestSessionResponse(
                                                participantId,
                                                "Arthur",
                                                inviteCode,
                                                "Amigo secreto",
                                                EventStatus.OPEN));

                mockMvc.perform(
                                recoverWithCsrf()
                                                .content("""
                                                                {"accessToken":"%s"}
                                                                """.formatted(token)))
                                .andExpect(status().isOk())
                                .andExpect(cookie().value("SECRETLY_GUEST", token))
                                .andExpect(cookie().httpOnly("SECRETLY_GUEST", true))
                                .andExpect(cookie().path(
                                                "SECRETLY_GUEST",
                                                "/api/guest/" + inviteCode))
                                .andExpect(cookie().maxAge(
                                                "SECRETLY_GUEST",
                                                90 * 24 * 60 * 60))
                                .andExpect(header().string(
                                                "Cache-Control", "no-store"))
                                .andExpect(jsonPath("$.participantId")
                                                .value(participantId.toString()))
                                .andExpect(jsonPath("$.inviteCode")
                                                .value(inviteCode.toString()))
                                .andExpect(jsonPath("$.accessToken").doesNotExist())
                                .andExpect(jsonPath("$.accessTokenHash").doesNotExist());
        }

        @Test
        @WithAnonymousUser
        void shouldRejectRecoveryWithInvalidTokenFormat()
                        throws Exception {

                mockMvc.perform(
                                recoverWithCsrf()
                                                .content("""
                                                                {"accessToken":"invalid-token"}
                                                                """))
                                .andExpect(status().isBadRequest())
                                .andExpect(cookie().doesNotExist("SECRETLY_GUEST"));

                verifyNoInteractions(participantService);
        }

        @Test
        @WithAnonymousUser
        void shouldRejectRecoveryWithUnknownToken()
                        throws Exception {

                String token = "a".repeat(43);

                when(participantService.recoverAccess(token))
                                .thenThrow(new ResponseStatusException(
                                                HttpStatus.UNAUTHORIZED));

                mockMvc.perform(
                                recoverWithCsrf()
                                                .content("""
                                                                {"accessToken":"%s"}
                                                                """.formatted(token)))
                                .andExpect(status().isUnauthorized())
                                .andExpect(cookie().doesNotExist("SECRETLY_GUEST"));
        }

        @Test
        @WithAnonymousUser
        void shouldRejectRecoveryWithoutCsrf() throws Exception {

                mockMvc.perform(
                                post("/api/guest/recover")
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("""
                                                                {"accessToken":"%s"}
                                                                """.formatted("a".repeat(43))))
                                .andExpect(status().isForbidden());

                verifyNoInteractions(participantService);
        }

        @Test
        void shouldListParticipantsForAuthenticatedHost()
                        throws Exception {

                UUID eventId = UUID.randomUUID();

                when(participantService.listByEvent(EMAIL, eventId))
                                .thenReturn(List.of(
                                                new ParticipantSummaryResponse(
                                                                UUID.randomUUID(),
                                                                "Anfitrião",
                                                                true),
                                                new ParticipantSummaryResponse(
                                                                UUID.randomUUID(),
                                                                "Arthur",
                                                                false)));

                mockMvc.perform(
                                get("/api/events/{eventId}/participants", eventId))
                                .andExpect(status().isOk())
                                .andExpect(header().string(
                                                "Cache-Control", "no-store"))
                                .andExpect(jsonPath("$.length()").value(2))
                                .andExpect(jsonPath("$[0].name").value("Anfitrião"))
                                .andExpect(jsonPath("$[0].host").value(true))
                                .andExpect(jsonPath("$[1].name").value("Arthur"))
                                .andExpect(jsonPath("$[1].host").value(false))
                                .andExpect(jsonPath("$[1].accessToken").doesNotExist())
                                .andExpect(jsonPath("$[1].accessTokenHash").doesNotExist())
                                .andExpect(jsonPath("$[1].user").doesNotExist())
                                .andExpect(jsonPath("$[1].email").doesNotExist())
                                .andExpect(jsonPath("$[1].wishes").doesNotExist())
                                .andExpect(jsonPath("$[1].results").doesNotExist());
        }

        @Test
        @WithAnonymousUser
        void shouldRejectAnonymousParticipantListing()
                        throws Exception {

                mockMvc.perform(
                                get("/api/events/{eventId}/participants",
                                                UUID.randomUUID()))
                                .andExpect(status().isUnauthorized());

                verifyNoInteractions(participantService);
        }

        @Test
        @WithAnonymousUser
        void shouldRejectGuestParticipantListing()
                        throws Exception {

                mockMvc.perform(
                                get("/api/events/{eventId}/participants",
                                                UUID.randomUUID())
                                                .cookie(new Cookie(
                                                                "SECRETLY_GUEST",
                                                                "a".repeat(43))))
                                .andExpect(status().isUnauthorized());

                verifyNoInteractions(participantService);
        }

        @Test
        void shouldRejectListingFromInaccessibleEvent()
                        throws Exception {

                UUID eventId = UUID.randomUUID();

                when(participantService.listByEvent(EMAIL, eventId))
                                .thenThrow(new ResponseStatusException(
                                                HttpStatus.NOT_FOUND));

                mockMvc.perform(
                                get("/api/events/{eventId}/participants", eventId))
                                .andExpect(status().isNotFound());
        }

        private MockHttpServletRequestBuilder renameWithCsrf(
                        UUID eventId,
                        UUID participantId) throws Exception {

                Cookie csrfCookie = mockMvc
                                .perform(get("/api/auth/csrf"))
                                .andReturn()
                                .getResponse()
                                .getCookie("XSRF-TOKEN");

                assertNotNull(csrfCookie);

                return patch(
                                "/api/events/{eventId}/participants/{participantId}/name",
                                eventId,
                                participantId)
                                .cookie(csrfCookie)
                                .header("X-XSRF-TOKEN", csrfCookie.getValue())
                                .contentType(MediaType.APPLICATION_JSON);
        }

        @Test
        void shouldRenameParticipant() throws Exception {
                UUID eventId = UUID.randomUUID();
                UUID participantId = UUID.randomUUID();

                when(participantService.updateName(
                                eq(EMAIL),
                                eq(eventId),
                                eq(participantId),
                                any(UpdateParticipantNameRequest.class)))
                                .thenReturn(new ParticipantSummaryResponse(
                                                participantId, "Felipe", false));

                mockMvc.perform(
                                renameWithCsrf(eventId, participantId)
                                                .content("""
                                                                {"name":"Felipe"}
                                                                """))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(participantId.toString()))
                                .andExpect(jsonPath("$.name").value("Felipe"))
                                .andExpect(jsonPath("$.host").value(false))
                                .andExpect(jsonPath("$.accessToken").doesNotExist())
                                .andExpect(jsonPath("$.accessTokenHash").doesNotExist());
        }

        @Test
        void shouldRejectBlankParticipantName() throws Exception {
                mockMvc.perform(
                                renameWithCsrf(UUID.randomUUID(), UUID.randomUUID())
                                                .content("""
                                                                {"name":"   "}
                                                                """))
                                .andExpect(status().isBadRequest());

                verifyNoInteractions(participantService);
        }

        @Test
        void shouldRejectParticipantRenameWithoutCsrf() throws Exception {
                mockMvc.perform(
                                patch(
                                                "/api/events/{eventId}/participants/{participantId}/name",
                                                UUID.randomUUID(),
                                                UUID.randomUUID())
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("""
                                                                {"name":"Felipe"}
                                                                """))
                                .andExpect(status().isForbidden());

                verifyNoInteractions(participantService);
        }

        @Test
        @WithAnonymousUser
        void shouldRejectAnonymousParticipantRename() throws Exception {
                mockMvc.perform(
                                renameWithCsrf(UUID.randomUUID(), UUID.randomUUID())
                                                .content("""
                                                                {"name":"Felipe"}
                                                                """))
                                .andExpect(status().isUnauthorized());

                verifyNoInteractions(participantService);
        }

        private MockHttpServletRequestBuilder removeWithCsrf(
                        UUID eventId,
                        UUID participantId) throws Exception {

                Cookie csrfCookie = mockMvc
                                .perform(get("/api/auth/csrf"))
                                .andReturn()
                                .getResponse()
                                .getCookie("XSRF-TOKEN");

                assertNotNull(csrfCookie);

                return delete(
                                "/api/events/{eventId}/participants/{participantId}",
                                eventId,
                                participantId)
                                .cookie(csrfCookie)
                                .header("X-XSRF-TOKEN", csrfCookie.getValue());
        }

        @Test
        void shouldRemoveParticipant() throws Exception {
                UUID eventId = UUID.randomUUID();
                UUID participantId = UUID.randomUUID();

                mockMvc.perform(
                                removeWithCsrf(eventId, participantId))
                                .andExpect(status().isNoContent())
                                .andExpect(content().string(""));

                verify(participantService).remove(
                                EMAIL,
                                eventId,
                                participantId);
        }

        @Test
        void shouldRejectRemovalWithoutCsrf() throws Exception {
                mockMvc.perform(
                                delete(
                                                "/api/events/{eventId}/participants/{participantId}",
                                                UUID.randomUUID(),
                                                UUID.randomUUID()))
                                .andExpect(status().isForbidden());

                verifyNoInteractions(participantService);
        }

        @Test
        @WithAnonymousUser
        void shouldRejectAnonymousRemoval() throws Exception {
                mockMvc.perform(
                                removeWithCsrf(
                                                UUID.randomUUID(),
                                                UUID.randomUUID()))
                                .andExpect(status().isUnauthorized());

                verifyNoInteractions(participantService);
        }

        @Test
        void shouldRejectRemovalWhenEventStatusConflicts()
                        throws Exception {

                UUID eventId = UUID.randomUUID();
                UUID participantId = UUID.randomUUID();

                doThrow(new ResponseStatusException(HttpStatus.CONFLICT))
                                .when(participantService)
                                .remove(EMAIL, eventId, participantId);

                mockMvc.perform(
                                removeWithCsrf(eventId, participantId))
                                .andExpect(status().isConflict());
        }

        @MockitoBean
        private WishService wishService;

        private Cookie wishCsrfCookie() throws Exception {
                Cookie cookie = mockMvc
                                .perform(get("/api/auth/csrf"))
                                .andReturn()
                                .getResponse()
                                .getCookie("XSRF-TOKEN");

                assertNotNull(cookie);

                return cookie;
        }

        private MockMultipartFile wishPart() {
                return new MockMultipartFile(
                                "wish",
                                "",
                                "application/json",
                                """
                                                {"name":"Livro","description":null}
                                                """.getBytes(StandardCharsets.UTF_8));
        }

        @Test
        void shouldCreateHostWish() throws Exception {
                UUID eventId = UUID.randomUUID();
                Cookie csrf = wishCsrfCookie();

                when(wishService.createForHost(
                                eq(EMAIL),
                                eq(eventId),
                                any(CreateWishRequest.class),
                                isNull()))
                                .thenReturn(new WishResponse(
                                                UUID.randomUUID(),
                                                "Livro",
                                                null,
                                                false,
                                                Instant.now(),
                                                Instant.now()));

                mockMvc.perform(
                                multipart("/api/events/{eventId}/wishes", eventId)
                                                .file(wishPart())
                                                .cookie(csrf)
                                                .header("X-XSRF-TOKEN", csrf.getValue()))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.name").value("Livro"))
                                .andExpect(jsonPath("$.imageKey").doesNotExist())
                                .andExpect(header().string("Cache-Control", "no-store"));
        }

        @Test
        @WithAnonymousUser
        void shouldCreateGuestWish() throws Exception {
                UUID inviteCode = UUID.randomUUID();
                String token = "a".repeat(43);

                Cookie csrf = wishCsrfCookie();

                when(wishService.createForGuest(
                                eq(inviteCode),
                                eq(token),
                                any(CreateWishRequest.class),
                                isNull()))
                                .thenReturn(new WishResponse(
                                                UUID.randomUUID(),
                                                "Livro",
                                                null,
                                                false,
                                                Instant.now(),
                                                Instant.now()));

                mockMvc.perform(
                                multipart("/api/guest/{inviteCode}/wishes", inviteCode)
                                                .file(wishPart())
                                                .cookie(csrf)
                                                .cookie(new Cookie("SECRETLY_GUEST", token))
                                                .header("X-XSRF-TOKEN", csrf.getValue()))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.name").value("Livro"))
                                .andExpect(jsonPath("$.accessToken").doesNotExist());
        }

        @Test
        void shouldRejectWishCreationWithoutCsrf() throws Exception {
                mockMvc.perform(
                                multipart("/api/events/{eventId}/wishes",
                                                UUID.randomUUID())
                                                .file(wishPart()))
                                .andExpect(status().isForbidden());

                verifyNoInteractions(wishService);
        }

        @Test
        void shouldListHostWishes() throws Exception {
                UUID eventId = UUID.randomUUID();
                UUID wishId = UUID.randomUUID();

                when(wishService.listForHost(EMAIL, eventId))
                                .thenReturn(List.of(
                                                new WishResponse(
                                                                wishId,
                                                                "Livro",
                                                                "Qualquer edição",
                                                                true,
                                                                Instant.now(),
                                                                Instant.now())));

                mockMvc.perform(
                                get("/api/events/{eventId}/wishes", eventId))
                                .andExpect(status().isOk())
                                .andExpect(header().string(
                                                "Cache-Control", "no-store"))
                                .andExpect(jsonPath("$.length()").value(1))
                                .andExpect(jsonPath("$[0].id")
                                                .value(wishId.toString()))
                                .andExpect(jsonPath("$[0].name").value("Livro"))
                                .andExpect(jsonPath("$[0].hasImage").value(true))
                                .andExpect(jsonPath("$[0].imageKey").doesNotExist())
                                .andExpect(jsonPath("$[0].participant").doesNotExist());

                verify(wishService).listForHost(EMAIL, eventId);
        }

        @Test
        @WithAnonymousUser
        void shouldListGuestWishes() throws Exception {
                UUID inviteCode = UUID.randomUUID();
                String token = "a".repeat(43);

                when(wishService.listForGuest(inviteCode, token))
                                .thenReturn(List.of(
                                                new WishResponse(
                                                                UUID.randomUUID(),
                                                                "Chocolate",
                                                                null,
                                                                false,
                                                                Instant.now(),
                                                                Instant.now())));

                mockMvc.perform(
                                get("/api/guest/{inviteCode}/wishes", inviteCode)
                                                .cookie(new Cookie("SECRETLY_GUEST", token)))
                                .andExpect(status().isOk())
                                .andExpect(header().string(
                                                "Cache-Control", "no-store"))
                                .andExpect(jsonPath("$.length()").value(1))
                                .andExpect(jsonPath("$[0].name").value("Chocolate"))
                                .andExpect(jsonPath("$[0].accessToken").doesNotExist())
                                .andExpect(jsonPath("$[0].imageKey").doesNotExist());

                verify(wishService).listForGuest(inviteCode, token);
        }

        @Test
        void shouldReturnEmptyHostWishList() throws Exception {
                UUID eventId = UUID.randomUUID();

                when(wishService.listForHost(EMAIL, eventId))
                                .thenReturn(List.of());

                mockMvc.perform(
                                get("/api/events/{eventId}/wishes", eventId))
                                .andExpect(status().isOk())
                                .andExpect(content().json("[]"))
                                .andExpect(header().string(
                                                "Cache-Control", "no-store"));
        }

        @Test
        @WithAnonymousUser
        void shouldRejectAnonymousHostWishAccess() throws Exception {
                UUID eventId = UUID.randomUUID();
                UUID wishId = UUID.randomUUID();

                mockMvc.perform(
                                get("/api/events/{eventId}/wishes", eventId))
                                .andExpect(status().isUnauthorized());

                mockMvc.perform(
                                get("/api/events/{eventId}/wishes/{wishId}/image",
                                                eventId, wishId))
                                .andExpect(status().isUnauthorized());

                verifyNoInteractions(wishService);
        }

        @Test
        @WithAnonymousUser
        void shouldRejectGuestWishListWithoutCookie() throws Exception {
                UUID inviteCode = UUID.randomUUID();

                when(wishService.listForGuest(inviteCode, null))
                                .thenThrow(new ResponseStatusException(
                                                HttpStatus.UNAUTHORIZED));

                mockMvc.perform(
                                get("/api/guest/{inviteCode}/wishes", inviteCode))
                                .andExpect(status().isUnauthorized());

                verify(wishService).listForGuest(inviteCode, null);
        }

        @Test
        void shouldDownloadHostWishImage() throws Exception {
                UUID eventId = UUID.randomUUID();
                UUID wishId = UUID.randomUUID();

                byte[] image = { 1, 2, 3, 4 };

                when(wishService.getImageForHost(
                                EMAIL, eventId, wishId))
                                .thenReturn(new ImageStorageService.StoredImage(
                                                image, "image/png"));

                mockMvc.perform(
                                get("/api/events/{eventId}/wishes/{wishId}/image",
                                                eventId, wishId))
                                .andExpect(status().isOk())
                                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                                .andExpect(content().bytes(image))
                                .andExpect(header().string(
                                                "Cache-Control", "no-store"));

                verify(wishService).getImageForHost(
                                EMAIL, eventId, wishId);
        }

        @Test
        @WithAnonymousUser
        void shouldDownloadGuestWishImage() throws Exception {
                UUID inviteCode = UUID.randomUUID();
                UUID wishId = UUID.randomUUID();

                String token = "a".repeat(43);

                byte[] image = { 1, 2, 3, 4 };

                when(wishService.getImageForGuest(
                                inviteCode, token, wishId))
                                .thenReturn(new ImageStorageService.StoredImage(
                                                image, "image/png"));

                mockMvc.perform(
                                get("/api/guest/{inviteCode}/wishes/{wishId}/image",
                                                inviteCode, wishId)
                                                .cookie(new Cookie("SECRETLY_GUEST", token)))
                                .andExpect(status().isOk())
                                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                                .andExpect(content().bytes(image))
                                .andExpect(header().string(
                                                "Cache-Control", "no-store"));

                verify(wishService).getImageForGuest(
                                inviteCode, token, wishId);
        }

        @Test
        @WithAnonymousUser
        void shouldRejectInaccessibleGuestWishImage() throws Exception {
                UUID inviteCode = UUID.randomUUID();
                UUID wishId = UUID.randomUUID();

                String token = "a".repeat(43);

                when(wishService.getImageForGuest(
                                inviteCode, token, wishId))
                                .thenThrow(new ResponseStatusException(
                                                HttpStatus.NOT_FOUND));

                mockMvc.perform(
                                get("/api/guest/{inviteCode}/wishes/{wishId}/image",
                                                inviteCode, wishId)
                                                .cookie(new Cookie("SECRETLY_GUEST", token)))
                                .andExpect(status().isNotFound());
        }

        @Test
        @WithAnonymousUser
        void shouldRejectGuestWishImageWithoutCookie() throws Exception {
                UUID inviteCode = UUID.randomUUID();
                UUID wishId = UUID.randomUUID();

                when(wishService.getImageForGuest(
                                inviteCode, null, wishId))
                                .thenThrow(new ResponseStatusException(
                                                HttpStatus.UNAUTHORIZED));

                mockMvc.perform(
                                get("/api/guest/{inviteCode}/wishes/{wishId}/image",
                                                inviteCode, wishId))
                                .andExpect(status().isUnauthorized());

                verify(wishService).getImageForGuest(
                                inviteCode, null, wishId);
        }

        @Test
        void shouldUpdateHostWish() throws Exception {
                UUID eventId = UUID.randomUUID();
                UUID wishId = UUID.randomUUID();

                Cookie csrf = wishCsrfCookie();

                when(wishService.updateForHost(
                                eq(EMAIL),
                                eq(eventId),
                                eq(wishId),
                                any(CreateWishRequest.class),
                                eq(ImageAction.KEEP),
                                isNull()))
                                .thenReturn(new WishResponse(
                                                wishId,
                                                "Livro",
                                                null,
                                                false,
                                                Instant.now(),
                                                Instant.now()));

                mockMvc.perform(
                                multipart(
                                                HttpMethod.PUT,
                                                "/api/events/{eventId}/wishes/{wishId}",
                                                eventId, wishId)
                                                .file(wishPart())
                                                .param("imageAction", "KEEP")
                                                .cookie(csrf)
                                                .header("X-XSRF-TOKEN", csrf.getValue()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.name").value("Livro"))
                                .andExpect(header().string(
                                                "Cache-Control", "no-store"));
        }

        @Test
        @WithAnonymousUser
        void shouldUpdateGuestWish() throws Exception {
                UUID inviteCode = UUID.randomUUID();
                UUID wishId = UUID.randomUUID();

                String token = "a".repeat(43);
                Cookie csrf = wishCsrfCookie();

                when(wishService.updateForGuest(
                                eq(inviteCode),
                                eq(token),
                                eq(wishId),
                                any(CreateWishRequest.class),
                                eq(ImageAction.REMOVE),
                                isNull()))
                                .thenReturn(new WishResponse(
                                                wishId,
                                                "Livro",
                                                null,
                                                false,
                                                Instant.now(),
                                                Instant.now()));

                mockMvc.perform(
                                multipart(
                                                HttpMethod.PUT,
                                                "/api/guest/{inviteCode}/wishes/{wishId}",
                                                inviteCode, wishId)
                                                .file(wishPart())
                                                .param("imageAction", "REMOVE")
                                                .cookie(csrf, new Cookie(
                                                                "SECRETLY_GUEST", token))
                                                .header("X-XSRF-TOKEN", csrf.getValue()))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.hasImage").value(false));
        }

        @Test
        void shouldRejectWishUpdateWithoutCsrf() throws Exception {
                mockMvc.perform(
                                multipart(
                                                HttpMethod.PUT,
                                                "/api/events/{eventId}/wishes/{wishId}",
                                                UUID.randomUUID(),
                                                UUID.randomUUID())
                                                .file(wishPart())
                                                .param("imageAction", "KEEP"))
                                .andExpect(status().isForbidden());

                verifyNoInteractions(wishService);
        }

        @Test
        void shouldDeleteHostWish() throws Exception {
                UUID eventId = UUID.randomUUID();
                UUID wishId = UUID.randomUUID();

                Cookie csrf = wishCsrfCookie();

                mockMvc.perform(
                                delete("/api/events/{eventId}/wishes/{wishId}",
                                                eventId, wishId)
                                                .cookie(csrf)
                                                .header("X-XSRF-TOKEN", csrf.getValue()))
                                .andExpect(status().isNoContent())
                                .andExpect(content().string(""));

                verify(wishService).deleteForHost(
                                EMAIL, eventId, wishId);
        }

        @Test
        @WithAnonymousUser
        void shouldDeleteGuestWish() throws Exception {
                UUID inviteCode = UUID.randomUUID();
                UUID wishId = UUID.randomUUID();

                String token = "a".repeat(43);

                Cookie csrf = wishCsrfCookie();

                mockMvc.perform(
                                delete("/api/guest/{inviteCode}/wishes/{wishId}",
                                                inviteCode, wishId)
                                                .cookie(csrf, new Cookie("SECRETLY_GUEST", token))
                                                .header("X-XSRF-TOKEN", csrf.getValue()))
                                .andExpect(status().isNoContent());

                verify(wishService).deleteForGuest(
                                inviteCode, token, wishId);
        }

        @Test
        void shouldRejectWishDeletionWithoutCsrf() throws Exception {
                mockMvc.perform(
                                delete("/api/events/{eventId}/wishes/{wishId}",
                                                UUID.randomUUID(),
                                                UUID.randomUUID()))
                                .andExpect(status().isForbidden());

                verifyNoInteractions(wishService);
        }

        @Test
        @WithAnonymousUser
        void shouldRejectAnonymousHostWishDeletion() throws Exception {
                Cookie csrf = wishCsrfCookie();

                mockMvc.perform(
                                delete("/api/events/{eventId}/wishes/{wishId}",
                                                UUID.randomUUID(),
                                                UUID.randomUUID())
                                                .cookie(csrf)
                                                .header("X-XSRF-TOKEN", csrf.getValue()))
                                .andExpect(status().isUnauthorized());

                verifyNoInteractions(wishService);
        }
}