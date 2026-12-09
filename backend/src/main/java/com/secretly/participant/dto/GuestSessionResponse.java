package com.secretly.participant.dto;

import com.secretly.event.enums.EventStatus;

import java.util.UUID;

public record GuestSessionResponse(
        UUID participantId,
        String name,
        UUID inviteCode,
        String eventName,
        EventStatus eventStatus
) {
}