package com.secretly.security.principal;

import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;

public class HostPrincipal extends User {

    private final long sessionVersion;

    public HostPrincipal(
            String email,
            String passwordHash,
            long sessionVersion
    ) {
        super(
                email,
                passwordHash,
                AuthorityUtils.createAuthorityList("ROLE_HOST")
        );

        this.sessionVersion = sessionVersion;
    }

    public long getSessionVersion() {
        return sessionVersion;
    }
}