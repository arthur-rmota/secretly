package com.secretly.event.dto;

import com.secretly.event.enums.BudgetMode;
import com.secretly.event.enums.EventStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record EventSummaryResponse(

        UUID id,
        String name,
        String description,
        LocalDate exchangeDate,
        String coverUrl,
        BudgetMode budgetMode,
        BigDecimal budgetMin,
        BigDecimal budgetMax,
        EventStatus status,
        Instant createdAt

) {
}