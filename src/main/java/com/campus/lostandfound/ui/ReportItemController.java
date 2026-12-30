package com.campus.lostandfound.ui;

import com.campus.lostandfound.exception.InvalidItemDataException;
import com.campus.lostandfound.model.FoundItem;
import com.campus.lostandfound.model.Item;
import com.campus.lostandfound.model.ItemCategory;
import com.campus.lostandfound.model.LostItem;
import com.campus.lostandfound.network.NetworkClient;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;

/**
 * Controller for reporting a new {@link LostItem} or registering a {@link FoundItem}.
 */
public class ReportItemController {

    @FXML
    private ToggleGroup reportTypeGroup;
    @FXML
    private RadioButton lostRadio;
    @FXML
    private RadioButton foundRadio;
    @FXML
    private TextField nameField;
    @FXML
    private ComboBox<ItemCategory> categoryCombo;
    @FXML
    private TextField locationField;
    @FXML
    private TextArea descriptionArea;
    @FXML
    private Label specificHeaderLabel;
    @FXML
    private GridPane lostFieldsPane;
    @FXML
    private TextField lastSeenField;
    @FXML
    private TextField rewardField;
    @FXML
    private GridPane foundFieldsPane;
    @FXML
    private TextField storageLocationField;
    @FXML
    private CheckBox handedToSecurityCheck;
    @FXML
    private Label errorLabel;

    private final AppSession session = AppSession.getInstance();

    @FXML
    public void initialize() {
        session.setOnItemsChanged(null);
        categoryCombo.getItems().setAll(ItemCategory.values());
        categoryCombo.getSelectionModel().selectFirst();

        reportTypeGroup.selectedToggleProperty().addListener((obs, oldT, newT) -> toggleFormMode());
        toggleFormMode();
    }

    private void toggleFormMode() {
        boolean isLost = lostRadio.isSelected();
        lostFieldsPane.setVisible(isLost);
        lostFieldsPane.setManaged(isLost);
        foundFieldsPane.setVisible(!isLost);
        foundFieldsPane.setManaged(!isLost);
        specificHeaderLabel.setText(isLost ? "3. Lost Item Details" : "3. Found Item Storage Details");
    }

    @FXML
    protected void onSubmit() {
        errorLabel.setText("");
        try {
            Item item;
            if (lostRadio.isSelected()) {
                item = new LostItem(
                        nameField.getText(),
                        categoryCombo.getValue(),
                        descriptionArea.getText(),
                        locationField.getText(),
                        session.getCurrentUser(),
                        lastSeenField.getText(),
                        rewardField.getText()
                );
            } else {
                item = new FoundItem(
                        nameField.getText(),
                        categoryCombo.getValue(),
                        descriptionArea.getText(),
                        locationField.getText(),
                        session.getCurrentUser(),
                        storageLocationField.getText(),
                        handedToSecurityCheck.isSelected()
                );
            }

            NetworkClient client = session.getNetworkClient();
            if (client == null || !client.isConnected()) {
                errorLabel.setText("Not connected to server. Please return and reconnect.");
                return;
            }
            client.sendNewItem(item);
            session.setSelectedItem(item);
            session.openDashboard();

        } catch (InvalidItemDataException ex) {
            errorLabel.setText(ex.getMessage());
        } catch (Exception ex) {
            session.showAlert(Alert.AlertType.ERROR, "Error", "Could not submit report: " + ex.getMessage());
        }
    }

    @FXML
    protected void onBack() {
        session.openDashboard();
    }
}
