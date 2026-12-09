package com.secretly.event.controller;

import com.secretly.event.dto.PublicInviteResponse;
import com.secretly.event.service.EventService;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/invites")
public class PublicInviteController {

    private final EventService eventService;

    public PublicInviteController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping("/{inviteCode}")
    public ResponseEntity<PublicInviteResponse> getInvite(
            @PathVariable UUID inviteCode) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(eventService.getPublicInvite(inviteCode));
    }
}