package com.secretly.auth.controller;

import com.secretly.auth.dto.RegisterRequest;
import com.secretly.auth.dto.RegisterResponse;
import com.secretly.auth.service.AuthService;
import com.secretly.auth.dto.CurrentUserResponse;
import java.security.Principal;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/csrf")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void csrf(CsrfToken csrfToken) {
        csrfToken.getToken();
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(
            @Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @GetMapping("/me")
    public CurrentUserResponse me(Principal principal) {
        return authService.getCurrentUser(principal.getName());
    }
}