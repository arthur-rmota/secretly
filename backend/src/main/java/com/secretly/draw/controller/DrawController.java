package com.secretly.draw.controller;

import com.secretly.draw.service.DrawService;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/events/{eventId}/draw")
public class DrawController {

    private final DrawService drawService;

    public DrawController(DrawService drawService) {
        this.drawService = drawService;
    }

    @PostMapping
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
}