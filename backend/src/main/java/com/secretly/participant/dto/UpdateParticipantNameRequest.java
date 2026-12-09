package com.secretly.participant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateParticipantNameRequest(

        @NotBlank(message = "Informe o nome do participante.") @Size(max = 120, message = "O nome deve ter até 120 caracteres.") String name

) {
}