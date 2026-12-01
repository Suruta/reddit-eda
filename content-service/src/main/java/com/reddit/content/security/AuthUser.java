package com.reddit.content.security;

import java.security.Principal;

/** The authenticated caller, built from the JWT claims. */
public record AuthUser(Long userId, String username) implements Principal {

    @Override
    public String getName() {
        return username;
    }
}
