package com.secretly.auth.controller;

import com.secretly.auth.service.AuthService;
import com.secretly.security.config.AuthenticationConfig;
import com.secretly.security.config.SecurityConfig;
import com.secretly.user.entity.User;
import com.secretly.user.repository.UserRepository;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({
                LoginController.class,
                AuthController.class
})
@Import({
                SecurityConfig.class,
                AuthenticationConfig.class,
                AuthService.class
})
class LoginControllerTest {

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private PasswordEncoder passwordEncoder;

        @MockitoBean
        private UserRepository userRepository;

        private static final String EMAIL = "testes@secretly.com";
        private static final String PASSWORD = "admin123";

        private static final String VALID_REQUEST = """
                        {
                            "email": "testes@secretly.com",
                            "password": "admin123"
                        }
                        """;

        private void mockRegisteredUser() {
                User user = new User(
                                "Testes",
                                EMAIL,
                                passwordEncoder.encode(PASSWORD));

                when(userRepository.findByEmail(EMAIL))
                                .thenReturn(Optional.of(user));
        }

        private MockHttpServletRequestBuilder loginWithCsrf()
                        throws Exception {

                Cookie csrfCookie = mockMvc.perform(get("/api/auth/csrf"))
                                .andExpect(status().isNoContent())
                                .andReturn()
                                .getResponse()
                                .getCookie("XSRF-TOKEN");

                assertNotNull(csrfCookie);

                return post("/api/auth/login")
                                .cookie(csrfCookie)
                                .header("X-XSRF-TOKEN", csrfCookie.getValue())
                                .contentType(MediaType.APPLICATION_JSON);
        }

        private MockHttpSession authenticatedSession() throws Exception {
                mockRegisteredUser();

                MvcResult result = mockMvc.perform(loginWithCsrf()
                                .content(VALID_REQUEST))
                                .andExpect(status().isNoContent())
                                .andReturn();

                MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);

                assertNotNull(session);

                return session;
        }

        private Cookie getCsrfCookie(MockHttpSession session)
                        throws Exception {

                Cookie csrfCookie = mockMvc.perform(get("/api/auth/csrf")
                                .session(session))
                                .andExpect(status().isNoContent())
                                .andReturn()
                                .getResponse()
                                .getCookie("XSRF-TOKEN");

                assertNotNull(csrfCookie);

                return csrfCookie;
        }

        @Test
        void shouldLoginAndAccessCurrentUser() throws Exception {
                mockRegisteredUser();

                MvcResult result = mockMvc.perform(loginWithCsrf()
                                .content(VALID_REQUEST))
                                .andExpect(status().isNoContent())
                                .andReturn();

                MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);

                assertNotNull(session);

                mockMvc.perform(get("/api/auth/me").session(session))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.name").value("Testes"))
                                .andExpect(jsonPath("$.email").value(EMAIL))
                                .andExpect(jsonPath("$.password").doesNotExist())
                                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        }

        @Test
        void shouldRejectIncorrectPassword() throws Exception {
                mockRegisteredUser();

                mockMvc.perform(loginWithCsrf()
                                .content("""
                                                {
                                                    "email": "testes@secretly.com",
                                                    "password": "senhaerrada"
                                                }
                                                """))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        void shouldRejectUnknownEmail() throws Exception {
                when(userRepository.findByEmail(EMAIL))
                                .thenReturn(Optional.empty());

                mockMvc.perform(loginWithCsrf()
                                .content(VALID_REQUEST))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        void shouldRejectInvalidData() throws Exception {
                mockMvc.perform(loginWithCsrf()
                                .content("""
                                                {
                                                    "email": "",
                                                    "password": ""
                                                }
                                                """))
                                .andExpect(status().isBadRequest());

                verifyNoInteractions(userRepository);
        }

        @Test
        void shouldRejectLoginWithoutCsrfToken() throws Exception {
                mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(VALID_REQUEST))
                                .andExpect(status().isForbidden());

                verifyNoInteractions(userRepository);
        }

        @Test
        void shouldRejectUnauthenticatedCurrentUser() throws Exception {
                mockMvc.perform(get("/api/auth/me"))
                                .andExpect(status().isUnauthorized());

                verifyNoInteractions(userRepository);
        }

        @Test
        void shouldLogoutAndInvalidateSession() throws Exception {
                MockHttpSession session = authenticatedSession();

                mockMvc.perform(get("/api/auth/me")
                                .session(session))
                                .andExpect(status().isOk());

                Cookie csrfCookie = getCsrfCookie(session);

                mockMvc.perform(post("/api/auth/logout")
                                .session(session)
                                .cookie(csrfCookie)
                                .header("X-XSRF-TOKEN", csrfCookie.getValue()))
                                .andExpect(status().isNoContent())
                                .andExpect(cookie().maxAge("SECRETLY_SESSION", 0));

                assertTrue(session.isInvalid());

                mockMvc.perform(get("/api/auth/me"))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        void shouldRejectLogoutWithoutCsrfToken() throws Exception {
                MockHttpSession session = authenticatedSession();

                mockMvc.perform(post("/api/auth/logout")
                                .session(session))
                                .andExpect(status().isForbidden());

                assertFalse(session.isInvalid());

                mockMvc.perform(get("/api/auth/me")
                                .session(session))
                                .andExpect(status().isOk());
        }

        @Test
        void shouldRejectLogoutWithInvalidCsrfToken() throws Exception {
                MockHttpSession session = authenticatedSession();

                Cookie csrfCookie = getCsrfCookie(session);

                mockMvc.perform(post("/api/auth/logout")
                                .session(session)
                                .cookie(csrfCookie)
                                .header("X-XSRF-TOKEN", "invalid-token"))
                                .andExpect(status().isForbidden());

                assertFalse(session.isInvalid());

                mockMvc.perform(get("/api/auth/me")
                                .session(session))
                                .andExpect(status().isOk());
        }

        @Test
        void shouldRestoreAuthenticationFromExistingSession() throws Exception {
                MockHttpSession session = authenticatedSession();

                for (int i = 0; i < 2; i++) {
                        mockMvc.perform(get("/api/auth/me")
                                        .session(session))
                                        .andExpect(status().isOk())
                                        .andExpect(jsonPath("$.name").value("Testes"))
                                        .andExpect(jsonPath("$.email").value(EMAIL));
                }

                assertFalse(session.isInvalid());
        }

        @Test
        void shouldRejectInvalidatedSessionCookie() throws Exception {
                MockHttpSession session = authenticatedSession();

                String sessionId = session.getId();

                session.invalidate();

                mockMvc.perform(get("/api/auth/me")
                                .cookie(new Cookie("SECRETLY_SESSION", sessionId)))
                                .andExpect(status().isUnauthorized());

                assertTrue(session.isInvalid());
        }

        @Test
        void shouldRevokePreviousSessionsAfterPasswordChange() throws Exception {
                MockHttpSession firstSession = authenticatedSession();
                MockHttpSession secondSession = authenticatedSession();

                mockMvc.perform(get("/api/auth/me")
                                .session(firstSession))
                                .andExpect(status().isOk());

                mockMvc.perform(get("/api/auth/me")
                                .session(secondSession))
                                .andExpect(status().isOk());

                User updatedUser = new User(
                                "Testes",
                                EMAIL,
                                passwordEncoder.encode(PASSWORD));

                updatedUser.changePassword(
                                passwordEncoder.encode("NovaSenha123"));

                when(userRepository.findByEmail(EMAIL))
                                .thenReturn(Optional.of(updatedUser));

                mockMvc.perform(get("/api/auth/me")
                                .session(firstSession))
                                .andExpect(status().isUnauthorized());

                mockMvc.perform(get("/api/auth/me")
                                .session(secondSession))
                                .andExpect(status().isUnauthorized());

                assertTrue(firstSession.isInvalid());
                assertTrue(secondSession.isInvalid());

                mockMvc.perform(loginWithCsrf()
                                .content(VALID_REQUEST))
                                .andExpect(status().isUnauthorized());

                MvcResult result = mockMvc.perform(loginWithCsrf()
                                .content("""
                                                {
                                                    "email": "testes@secretly.com",
                                                    "password": "NovaSenha123"
                                                }
                                                """))
                                .andExpect(status().isNoContent())
                                .andReturn();

                MockHttpSession newSession = (MockHttpSession) result.getRequest().getSession(false);

                assertNotNull(newSession);

                mockMvc.perform(get("/api/auth/me")
                                .session(newSession))
                                .andExpect(status().isOk());
        }
}