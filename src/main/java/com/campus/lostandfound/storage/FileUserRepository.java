package com.campus.lostandfound.storage;

import com.campus.lostandfound.model.User;
import com.campus.lostandfound.model.UserAccount;
import com.campus.lostandfound.model.UserRole;
import com.campus.lostandfound.service.PasswordHasher;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Loads the accounts from a file; creates the demo accounts when the file does not exist yet.
 * The list never changes after start-up, so it can be read by many threads without a lock.
 */
public class FileUserRepository implements UserRepository {
    private final Path storagePath;
    private final PasswordHasher passwordHasher = new PasswordHasher();
    private final List<UserAccount> accounts = new ArrayList<>();

    public FileUserRepository(Path storagePath) throws IOException {
        this.storagePath = storagePath;
        if (Files.exists(storagePath)) {
            loadFromDisk();
        } else {
            createDemoAccounts();
            saveToDisk();
        }
    }

    @Override
    public Optional<UserAccount> findByStudentId(String studentId) {
        return accounts.stream()
                .filter(account -> account.getUser().getStudentOrStaffId().equalsIgnoreCase(studentId))
                .findFirst();
    }

    private void loadFromDisk() throws IOException {
        try (ObjectInputStream in = new ObjectInputStream(Files.newInputStream(storagePath))) {
            for (Object obj : (List<?>) in.readObject()) {
                accounts.add((UserAccount) obj);
            }
        } catch (IOException | ClassNotFoundException | ClassCastException e) {
            // Stop here instead of replacing the accounts with the demo ones.
            throw new IOException("Accounts file could not be read: " + storagePath, e);
        }
    }

    private void saveToDisk() throws IOException {
        Files.createDirectories(storagePath.toAbsolutePath().getParent());
        try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(storagePath))) {
            out.writeObject(accounts);
        }
    }

    private void createDemoAccounts() {
        add("Ayşe Yılmaz", "22010401", "22010401@mail.baskent.edu.tr", "Computer Engineering", UserRole.STUDENT, "1234");
        add("Mehmet Demir", "22010455", "22010455@mail.baskent.edu.tr", "Electrical Engineering", UserRole.STUDENT, "1234");
        add("Zeynep Kaya", "22010512", "22010512@mail.baskent.edu.tr", "Industrial Engineering", UserRole.STUDENT, "1234");
        add("Can Arslan", "22010623", "22010623@mail.baskent.edu.tr", "Mechanical Engineering", UserRole.STUDENT, "1234");
        add("Selin Şahin", "22010734", "22010734@mail.baskent.edu.tr", "Biomedical Engineering", UserRole.STUDENT, "1234");
        add("Kampüs Güvenlik", "admin", "guvenlik@baskent.edu.tr", "Campus Security", UserRole.ADMIN, "1234");
    }

    private void add(String fullName, String studentId, String email, String department, UserRole role, String password) {
        byte[] salt = passwordHasher.newSalt();
        accounts.add(new UserAccount(new User(fullName, studentId, email, department), role,
                salt, passwordHasher.hash(password, salt)));
    }
}
