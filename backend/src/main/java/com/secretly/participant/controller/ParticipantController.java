package com.secretly.participant.controller;

import com.secretly.participant.dto.JoinEventRequest;
import com.secretly.participant.dto.JoinEventResponse;
import com.secretly.participant.dto.GuestSessionResponse;
import com.secretly.participant.dto.RecoverGuestAccessRequest;
import com.secretly.participant.service.ParticipantService;
import com.secretly.participant.dto.ParticipantSummaryResponse;
import java.security.Principal;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.secretly.participant.dto.UpdateParticipantNameRequest;
import java.time.Duration;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ParticipantController {

        private static final String GUEST_COOKIE = "SECRETLY_GUEST";

        private final ParticipantService participantService;

        @Value("${server.servlet.session.cookie.secure:false}")
        private boolean secureCookie;

        public ParticipantController(
                        ParticipantService participantService) {

                this.participantService = participantService;
        }

        private ResponseCookie createGuestCookie(
                        UUID inviteCode,
                        String accessToken) {

                return ResponseCookie
                                .from(GUEST_COOKIE, accessToken)
                                .httpOnly(true)
                                .secure(secureCookie)
                                .sameSite("Lax")
                                .path("/api/guest/" + inviteCode)
                                .maxAge(Duration.ofDays(90))
                                .build();
        }

        @PostMapping("/invites/{inviteCode}/join")
        public ResponseEntity<JoinEventResponse> join(
                        @PathVariable UUID inviteCode,
                        @Valid @RequestBody JoinEventRequest request) {

                JoinEventResponse result = participantService.join(inviteCode, request);

                ResponseCookie cookie = createGuestCookie(
                                inviteCode,
                                result.accessToken());

                return ResponseEntity
                                .status(HttpStatus.CREATED)
                                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                                .cacheControl(CacheControl.noStore())
                                .body(result);
        }

        @GetMapping("/guest/{inviteCode}/me")
        public ResponseEntity<GuestSessionResponse> getGuestSession(
                        @PathVariable UUID inviteCode,
                        @CookieValue(name = GUEST_COOKIE, required = false) String accessToken) {

                return ResponseEntity.ok()
                                .cacheControl(CacheControl.noStore())
                                .body(participantService.getGuestSession(
                                                inviteCode, accessToken));
        }

        @PostMapping("/guest/recover")
        public ResponseEntity<GuestSessionResponse> recoverAccess(
                        @Valid @RequestBody RecoverGuestAccessRequest request) {

                GuestSessionResponse session = participantService.recoverAccess(
                                request.accessToken());

                ResponseCookie cookie = createGuestCookie(
                                session.inviteCode(),
                                request.accessToken());

                return ResponseEntity.ok()
                                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                                .cacheControl(CacheControl.noStore())
                                .body(session);
        }

        @GetMapping("/events/{eventId}/participants")
        public ResponseEntity<List<ParticipantSummaryResponse>> listByEvent(
                        Principal principal,
                        @PathVariable UUID eventId) {

                return ResponseEntity.ok()
                                .cacheControl(CacheControl.noStore())
                                .body(participantService.listByEvent(
                                                principal.getName(),
                                                eventId));
        }

        @PatchMapping("/events/{eventId}/participants/{participantId}/name")
        public ResponseEntity<ParticipantSummaryResponse> updateName(
                        Principal principal,
                        @PathVariable UUID eventId,
                        @PathVariable UUID participantId,
                        @Valid @RequestBody UpdateParticipantNameRequest request) {

                return ResponseEntity.ok()
                                .cacheControl(CacheControl.noStore())
                                .body(participantService.updateName(
                                                principal.getName(),
                                                eventId,
                                                participantId,
                                                request));
        }

        @DeleteMapping("/events/{eventId}/participants/{participantId}")
        public ResponseEntity<Void> remove(
                        Principal principal,
                        @PathVariable UUID eventId,
                        @PathVariable UUID participantId) {

                participantService.remove(
                                principal.getName(),
                                eventId,
                                participantId);

                return ResponseEntity.noContent()
                                .cacheControl(CacheControl.noStore())
                                .build();
        }
}