package com.secretly.event.dto;

import com.secretly.event.enums.EventStatus;
import com.secretly.event.enums.BudgetMode;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record CreateEventResponse(

        UUID id,
        String name,
        String description,
        LocalDate exchangeDate,
        BudgetMode budgetMode,
        BigDecimal budgetMin,
        BigDecimal budgetMax,
        EventStatus status,
        UUID hostParticipantId,
        Instant createdAt

) {
}