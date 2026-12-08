package com.secretly.auth.service;

import com.secretly.auth.dto.RegisterRequest;
import com.secretly.auth.dto.RegisterResponse;
import com.secretly.user.entity.User;
import com.secretly.user.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = PasswordEncoderFactories
            .createDelegatingPasswordEncoder();

        authService = new AuthService(
            userRepository,
            passwordEncoder
        );
    }

    @Test
    void shouldRegisterUserWithHashedPassword() {
        RegisterRequest request = new RegisterRequest(
            " Arthur ",
            "ARTHUR@example.com",
            "MinhaSenhaDeTeste123!"
        );

        when(userRepository.saveAndFlush(any(User.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        RegisterResponse response = authService.register(request);

        ArgumentCaptor<User> captor =
            ArgumentCaptor.forClass(User.class);

        verify(userRepository).saveAndFlush(captor.capture());

        User savedUser = captor.getValue();

        assertEquals("Arthur", response.name());
        assertEquals("arthur@example.com", response.email());

        assertNotEquals(
            request.password(),
            savedUser.getPasswordHash()
        );

        assertTrue(passwordEncoder.matches(
            request.password(),
            savedUser.getPasswordHash()
        ));
    }

    @Test
    void shouldRejectDuplicatedEmail() {
        RegisterRequest request = new RegisterRequest(
            "Arthur",
            "arthur@example.com",
            "MinhaSenhaDeTeste123!"
        );

        when(userRepository.existsByEmail(request.email()))
            .thenReturn(true);

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> authService.register(request)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

        verify(userRepository, never())
            .saveAndFlush(any(User.class));
    }

    @Test
    void shouldRejectPasswordLongerThan72Bytes() {
        RegisterRequest request = new RegisterRequest(
            "Arthur",
            "arthur@example.com",
            "á".repeat(40)
        );

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> authService.register(request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verifyNoInteractions(userRepository);
    }
}