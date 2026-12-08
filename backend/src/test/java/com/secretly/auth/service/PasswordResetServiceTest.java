package com.secretly.auth.service;

import com.secretly.auth.entity.PasswordResetToken;
import com.secretly.auth.repository.PasswordResetTokenRepository;
import com.secretly.auth.util.PasswordResetTokenGenerator;
import com.secretly.user.entity.User;
import com.secretly.user.repository.UserRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class PasswordResetServiceTest {

    @Autowired
    private PasswordResetService passwordResetService;

    @Autowired
    private PasswordResetTokenRepository tokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @PersistenceContext
    private EntityManager entityManager;

    private User user;

    private static final String OLD_PASSWORD = "SenhaAntiga123";
    private static final String NEW_PASSWORD = "SenhaNova123";

    @BeforeEach
    void setUp() {
        user = userRepository.saveAndFlush(
                new User(
                        "Usuário de teste",
                        UUID.randomUUID() + "@example.com",
                        passwordEncoder.encode(OLD_PASSWORD)
                )
        );
    }

    @Test
    void shouldIgnoreUnknownEmail() {
        var result = passwordResetService.requestPasswordReset(
                UUID.randomUUID() + "@example.com"
        );

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldGenerateAndStoreHashedToken() {
        var delivery = passwordResetService
                .requestPasswordReset(user.getEmail())
                .orElseThrow();

        tokenRepository.flush();

        PasswordResetToken storedToken = tokenRepository
                .findByUserId(user.getId())
                .orElseThrow();

        assertEquals(user.getEmail(), delivery.email());

        assertEquals(43, delivery.token().length());

        assertEquals(64, storedToken.getTokenHash().length());

        assertEquals(
                PasswordResetTokenGenerator.hash(delivery.token()),
                storedToken.getTokenHash()
        );

        assertNotEquals(
                delivery.token(),
                storedToken.getTokenHash()
        );

        assertFalse(storedToken.isExpired(Instant.now()));
    }

    @Test
    void shouldLimitRepeatedRequests() {
        var first = passwordResetService
                .requestPasswordReset(user.getEmail());

        var second = passwordResetService
                .requestPasswordReset(user.getEmail());

        assertTrue(first.isPresent());
        assertTrue(second.isEmpty());

        PasswordResetToken storedToken = tokenRepository
                .findByUserId(user.getId())
                .orElseThrow();

        assertEquals(
                PasswordResetTokenGenerator.hash(
                        first.orElseThrow().token()
                ),
                storedToken.getTokenHash()
        );
    }

    @Test
    void shouldReplacePreviousTokenAfterInterval() {
        String oldToken = PasswordResetTokenGenerator.generate();

        String oldHash =
                PasswordResetTokenGenerator.hash(oldToken);

        PasswordResetToken previous = new PasswordResetToken(
                user,
                oldHash,
                Instant.now().plusSeconds(1800)
        );

        ReflectionTestUtils.setField(
                previous,
                "createdAt",
                Instant.now().minusSeconds(120)
        );

        tokenRepository.saveAndFlush(previous);

        var delivery = passwordResetService
                .requestPasswordReset(user.getEmail())
                .orElseThrow();

        tokenRepository.flush();

        assertTrue(
                tokenRepository.findByTokenHash(oldHash).isEmpty()
        );

        assertNotEquals(oldToken, delivery.token());

        assertTrue(
                tokenRepository.findByTokenHash(
                        PasswordResetTokenGenerator.hash(
                                delivery.token()
                        )
                ).isPresent()
        );
    }

    @Test
    void shouldResetPasswordAndConsumeToken() {
        UUID userId = user.getId();

        var delivery = passwordResetService
                .requestPasswordReset(user.getEmail())
                .orElseThrow();

        passwordResetService.resetPassword(
                delivery.token(),
                NEW_PASSWORD
        );

        entityManager.flush();
        entityManager.clear();

        User updatedUser = userRepository
                .findById(userId)
                .orElseThrow();

        assertTrue(passwordEncoder.matches(
                NEW_PASSWORD,
                updatedUser.getPasswordHash()
        ));

        assertFalse(passwordEncoder.matches(
                OLD_PASSWORD,
                updatedUser.getPasswordHash()
        ));

        assertEquals(1L, updatedUser.getSessionVersion());

        assertTrue(
                tokenRepository.findByUserId(userId).isEmpty()
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> passwordResetService.resetPassword(
                        delivery.token(),
                        NEW_PASSWORD
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldRejectExpiredToken() {
        String rawToken = PasswordResetTokenGenerator.generate();

        PasswordResetToken expiredToken = new PasswordResetToken(
                user,
                PasswordResetTokenGenerator.hash(rawToken),
                Instant.now().minusSeconds(1)
        );

        tokenRepository.saveAndFlush(expiredToken);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> passwordResetService.resetPassword(
                        rawToken,
                        NEW_PASSWORD
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertEquals(0L, user.getSessionVersion());

        assertTrue(passwordEncoder.matches(
                OLD_PASSWORD,
                user.getPasswordHash()
        ));
    }

    @Test
    void shouldRejectPasswordExceeding72Bytes() {
        var delivery = passwordResetService
                .requestPasswordReset(user.getEmail())
                .orElseThrow();

        String oversizedPassword = "é".repeat(37);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> passwordResetService.resetPassword(
                        delivery.token(),
                        oversizedPassword
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertEquals(0L, user.getSessionVersion());
    }
}