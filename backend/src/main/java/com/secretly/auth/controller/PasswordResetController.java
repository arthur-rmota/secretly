package com.secretly.auth.controller;

import com.secretly.auth.dto.ForgotPasswordRequest;
import com.secretly.auth.service.PasswordResetRequestService;

import jakarta.validation.Valid;

import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class PasswordResetController {

    private final PasswordResetRequestService requestService;

    public PasswordResetController(
            PasswordResetRequestService requestService
    ) {
        this.requestService = requestService;
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request
    ) {
        try {
            requestService.request(request.email());
        } catch (TaskRejectedException exception) {
            // Mantém a resposta genérica quando a fila está cheia.
        }
    }
}