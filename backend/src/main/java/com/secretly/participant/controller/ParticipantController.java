package com.secretly.participant.controller;

import com.secretly.participant.dto.JoinEventRequest;
import com.secretly.participant.dto.JoinEventResponse;
import com.secretly.participant.service.ParticipantService;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/invites")
public class ParticipantController {

    private final ParticipantService participantService;

    public ParticipantController(
            ParticipantService participantService) {

        this.participantService = participantService;
    }

    @PostMapping("/{inviteCode}/join")
    public ResponseEntity<JoinEventResponse> join(
            @PathVariable UUID inviteCode,
            @Valid @RequestBody JoinEventRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(participantService.join(
                        inviteCode, request));
    }
}