package com.secretly.security.config;

import com.secretly.user.repository.UserRepository;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import com.secretly.security.principal.HostPrincipal;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AuthenticationConfig {

        @Bean
        public UserDetailsService userDetailsService(
                        UserRepository userRepository) {
                return email -> userRepository.findByEmail(email)
                                .map(user -> new HostPrincipal(
                                                user.getEmail(),
                                                user.getPasswordHash(),
                                                user.getSessionVersion()))
                                .orElseThrow(() -> new UsernameNotFoundException(
                                                "Credenciais inválidas."));
        }

        @Bean
        public AuthenticationManager authenticationManager(
                        UserDetailsService userDetailsService,
                        PasswordEncoder passwordEncoder) {
                DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);

                provider.setPasswordEncoder(passwordEncoder);

                return new ProviderManager(provider);
        }
}