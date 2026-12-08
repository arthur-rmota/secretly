package com.secretly.auth.service;

import com.secretly.common.mail.EmailService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PasswordResetRequestServiceTest {

    private PasswordResetService passwordResetService;
    private EmailService emailService;
    private PasswordResetRequestService requestService;

    private static final String EMAIL = "testes@secretly.com";
    private static final String TOKEN = "a".repeat(43);

    @BeforeEach
    void setUp() {
        passwordResetService = mock(PasswordResetService.class);
        emailService = mock(EmailService.class);

        requestService = new PasswordResetRequestService(
                passwordResetService,
                emailService,
                "http://localhost:4200"
        );
    }

    @Test
    void shouldSendPasswordResetEmail() {
        when(passwordResetService.requestPasswordReset(EMAIL))
                .thenReturn(Optional.of(
                        new PasswordResetService.ResetDelivery(
                                EMAIL,
                                TOKEN
                        )
                ));

        requestService.request(EMAIL);

        ArgumentCaptor<String> bodyCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(emailService).send(
                eq(EMAIL),
                eq("Secretly | Recuperação de senha"),
                bodyCaptor.capture()
        );

        String body = bodyCaptor.getValue();

        assertTrue(body.contains(
                "http://localhost:4200/redefinir-senha?token="
                        + TOKEN
        ));

        assertTrue(body.contains("30 minutos"));
    }

    @Test
    void shouldNotSendEmailWhenNoTokenIsGenerated() {
        when(passwordResetService.requestPasswordReset(EMAIL))
                .thenReturn(Optional.empty());

        requestService.request(EMAIL);

        verifyNoInteractions(emailService);
    }
}