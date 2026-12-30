package com.campus.lostandfound.ui;

import com.campus.lostandfound.model.User;
import com.campus.lostandfound.model.UserRole;
import com.campus.lostandfound.network.LostAndFoundServer;
import com.campus.lostandfound.network.NetworkClient;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Login screen with one tab for students and one for the admin.
 * The server checks the password; this class only sends it and shows the answer.
 */
public class LoginController {
    private static final String MAIL_SUFFIX = "@mail.baskent.edu.tr";
    // Optional file, only needed when the server runs on another computer.
    private static final Path SETTINGS_FILE = Path.of("client.properties");

    @FXML
    private TabPane loginTabs;
    @FXML
    private TextField studentIdField;
    @FXML
    private TextField studentPasswordField;
    @FXML
    private Button studentLoginButton;
    @FXML
    private TextField adminNameField;
    @FXML
    private TextField adminPasswordField;
    @FXML
    private Button adminLoginButton;
    @FXML
    private Label errorLabel;

    @FXML
    public void initialize() {
        loginTabs.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> errorLabel.setText(""));
        // The student types only the number; the mail part is added when the cursor leaves the field.
        studentIdField.focusedProperty().addListener((obs, wasFocused, focused) -> {
            String number = getStudentNumber();
            studentIdField.setText(focused || number.isEmpty() ? number : number + MAIL_SUFFIX);
        });
    }

    @FXML
    protected void onStudentLogin() {
        startLogin(getStudentNumber(), studentPasswordField.getText(), false);
    }

    private String getStudentNumber() {
        return studentIdField.getText().replace(MAIL_SUFFIX, "").trim();
    }

    @FXML
    protected void onAdminLogin() {
        startLogin(adminNameField.getText().trim(), adminPasswordField.getText(), true);
    }

    private void startLogin(String userId, String password, boolean adminLogin) {
        if (userId.isEmpty() || password.isEmpty()) {
            errorLabel.setText(adminLogin ? "Enter your user name and password." : "Enter your student ID and password.");
            return;
        }
        errorLabel.setText("");
        setWaiting(true);

        // Connecting can take a while, so it must not run on the JavaFX thread.
        Thread loginThread = new Thread(() -> connectAndLogin(userId, password, adminLogin), "Login-Connector");
        loginThread.setDaemon(true);
        loginThread.start();
    }

    private void connectAndLogin(String userId, String password, boolean adminLogin) {
        try {
            Properties settings = loadSettings();
            String host = settings.getProperty("host", "localhost").trim();
            int port = Integer.parseInt(settings.getProperty("port", "" + LostAndFoundServer.DEFAULT_PORT).trim());

            NetworkClient client = createConfiguredClient(host, port, userId);
            client.connect();
            client.login(userId, password, adminLogin);
        } catch (NumberFormatException e) {
            Platform.runLater(() -> showError("The port in client.properties must be a number."));
        } catch (IOException e) {
            Platform.runLater(() -> showError("Server is not running. Start ServerMain first."));
        }
    }

    private Properties loadSettings() throws IOException {
        Properties settings = new Properties();
        if (Files.exists(SETTINGS_FILE)) {
            try (InputStream in = Files.newInputStream(SETTINGS_FILE)) {
                settings.load(in);
            }
        }
        return settings;
    }

    private NetworkClient createConfiguredClient(String host, int port, String clientName) {
        AppSession session = AppSession.getInstance();
        NetworkClient client = new NetworkClient(host, port, clientName);

        client.setOnLoginSuccess((user, role) -> openDashboard(client, user, role));
        client.setOnLoginFailed(reason -> {
            client.setOnDisconnected(() -> { });
            client.disconnect();
            showError(reason);
        });
        client.setOnDisconnected(() -> showError("Connection to the server was lost. Try again."));
        client.setOnAllItemsReceived(session::replaceAllItems);
        client.setOnItemAdded(session::upsertItem);
        client.setOnItemUpdated(session::upsertItem);
        client.setOnItemDeleted(session::removeItem);
        client.setOnNotification(session::addNotification);
        client.setOnError(err -> session.addNotification("ERROR: " + err));
        return client;
    }

    private void openDashboard(NetworkClient client, User user, UserRole role) {
        AppSession session = AppSession.getInstance();
        client.setOnDisconnected(() -> session.addNotification("Disconnected from server."));
        session.setCurrentUser(user);
        session.setAdmin(role == UserRole.ADMIN);
        session.setNetworkClient(client);
        session.openDashboard();
    }

    private void showError(String message) {
        setWaiting(false);
        errorLabel.setText(message);
    }

    private void setWaiting(boolean waiting) {
        for (Button button : new Button[]{studentLoginButton, adminLoginButton}) {
            button.setDisable(waiting);
            button.setText(waiting ? "Connecting..." : "Login");
        }
    }
}
