package com.secretly.security.filter;

import com.secretly.security.principal.HostPrincipal;
import com.secretly.user.repository.UserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class SessionVersionFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;

    private final SecurityContextLogoutHandler logoutHandler =
            new SecurityContextLogoutHandler();

    public SessionVersionFilter(
            UserRepository userRepository
    ) {
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        Authentication authentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal()
                        instanceof HostPrincipal principal) {

            boolean validSession = userRepository
                    .findByEmail(principal.getUsername())
                    .map(user ->
                            user.getSessionVersion()
                                    == principal.getSessionVersion()
                    )
                    .orElse(false);

            if (!validSession) {
                logoutHandler.logout(
                        request,
                        response,
                        authentication
                );
            }
        }

        filterChain.doFilter(request, response);
    }
}