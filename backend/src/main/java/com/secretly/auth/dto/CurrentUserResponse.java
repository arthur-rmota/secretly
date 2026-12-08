package com.secretly.auth.dto;

import java.util.UUID;

public record CurrentUserResponse(
    UUID id,
    String name,
    String email
) {}