package com.secretly.auth.service;

import com.secretly.auth.entity.PasswordResetToken;
import com.secretly.auth.repository.PasswordResetTokenRepository;
import com.secretly.auth.util.PasswordResetTokenGenerator;
import com.secretly.user.entity.User;
import com.secretly.user.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Service
public class PasswordResetService {
        private final PasswordEncoder passwordEncoder;
        private static final Duration TOKEN_DURATION = Duration.ofMinutes(30);

        private static final Duration REQUEST_INTERVAL = Duration.ofSeconds(60);

        private final UserRepository userRepository;
        private final PasswordResetTokenRepository tokenRepository;

        public PasswordResetService(
                        UserRepository userRepository,
                        PasswordResetTokenRepository tokenRepository,
                        PasswordEncoder passwordEncoder) {
                this.userRepository = userRepository;
                this.tokenRepository = tokenRepository;
                this.passwordEncoder = passwordEncoder;
        }

        @Transactional
        public Optional<ResetDelivery> requestPasswordReset(
                        String rawEmail) {
                String email = rawEmail.strip().toLowerCase(Locale.ROOT);

                Optional<User> registeredUser = userRepository.findByEmailForUpdate(email);

                if (registeredUser.isEmpty()) {
                        return Optional.empty();
                }

                User user = registeredUser.get();

                Instant now = Instant.now();

                Optional<PasswordResetToken> existingToken = tokenRepository.findByUserId(user.getId());

                if (existingToken.isPresent()) {
                        PasswordResetToken previous = existingToken.get();

                        if (previous.getCreatedAt()
                                        .plus(REQUEST_INTERVAL)
                                        .isAfter(now)) {

                                return Optional.empty();
                        }

                        tokenRepository.delete(previous);
                        tokenRepository.flush();
                }

                String rawToken = PasswordResetTokenGenerator.generate();

                String tokenHash = PasswordResetTokenGenerator.hash(rawToken);

                PasswordResetToken resetToken = new PasswordResetToken(
                                user,
                                tokenHash,
                                now.plus(TOKEN_DURATION));

                tokenRepository.save(resetToken);

                return Optional.of(
                                new ResetDelivery(user.getEmail(), rawToken));
        }

        public record ResetDelivery(String email, String token) {
        }

        @Transactional
        public void resetPassword(
                        String rawToken,
                        String newPassword) {
                if (newPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
                        throw new ResponseStatusException(
                                        HttpStatus.BAD_REQUEST,
                                        "A senha deve ter até 72 bytes.");
                }

                String tokenHash = PasswordResetTokenGenerator.hash(rawToken);

                UUID userId = tokenRepository
                                .findUserIdByTokenHash(tokenHash)
                                .orElseThrow(this::invalidToken);

                User user = userRepository
                                .findByIdForUpdate(userId)
                                .orElseThrow(this::invalidToken);

                PasswordResetToken token = tokenRepository
                                .findByTokenHash(tokenHash)
                                .orElseThrow(this::invalidToken);

                if (token.isExpired(Instant.now())) {
                        throw invalidToken();
                }

                String passwordHash = passwordEncoder.encode(newPassword);

                user.changePassword(passwordHash);

                tokenRepository.delete(token);
        }

        private ResponseStatusException invalidToken() {
                return new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Link de recuperação inválido ou expirado.");
        }
}