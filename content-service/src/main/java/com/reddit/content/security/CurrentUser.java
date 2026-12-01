package com.reddit.content.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.reddit.content.exception.SpringRedditException;

@Component
public class CurrentUser {

    public AuthUser get() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthUser user)) {
            throw new SpringRedditException("No authenticated user");
        }
        return user;
    }
}
