package com.campus.lostandfound.storage;

import com.campus.lostandfound.model.UserAccount;

import java.util.Optional;

/**
 * Persistence contract for the login accounts kept on the server.
 */
public interface UserRepository {

    Optional<UserAccount> findByStudentId(String studentId);
}
