package com.campus.lostandfound.ui;

import com.campus.lostandfound.exception.InvalidItemDataException;
import com.campus.lostandfound.model.ClaimStatus;
import com.campus.lostandfound.model.FoundItem;
import com.campus.lostandfound.model.Item;
import com.campus.lostandfound.model.ItemStatus;
import com.campus.lostandfound.model.OwnershipClaim;
import com.campus.lostandfound.network.NetworkClient;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Request screen. A student writes a request here; the admin compares the proof
 * with the item details and approves or rejects it.
 */
public class ClaimController {

    @FXML
    private Label itemTitleLabel;
    @FXML
    private Label itemMetaLabel;

    // Admin part
    @FXML
    private VBox adminBox;
    @FXML
    private Label itemDetailsLabel;
    @FXML
    private HBox questionEditBox;
    @FXML
    private TextField newQuestionField;
    @FXML
    private TextField correctAnswerField;
    @FXML
    private ListView<OwnershipClaim> claimsListView;
    @FXML
    private Label selectedClaimDetailLabel;
    @FXML
    private Button approveClaimButton;
    @FXML
    private Button rejectClaimButton;
    @FXML
    private HBox handoverBox;
    @FXML
    private Label pickupStudentLabel;
    @FXML
    private TextField pickupIdField;
    @FXML
    private Label adminMessageLabel;

    // Student part
    @FXML
    private VBox requestBox;
    @FXML
    private TextArea proofArea;
    @FXML
    private VBox questionBox;
    @FXML
    private Label questionLabel;
    @FXML
    private TextField answerField;
    @FXML
    private TextField contactNoteField;
    @FXML
    private Label claimErrorLabel;
    @FXML
    private Button submitClaimButton;

    private final AppSession session = AppSession.getInstance();
    private boolean waitingForAnswer = false;

    @FXML
    public void initialize() {
        adminBox.setVisible(session.isAdmin());
        adminBox.setManaged(session.isAdmin());
        requestBox.setVisible(!session.isAdmin());
        requestBox.setManaged(!session.isAdmin());

        adminMessageLabel.textProperty().bind(Bindings.stringValueAt(session.getNotifications(), 0));
        claimsListView.getSelectionModel().selectedItemProperty().addListener((obs, oldC, newC) -> showClaim(newC));
        if (session.getSelectedItem() instanceof FoundItem found) {
            newQuestionField.setText(found.getSecretQuestion());
            correctAnswerField.setText(found.getSecretAnswer());
        }
        refreshView();
        claimsListView.getSelectionModel().selectFirst();

        // Listen for real-time item updates pushed by the server
        session.setOnItemsChanged(this::refreshView);
    }

    private void refreshView() {
        Item item = session.getSelectedItem();
        if (item == null) {
            itemTitleLabel.setText("This item was deleted");
            itemMetaLabel.setText("Go back to the list.");
            adminBox.setDisable(true);
            requestBox.setDisable(true);
            return;
        }
        itemTitleLabel.setText(item.getName());
        itemMetaLabel.setText(item.getCategory().getDisplayName() + "  |  " + item.getStatus().getDisplayName());
        String question = item instanceof FoundItem found ? found.getSecretQuestion() : null;
        if (session.isAdmin()) {
            itemDetailsLabel.setText("Item ID: " + item.getPickupId()
                    + "\nDescription: " + item.getDescription()
                    + "\nLocation: " + item.getLocation()
                    + "\n" + item.getSpecificDetails()
                    + "\nReported by: " + item.getReporter() + ", " + item.getReporter().getEmail());
            // Waiting requests already answered the current question, so it cannot change now.
            boolean waitingRequest = item.getClaims().stream().anyMatch(c -> c.getStatus() == ClaimStatus.PENDING);
            questionEditBox.setVisible(item instanceof FoundItem);
            questionEditBox.setManaged(item instanceof FoundItem);
            questionEditBox.setDisable(waitingRequest || item.getStatus() != ItemStatus.FOUND);
            OwnershipClaim approved = item.getApprovedClaim();
            boolean ready = item.getStatus() == ItemStatus.READY_FOR_PICKUP && approved != null;
            handoverBox.setVisible(ready);
            handoverBox.setManaged(ready);
            pickupStudentLabel.setText(ready ? "Hand over to: " + approved.getClaimant() : "");
            int selected = claimsListView.getSelectionModel().getSelectedIndex();
            claimsListView.getItems().setAll(item.getClaims());
            claimsListView.getSelectionModel().select(selected);
            showClaim(claimsListView.getSelectionModel().getSelectedItem());
        } else {
            questionBox.setVisible(question != null);
            questionBox.setManaged(question != null);
            questionLabel.setText("Secret question: " + question);
            boolean pending = item.getClaims().stream().anyMatch(c -> c.getStatus() == ClaimStatus.PENDING);
            submitClaimButton.setDisable(waitingForAnswer || pending || item.getStatus() != ItemStatus.FOUND);
        }
    }

    private void showClaim(OwnershipClaim claim) {
        boolean pending = claim != null && claim.getStatus() == ClaimStatus.PENDING;
        approveClaimButton.setDisable(!pending);
        rejectClaimButton.setDisable(!pending);
        if (claim == null) {
            selectedClaimDetailLabel.setText("Select a request.");
            return;
        }
        selectedClaimDetailLabel.setText("Student: " + claim.getClaimant() + ", " + claim.getClaimant().getEmail()
                + "\nProof: " + claim.getProofDescription()
                + answerText(claim)
                + "\nContact: " + (claim.getContactNote().isEmpty() ? "-" : claim.getContactNote())
                + "\nOwn lost report: " + findLostReport(claim));
    }

    /**
     * Compares the answer with the correct one. This is only a hint; the admin decides.
     */
    private String answerText(OwnershipClaim claim) {
        if (!(session.getSelectedItem() instanceof FoundItem found) || found.getSecretQuestion() == null) {
            return "";
        }
        boolean correct = claim.getQuestionAnswer().equalsIgnoreCase(found.getSecretAnswer());
        return "\nAnswer: " + claim.getQuestionAnswer() + (correct ? "  (correct)" : "  (different from the correct answer)");
    }

    /**
     * Helps the admin to spot a fake request: did this student report such an item as lost?
     */
    private String findLostReport(OwnershipClaim claim) {
        for (Item item : session.getItems()) {
            if (item.getReportType().equals("LOST")
                    && item.getReporter().equals(claim.getClaimant())
                    && item.getCategory() == session.getSelectedItem().getCategory()) {
                return item.getName() + " - " + item.getDescription();
            }
        }
        return "none in this category";
    }

    @FXML
    protected void onSubmitClaim() {
        claimErrorLabel.setText("");
        Item item = session.getSelectedItem();
        if (item == null) {
            return;
        }
        try {
            OwnershipClaim claim = new OwnershipClaim(
                    item.getId(),
                    session.getCurrentUser(),
                    proofArea.getText(),
                    contactNoteField.getText(),
                    answerField.getText()
            );
            NetworkClient client = session.getNetworkClient();
            if (client == null || !client.isConnected()) {
                claimErrorLabel.setText("Disconnected from server.");
                return;
            }
            client.setOnClaimAccepted(() -> {
                setWaitingForAnswer(false);
                proofArea.clear();
                contactNoteField.clear();
                answerField.clear();
                session.showAlert(Alert.AlertType.INFORMATION, "Request Sent",
                        "The server saved your request. An admin will review it.");
            });
            client.setOnClaimRefused(reason -> {
                setWaitingForAnswer(false);
                claimErrorLabel.setText(reason);
            });
            setWaitingForAnswer(true);
            client.sendOwnershipClaim(item.getId(), claim);
        } catch (InvalidItemDataException ex) {
            claimErrorLabel.setText(ex.getMessage());
        }
    }

    private void setWaitingForAnswer(boolean waiting) {
        waitingForAnswer = waiting;
        refreshView();
    }

    @FXML
    protected void onApproveClaim() {
        OwnershipClaim selected = claimsListView.getSelectionModel().getSelectedItem();
        if (selected != null) {
            session.getNetworkClient().sendApproveClaim(selected.getItemId(), selected.getClaimId());
        }
    }

    @FXML
    protected void onRejectClaim() {
        OwnershipClaim selected = claimsListView.getSelectionModel().getSelectedItem();
        if (selected != null) {
            session.getNetworkClient().sendRejectClaim(selected.getItemId(), selected.getClaimId());
        }
    }

    @FXML
    protected void onSaveQuestion() {
        Item item = session.getSelectedItem();
        if (item != null) {
            session.getNetworkClient().sendSecretQuestion(item.getId(),
                    newQuestionField.getText(), correctAnswerField.getText());
        }
    }

    @FXML
    protected void onHandOver() {
        Item item = session.getSelectedItem();
        // The claim shown on the screen is sent too, so the item cannot go to another student by mistake.
        if (item != null && item.getApprovedClaim() != null) {
            session.getNetworkClient().sendHandover(item.getId(), item.getApprovedClaim().getClaimId(),
                    pickupIdField.getText().trim());
            pickupIdField.clear();
        }
    }

    @FXML
    protected void onBack() {
        session.openDashboard();
    }
}
