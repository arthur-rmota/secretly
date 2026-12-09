package com.secretly.wish.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateWishRequest(

        @NotBlank(message = "Informe o nome do presente.") @Size(max = 120) String name,

        @Size(max = 1000) String description

) {
}