package com.secretly.auth.controller;

import com.secretly.auth.service.AuthService;
import com.secretly.auth.service.PasswordResetService;
import com.secretly.auth.service.PasswordResetRequestService;
import com.secretly.security.config.SecurityConfig;
import com.secretly.user.repository.UserRepository;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({
        PasswordResetController.class,
        AuthController.class
})
@Import(SecurityConfig.class)
class PasswordResetControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PasswordResetService passwordResetService;

    @MockitoBean
    private PasswordResetRequestService requestService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserRepository userRepository;

    private static final String EMAIL = "testes@secretly.com";
    private static final String TOKEN = "a".repeat(43);
    private static final String NEW_PASSWORD = "NovaSenha123";

    private static final String FORGOT_REQUEST = """
            {
                "email": "%s"
            }
            """.formatted(EMAIL);

    private static final String RESET_REQUEST = """
            {
                "token": "%s",
                "newPassword": "%s"
            }
            """.formatted(TOKEN, NEW_PASSWORD);

    private MockHttpServletRequestBuilder postWithCsrf(
            String path
    ) throws Exception {

        Cookie csrfCookie = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isNoContent())
                .andReturn()
                .getResponse()
                .getCookie("XSRF-TOKEN");

        assertNotNull(csrfCookie);

        return post(path)
                .cookie(csrfCookie)
                .header("X-XSRF-TOKEN", csrfCookie.getValue())
                .contentType(MediaType.APPLICATION_JSON);
    }

    @Test
    void shouldAcceptPasswordResetRequest() throws Exception {
        mockMvc.perform(postWithCsrf("/api/auth/forgot-password")
                .content(FORGOT_REQUEST))
                .andExpect(status().isNoContent());

        verify(requestService).request(EMAIL);
    }

    @Test
    void shouldRejectInvalidEmail() throws Exception {
        mockMvc.perform(postWithCsrf("/api/auth/forgot-password")
                .content("""
                        {
                            "email": "invalid-email"
                        }
                        """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(requestService);
    }

    @Test
    void shouldRejectForgotPasswordWithoutCsrf() throws Exception {
        mockMvc.perform(post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(FORGOT_REQUEST))
                .andExpect(status().isForbidden());

        verifyNoInteractions(requestService);
    }

    @Test
    void shouldResetPassword() throws Exception {
        mockMvc.perform(postWithCsrf("/api/auth/reset-password")
                .content(RESET_REQUEST))
                .andExpect(status().isNoContent());

        verify(passwordResetService)
                .resetPassword(TOKEN, NEW_PASSWORD);
    }

    @Test
    void shouldRejectInvalidToken() throws Exception {
        doThrow(new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Link de recuperação inválido ou expirado."
        )).when(passwordResetService)
                .resetPassword(TOKEN, NEW_PASSWORD);

        mockMvc.perform(postWithCsrf("/api/auth/reset-password")
                .content(RESET_REQUEST))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectInvalidResetData() throws Exception {
        mockMvc.perform(postWithCsrf("/api/auth/reset-password")
                .content("""
                        {
                            "token": "invalid",
                            "newPassword": "123"
                        }
                        """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(passwordResetService);
    }

    @Test
    void shouldRejectResetPasswordWithoutCsrf() throws Exception {
        mockMvc.perform(post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(RESET_REQUEST))
                .andExpect(status().isForbidden());

        verifyNoInteractions(passwordResetService);
    }
}