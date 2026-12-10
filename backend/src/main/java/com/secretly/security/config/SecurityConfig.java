package com.secretly.security.config;

import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import com.secretly.security.filter.SessionVersionFilter;
import com.secretly.user.repository.UserRepository;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

        @Bean
        public SecurityFilterChain securityFilterChain(
                        HttpSecurity http,
                        HttpSessionSecurityContextRepository contextRepository,
                        CookieCsrfTokenRepository csrfTokenRepository,
                        UserRepository userRepository) throws Exception {

                http
                                .csrf(csrf -> csrf
                                                .spa()
                                                .csrfTokenRepository(csrfTokenRepository))

                                .securityContext(context -> context
                                                .securityContextRepository(contextRepository))

                                .addFilterBefore(
                                                new SessionVersionFilter(userRepository),
                                                AnonymousAuthenticationFilter.class)
                                .authorizeHttpRequests(auth -> auth
                                                .requestMatchers(HttpMethod.GET,
                                                                "/api/health",
                                                                "/api/auth/csrf",
                                                                "/api/invites/*",
                                                                "/api/invites/*/cover",
                                                                "/api/guest/*/me",
                                                                "/api/guest/*/draw/me",
                                                                "/api/guest/*/wishes",
                                                                "/api/guest/*/wishes/*/image")
                                                .permitAll()

                                                .requestMatchers(HttpMethod.POST,
                                                                "/api/auth/register",
                                                                "/api/auth/login",
                                                                "/api/auth/forgot-password",
                                                                "/api/auth/reset-password",
                                                                "/api/invites/*/join",
                                                                "/api/guest/recover",
                                                                "/api/guest/*/wishes")
                                                .permitAll()

                                                .requestMatchers(
                                                                HttpMethod.PUT,
                                                                "/api/guest/*/wishes/*")
                                                .permitAll()

                                                .requestMatchers(
                                                                HttpMethod.DELETE,
                                                                "/api/guest/*/wishes/*")
                                                .permitAll()

                                                .anyRequest().authenticated())

                                .formLogin(form -> form.disable())
                                .httpBasic(basic -> basic.disable())

                                .logout(logout -> logout
                                                .logoutUrl("/api/auth/logout")
                                                .invalidateHttpSession(true)
                                                .clearAuthentication(true)
                                                .deleteCookies("SECRETLY_SESSION")
                                                .logoutSuccessHandler(
                                                                new HttpStatusReturningLogoutSuccessHandler(
                                                                                HttpStatus.NO_CONTENT)))
                                .requestCache(cache -> cache.disable())

                                .exceptionHandling(exceptions -> exceptions
                                                .authenticationEntryPoint(
                                                                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));

                return http.build();
        }

        @Bean
        public PasswordEncoder passwordEncoder() {
                return PasswordEncoderFactories
                                .createDelegatingPasswordEncoder();
        }

        @Bean
        public HttpSessionSecurityContextRepository securityContextRepository() {
                HttpSessionSecurityContextRepository repository = new HttpSessionSecurityContextRepository();

                repository.setDisableUrlRewriting(true);

                return repository;
        }

        @Bean
        public CookieCsrfTokenRepository csrfTokenRepository() {
                return CookieCsrfTokenRepository.withHttpOnlyFalse();
        }
}