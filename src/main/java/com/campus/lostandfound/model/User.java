package com.campus.lostandfound.model;

import com.campus.lostandfound.exception.InvalidItemDataException;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents a campus user (student or staff) reporting, finding, or claiming an item.
 */
public class User implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String userId;
    private String fullName;
    private String studentOrStaffId;
    private String email;
    private String department;

    public User(String fullName, String studentOrStaffId, String email, String department) {
        this(UUID.randomUUID().toString(), fullName, studentOrStaffId, email, department);
    }

    public User(String userId, String fullName, String studentOrStaffId, String email, String department) {
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new InvalidItemDataException("User full name cannot be empty.");
        }
        if (studentOrStaffId == null || studentOrStaffId.trim().isEmpty()) {
            throw new InvalidItemDataException("Student/Staff ID cannot be empty.");
        }
        if (email == null || !email.contains("@")) {
            throw new InvalidItemDataException("A valid campus email address is required.");
        }
        this.userId = (userId == null || userId.isBlank()) ? UUID.randomUUID().toString() : userId;
        this.fullName = fullName.trim();
        this.studentOrStaffId = studentOrStaffId.trim();
        this.email = email.trim();
        this.department = (department == null || department.isBlank()) ? "General" : department.trim();
    }

    public String getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new InvalidItemDataException("User full name cannot be empty.");
        }
        this.fullName = fullName.trim();
    }

    public String getStudentOrStaffId() {
        return studentOrStaffId;
    }

    public void setStudentOrStaffId(String studentOrStaffId) {
        if (studentOrStaffId == null || studentOrStaffId.trim().isEmpty()) {
            throw new InvalidItemDataException("Student/Staff ID cannot be empty.");
        }
        this.studentOrStaffId = studentOrStaffId.trim();
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        if (email == null || !email.contains("@")) {
            throw new InvalidItemDataException("A valid campus email address is required.");
        }
        this.email = email.trim();
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = (department == null || department.isBlank()) ? "General" : department.trim();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User user)) return false;
        return Objects.equals(studentOrStaffId, user.studentOrStaffId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(studentOrStaffId);
    }

    @Override
    public String toString() {
        return fullName + " (" + studentOrStaffId + ")";
    }
}
