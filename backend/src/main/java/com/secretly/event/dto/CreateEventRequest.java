package com.secretly.event.dto;

import com.secretly.event.enums.BudgetMode;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateEventRequest(

        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 120)
        String name,

        @Size(max = 1000)
        String description,

        LocalDate exchangeDate,

        @NotNull(message = "Informe a opção de orçamento.")
        BudgetMode budgetMode,

        @DecimalMin(value = "0.00")
        @Digits(integer = 10, fraction = 2)
        BigDecimal budgetMin,

        @DecimalMin(value = "0.00")
        @Digits(integer = 10, fraction = 2)
        BigDecimal budgetMax

) {
}