package com.secretly.draw.controller;

import com.secretly.draw.dto.DrawResultResponse;
import com.secretly.draw.service.DrawService;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class DrawController {

    private static final String GUEST_COOKIE = "SECRETLY_GUEST";

    private final DrawService drawService;

    public DrawController(DrawService drawService) {
        this.drawService = drawService;
    }

    @PostMapping("/events/{eventId}/draw")
    public ResponseEntity<Void> draw(
            Principal principal,
            @PathVariable UUID eventId) {

        drawService.draw(
                principal.getName(),
                eventId);

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @GetMapping("/events/{eventId}/draw/me")
    public ResponseEntity<DrawResultResponse> getResultForHost(
            Principal principal,
            @PathVariable UUID eventId) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(drawService.getResultForHost(
                        principal.getName(),
                        eventId));
    }

    @GetMapping("/guest/{inviteCode}/draw/me")
    public ResponseEntity<DrawResultResponse> getResultForGuest(
            @PathVariable UUID inviteCode,
            @CookieValue(name = GUEST_COOKIE, required = false) String accessToken) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(drawService.getResultForGuest(
                        inviteCode,
                        accessToken));
    }
}