package com.secretly.event.dto;

import com.secretly.event.enums.BudgetMode;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PublicInviteResponse(
        String name,
        String description,
        LocalDate exchangeDate,
        String coverUrl,
        BudgetMode budgetMode,
        BigDecimal budgetMin,
        BigDecimal budgetMax,
        boolean acceptingParticipants
) {
}