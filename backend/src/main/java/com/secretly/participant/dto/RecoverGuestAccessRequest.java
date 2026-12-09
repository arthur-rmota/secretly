package com.secretly.participant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record RecoverGuestAccessRequest(

        @NotBlank(message = "Informe o token de acesso.")
        @Pattern(
                regexp = "[A-Za-z0-9_-]{43}",
                message = "Token de acesso inválido."
        )
        String accessToken

) {
}