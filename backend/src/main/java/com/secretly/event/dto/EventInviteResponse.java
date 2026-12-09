package com.secretly.event.dto;

import java.util.UUID;

public record EventInviteResponse(
        UUID inviteCode,
        boolean acceptingParticipants
) {
}