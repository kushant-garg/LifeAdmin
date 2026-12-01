package com.lifeadmin.service;

import com.lifeadmin.model.Role;
import com.lifeadmin.model.User;

import java.util.Optional;

/**
 * Who is logged in right now. Services ask the session for the current user
 * and check the role themselves, so hiding a button in the UI is never the
 * only protection.
 */
public class Session {

    private User current;

    public void login(User user) {
        this.current = user;
    }

    public void logout() {
        this.current = null;
    }

    public Optional<User> currentUser() {
        return Optional.ofNullable(current);
    }

    public boolean isLoggedIn() {
        return current != null;
    }

    /** The logged-in user, who must have {@code role}; otherwise AccessDeniedException. */
    public User require(Role role) {
        if (current == null) {
            throw new AccessDeniedException("Please log in first.");
        }
        if (current.getRole() != role) {
            throw new AccessDeniedException(role == Role.STUDENT
                    ? "Only student accounts can do this."
                    : "Only authority accounts (guards, wardens, staff) can do this.");
        }
        return current;
    }
}
