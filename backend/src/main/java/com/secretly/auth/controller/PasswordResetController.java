package com.secretly.auth.controller;

import com.secretly.auth.dto.ForgotPasswordRequest;
import com.secretly.auth.service.PasswordResetRequestService;

import jakarta.validation.Valid;
import com.secretly.auth.dto.ResetPasswordRequest;
import com.secretly.auth.service.PasswordResetService;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class PasswordResetController {
    private final PasswordResetService passwordResetService;
    private final PasswordResetRequestService requestService;

    public PasswordResetController(
            PasswordResetRequestService requestService,
            PasswordResetService passwordResetService) {
        this.requestService = requestService;
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        try {
            requestService.request(request.email());
        } catch (TaskRejectedException exception) {
            // Mantém a resposta genérica quando a fila está cheia.
        }
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(
                request.token(),
                request.newPassword());
    }
}