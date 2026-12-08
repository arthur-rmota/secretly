package com.secretly.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(

        @NotBlank(message = "Informe o token.")
        @Pattern(
                regexp = "[A-Za-z0-9_-]{43}",
                message = "Token inválido."
        )
        String token,

        @NotBlank(message = "Informe a nova senha.")
        @Size(
                min = 8,
                max = 72,
                message = "A senha deve ter entre 8 e 72 caracteres."
        )
        String newPassword

) {}