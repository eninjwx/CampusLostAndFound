package com.campus.lostandfound.ui;

import com.campus.lostandfound.model.ClaimStatus;
import com.campus.lostandfound.model.Item;
import com.campus.lostandfound.model.ItemStatus;
import com.campus.lostandfound.model.OwnershipClaim;
import com.campus.lostandfound.network.NetworkClient;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.Locale;

/**
 * Main screen. Students see only which items are lost or found; the admin also sees
 * the details, the requests, the status change, the delete button and the statistics.
 */
public class DashboardController {
    private static final String ALL = "All";

    @FXML
    private Label userLabel;
    @FXML
    private Button statisticsButton;
    @FXML
    private Button reportButton;

    @FXML
    private TextField searchField;
    @FXML
    private ComboBox<String> statusFilterCombo;

    @FXML
    private TableView<Item> itemsTable;
    @FXML
    private TableColumn<Item, String> colType;
    @FXML
    private TableColumn<Item, String> colName;
    @FXML
    private TableColumn<Item, String> colCategory;
    @FXML
    private TableColumn<Item, String> colStatus;
    @FXML
    private TableColumn<Item, String> colDate;

    @FXML
    private Label detailTitleLabel;
    @FXML
    private Label detailInfoLabel;
    @FXML
    private VBox detailsBox;
    @FXML
    private Label detailIdLabel;
    @FXML
    private Label detailLocationLabel;
    @FXML
    private Label detailReporterLabel;
    @FXML
    private Label detailSpecificLabel;
    @FXML
    private Label detailDescriptionLabel;
    @FXML
    private Label hiddenLabel;
    @FXML
    private Label requestLabel;
    @FXML
    private HBox statusBox;
    @FXML
    private ComboBox<ItemStatus> updateStatusCombo;
    @FXML
    private Button deleteButton;
    @FXML
    private Button claimButton;
    @FXML
    private Label notificationLabel;

    private final AppSession session = AppSession.getInstance();
    private FilteredList<Item> filteredItems;

    @FXML
    public void initialize() {
        boolean admin = session.isAdmin();
        userLabel.setText(session.getCurrentUser().getFullName() + (admin ? " (Admin)" : " (Student)"));
        setVisible(statisticsButton, admin);
        setVisible(reportButton, !admin);
        // "Ready for Pickup" is set only by approving a request.
        updateStatusCombo.getItems().setAll(ItemStatus.LOST, ItemStatus.FOUND, ItemStatus.RETURNED);
        notificationLabel.textProperty().bind(Bindings.stringValueAt(session.getNotifications(), 0));

        setupFilters();
        setupTable();
        session.setOnItemsChanged(this::showSelectedItem);
        showSelectedItem();
    }

    private void setupFilters() {
        statusFilterCombo.getItems().add(ALL);
        for (ItemStatus status : ItemStatus.values()) {
            statusFilterCombo.getItems().add(status.getDisplayName());
        }
        statusFilterCombo.getSelectionModel().selectFirst();

        filteredItems = new FilteredList<>(session.getItems(), item -> true);
        searchField.textProperty().addListener((obs, oldV, newV) -> applyFilter());
        statusFilterCombo.valueProperty().addListener((obs, oldV, newV) -> applyFilter());
    }

    private void applyFilter() {
        String query = searchField.getText().trim().toLowerCase(Locale.ROOT);
        String status = statusFilterCombo.getValue();
        filteredItems.setPredicate(item ->
                item.getName().toLowerCase(Locale.ROOT).contains(query)
                        && (ALL.equals(status) || item.getStatus().getDisplayName().equals(status)));
    }

    private void setupTable() {
        colType.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getReportType()));
        colName.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getName()));
        colCategory.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getCategory().getDisplayName()));
        colStatus.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStatus().getDisplayName()));
        colDate.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFormattedReportedAt()));

        itemsTable.setItems(filteredItems);
        itemsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldItem, newItem) -> {
            session.setSelectedItem(newItem);
            showDetails(newItem);
        });
    }

    private void showSelectedItem() {
        Item selected = session.getSelectedItem();
        itemsTable.getSelectionModel().select(selected);
        showDetails(selected);
    }

    private void showDetails(Item item) {
        boolean admin = session.isAdmin();
        boolean showDetails = item != null && !item.areDetailsHidden();
        setVisible(detailsBox, showDetails);
        setVisible(hiddenLabel, item != null && !showDetails);
        setVisible(statusBox, item != null && admin);
        setVisible(claimButton, item != null);
        setVisible(deleteButton, item != null && (admin || item.canBeDeletedBy(session.getCurrentUser())));
        requestLabel.setText("");
        if (item == null) {
            detailTitleLabel.setText("Select an item");
            detailInfoLabel.setText("");
            return;
        }

        detailTitleLabel.setText(item.getName());
        detailInfoLabel.setText(item.getCategory().getDisplayName() + "  |  " + item.getStatus().getDisplayName()
                + "  |  " + item.getFormattedReportedAt());
        // Only the admin and the approved student get the ID from the server.
        setVisible(detailIdLabel, item.getPickupId() != null);
        detailIdLabel.setText("Item ID: " + item.getPickupId());
        detailLocationLabel.setText("Location: " + item.getLocation());
        detailReporterLabel.setText("Reported by: " + item.getReporter()
                + (admin ? ", " + item.getReporter().getEmail() : ""));
        detailSpecificLabel.setText(item.getSpecificDetails());
        detailDescriptionLabel.setText("Description: " + item.getDescription());
        updateStatusCombo.setValue(item.getStatus());

        if (admin) {
            long pending = item.getClaims().stream().filter(c -> c.getStatus() == ClaimStatus.PENDING).count();
            requestLabel.setText("Waiting requests: " + pending);
            // Found items open also without requests, so the admin can add a secret question.
            claimButton.setText("Review Requests");
            claimButton.setDisable(item.getClaims().isEmpty() && item.getStatus() != ItemStatus.FOUND);
        } else {
            // The server sends a student only their own requests.
            OwnershipClaim myRequest = item.getClaims().isEmpty() ? null : item.getClaims().get(item.getClaims().size() - 1);
            boolean waiting = myRequest != null && myRequest.getStatus() == ClaimStatus.PENDING;
            if (myRequest != null) {
                requestLabel.setText("Your request: " + myRequest.getStatus().getDisplayName());
                if (item.getPickupId() != null && item.getStatus() == ItemStatus.READY_FOR_PICKUP) {
                    requestLabel.setText("Your request is approved.\nItem ID: " + item.getPickupId()
                            + "\nTell it to the admin when you pick up the item.");
                }
            }
            boolean mine = item.getReporter().equals(session.getCurrentUser());
            claimButton.setText("This Is Mine");
            claimButton.setDisable(item.getStatus() != ItemStatus.FOUND || mine || waiting);
        }
    }

    private void setVisible(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    @FXML
    protected void onUpdateStatus() {
        Item selected = session.getSelectedItem();
        NetworkClient client = session.getNetworkClient();
        if (selected == null || selected.getStatus() == updateStatusCombo.getValue()) {
            return;
        }
        if (client != null && client.isConnected()) {
            client.sendStatusUpdate(selected.getId(), updateStatusCombo.getValue());
        } else {
            session.showAlert(Alert.AlertType.ERROR, "Disconnected", "Cannot update status while disconnected.");
        }
    }

    /**
     * The admin can delete every item; a student only their own lost report, for example after finding it.
     */
    @FXML
    protected void onDeleteItem() {
        Item selected = session.getSelectedItem();
        NetworkClient client = session.getNetworkClient();
        if (selected == null) {
            return;
        }
        if (client == null || !client.isConnected()) {
            session.showAlert(Alert.AlertType.ERROR, "Disconnected", "Cannot delete while disconnected.");
            return;
        }
        Alert question = new Alert(Alert.AlertType.CONFIRMATION,
                "Delete '" + selected.getName() + "' and all its requests? This cannot be undone.",
                ButtonType.YES, ButtonType.NO);
        question.setTitle("Delete Item");
        question.setHeaderText(null);
        if (question.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
            client.sendDeleteItem(selected.getId());
        }
    }

    @FXML
    protected void onOpenReportScreen() {
        session.navigateTo("report-item-view.fxml", "Report Item", 760, 620);
    }

    @FXML
    protected void onOpenClaimScreen() {
        session.navigateTo("claim-view.fxml", "Request — " + session.getSelectedItem().getName(), 760, 680);
    }

    @FXML
    protected void onOpenAnalyticsScreen() {
        session.navigateTo("analytics-view.fxml", "Statistics", 960, 640);
    }

    @FXML
    protected void onLogout() {
        session.shutdown();
        session.getItems().clear();
        session.getNotifications().clear();
        session.setSelectedItem(null);
        session.navigateTo("login-view.fxml", "Başkent Üniversitesi Lost & Found — Login", 640, 560);
    }
}
