package com.campus.lostandfound.ui;

import com.campus.lostandfound.model.Item;
import com.campus.lostandfound.model.User;
import com.campus.lostandfound.network.NetworkClient;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Shared client application state and screen navigator across all JavaFX views.
 */
public class AppSession {
    private static final AppSession INSTANCE = new AppSession();
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private Stage primaryStage;
    private User currentUser;
    private boolean admin;
    private NetworkClient networkClient;

    private final ObservableList<Item> items = FXCollections.observableArrayList();
    private final ObservableList<String> notifications = FXCollections.observableArrayList();
    private Item selectedItem;
    private Runnable onItemsChanged;

    private AppSession() {
    }

    public static AppSession getInstance() {
        return INSTANCE;
    }

    public void setPrimaryStage(Stage primaryStage) {
        this.primaryStage = primaryStage;
    }

    public Stage getPrimaryStage() {
        return primaryStage;
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public void setCurrentUser(User currentUser) {
        this.currentUser = currentUser;
    }

    /**
     * Only decides what the screens show; the server checks the permissions itself.
     */
    public boolean isAdmin() {
        return admin;
    }

    public void setAdmin(boolean admin) {
        this.admin = admin;
    }

    public void openDashboard() {
        navigateTo("dashboard-view.fxml", "Başkent Üniversitesi Lost & Found — " + currentUser.getFullName(), 1040, 640);
    }

    public NetworkClient getNetworkClient() {
        return networkClient;
    }

    public void setNetworkClient(NetworkClient networkClient) {
        this.networkClient = networkClient;
    }

    public ObservableList<Item> getItems() {
        return items;
    }

    public ObservableList<String> getNotifications() {
        return notifications;
    }

    public Item getSelectedItem() {
        return selectedItem;
    }

    public void setSelectedItem(Item selectedItem) {
        this.selectedItem = selectedItem;
    }

    public void setOnItemsChanged(Runnable onItemsChanged) {
        this.onItemsChanged = onItemsChanged;
    }

    public void replaceAllItems(java.util.List<Item> newItems) {
        items.setAll(newItems);
        if (selectedItem != null) {
            selectedItem = items.stream()
                    .filter(i -> i.getId().equals(selectedItem.getId()))
                    .findFirst()
                    .orElse(null);
        }
        if (selectedItem == null && !items.isEmpty()) {
            selectedItem = items.get(0);
        }
        notifyItemsChanged();
    }

    public void addNotification(String message) {
        String entry = "[" + LocalTime.now().format(TIME_FMT) + "] " + message;
        notifications.add(0, entry);
    }

    public void upsertItem(Item updated) {
        boolean found = false;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(updated.getId())) {
                items.set(i, updated);
                found = true;
                break;
            }
        }
        if (!found) {
            items.add(0, updated);
        }
        if (selectedItem != null && selectedItem.getId().equals(updated.getId())) {
            selectedItem = updated;
        }
        notifyItemsChanged();
    }

    public void removeItem(String itemId) {
        boolean wasSelected = selectedItem != null && selectedItem.getId().equals(itemId);
        items.removeIf(item -> item.getId().equals(itemId));
        if (wasSelected) {
            // Otherwise the table would select the next item, and a request could go to the wrong one.
            selectedItem = null;
        }
        notifyItemsChanged();
    }

    private void notifyItemsChanged() {
        if (onItemsChanged != null) {
            onItemsChanged.run();
        }
    }

    public void navigateTo(String fxmlName, String title, double width, double height) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    Objects.requireNonNull(
                            AppSession.class.getResource("/com/campus/lostandfound/" + fxmlName),
                            "FXML not found: " + fxmlName
                    )
            );
            Parent root = loader.load();
            Scene scene = new Scene(root, width, height);
            String css = Objects.requireNonNull(
                    AppSession.class.getResource("/com/campus/lostandfound/styles.css")
            ).toExternalForm();
            scene.getStylesheets().add(css);
            primaryStage.setTitle(title);
            primaryStage.setScene(scene);
            primaryStage.show();
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Navigation Error",
                    "Could not open screen " + fxmlName + ": " + e.getMessage());
        }
    }

    public void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }

    public void shutdown() {
        if (networkClient != null) {
            networkClient.disconnect();
            networkClient = null;
        }
    }
}
