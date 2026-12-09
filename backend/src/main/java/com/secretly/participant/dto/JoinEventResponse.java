package com.secretly.participant.dto;

import java.util.UUID;

public record JoinEventResponse(
        UUID participantId,
        String name,
        String eventName,
        String accessToken
) {
}