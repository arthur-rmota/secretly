package com.secretly.participant.dto;

import java.util.UUID;

public record ParticipantSummaryResponse(
        UUID id,
        String name,
        boolean host) {
}