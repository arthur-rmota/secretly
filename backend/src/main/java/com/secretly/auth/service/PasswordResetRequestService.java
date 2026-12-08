package com.secretly.auth.service;

import com.secretly.common.mail.EmailService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class PasswordResetRequestService {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(
                    PasswordResetRequestService.class
            );

    private final PasswordResetService passwordResetService;
    private final EmailService emailService;
    private final String frontendUrl;

    public PasswordResetRequestService(
            PasswordResetService passwordResetService,
            EmailService emailService,
            @Value("${app.frontend-url}") String frontendUrl
    ) {
        this.passwordResetService = passwordResetService;
        this.emailService = emailService;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    @Async("passwordResetExecutor")
    public void request(String email) {
        try {
            passwordResetService.requestPasswordReset(email)
                    .ifPresent(delivery -> {

                        String link = frontendUrl
                                + "/redefinir-senha?token="
                                + delivery.token();

                        String body = """
                                Olá!

                                Recebemos uma solicitação para redefinir
                                sua senha no Secretly.

                                Acesse o link abaixo:

                                %s

                                Este link é válido por 30 minutos.

                                Caso não tenha solicitado a recuperação,
                                ignore este e-mail.

                                Equipe Secretly
                                """.formatted(link);

                        emailService.send(
                                delivery.email(),
                                "Secretly | Recuperação de senha",
                                body
                        );
                    });

        } catch (RuntimeException exception) {
            LOGGER.error(
                    "Falha ao processar solicitação de recuperação de senha."
            );
        }
    }
}