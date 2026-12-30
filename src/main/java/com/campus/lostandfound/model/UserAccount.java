package com.campus.lostandfound.model;

import java.io.Serializable;

/**
 * Login record of a user. Stays on the server: clients only ever receive the {@link User} part.
 */
public class UserAccount implements Serializable {
    private static final long serialVersionUID = 1L;

    private final User user;
    private final UserRole role;
    private final byte[] salt;
    private final byte[] passwordHash;

    public UserAccount(User user, UserRole role, byte[] salt, byte[] passwordHash) {
        this.user = user;
        this.role = role;
        this.salt = salt;
        this.passwordHash = passwordHash;
    }

    public User getUser() {
        return user;
    }

    public UserRole getRole() {
        return role;
    }

    public byte[] getSalt() {
        return salt;
    }

    public byte[] getPasswordHash() {
        return passwordHash;
    }
}
