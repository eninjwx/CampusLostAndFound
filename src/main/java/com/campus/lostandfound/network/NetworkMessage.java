package com.campus.lostandfound.network;

import com.campus.lostandfound.model.Item;
import com.campus.lostandfound.model.ItemStatus;
import com.campus.lostandfound.model.OwnershipClaim;
import com.campus.lostandfound.model.User;
import com.campus.lostandfound.model.UserRole;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Serializable network packet used for client-server data exchange.
 */
public class NetworkMessage implements Serializable {
    private static final long serialVersionUID = 1L;

    private final MessageType type;
    private final LocalDateTime timestamp = LocalDateTime.now();
    private String senderName;
    private String itemId;
    private String claimId;
    private String pickupId;
    private String secretQuestion;
    private String secretAnswer;
    private ItemStatus status;
    private Item item;
    private OwnershipClaim claim;
    private List<Item> items;
    private String message;

    // Only used by LOGIN
    private String studentId;
    private String password;
    private boolean adminLogin;

    // Only used by LOGIN_SUCCESS
    private User user;
    private UserRole role;

    public NetworkMessage(MessageType type) {
        this.type = type;
    }

    public static NetworkMessage login(String studentId, String password, boolean adminLogin) {
        NetworkMessage msg = new NetworkMessage(MessageType.LOGIN);
        msg.studentId = studentId;
        msg.password = password;
        msg.adminLogin = adminLogin;
        return msg;
    }

    public static NetworkMessage loginSuccess(User user, UserRole role) {
        NetworkMessage msg = new NetworkMessage(MessageType.LOGIN_SUCCESS);
        msg.user = user;
        msg.role = role;
        return msg;
    }

    public static NetworkMessage loginFailed(String reason) {
        NetworkMessage msg = new NetworkMessage(MessageType.LOGIN_FAILED);
        msg.setMessage(reason);
        return msg;
    }

    public static NetworkMessage syncAll(String senderName) {
        NetworkMessage msg = new NetworkMessage(MessageType.SYNC_ALL);
        msg.setSenderName(senderName);
        return msg;
    }

    public static NetworkMessage allItemsResponse(List<Item> items) {
        NetworkMessage msg = new NetworkMessage(MessageType.ALL_ITEMS_RESPONSE);
        msg.setItems(items);
        return msg;
    }

    public static NetworkMessage reportItem(String senderName, Item item) {
        NetworkMessage msg = new NetworkMessage(MessageType.REPORT_ITEM);
        msg.setSenderName(senderName);
        msg.setItem(item);
        return msg;
    }

    public static NetworkMessage updateStatus(String senderName, String itemId, ItemStatus status) {
        NetworkMessage msg = new NetworkMessage(MessageType.UPDATE_STATUS);
        msg.setSenderName(senderName);
        msg.setItemId(itemId);
        msg.setStatus(status);
        return msg;
    }

    public static NetworkMessage submitClaim(String senderName, String itemId, OwnershipClaim claim) {
        NetworkMessage msg = new NetworkMessage(MessageType.SUBMIT_CLAIM);
        msg.setSenderName(senderName);
        msg.setItemId(itemId);
        msg.setClaim(claim);
        return msg;
    }

    /**
     * The server saved the claim; it now waits for an admin.
     */
    public static NetworkMessage claimAccepted(String itemId) {
        NetworkMessage msg = new NetworkMessage(MessageType.CLAIM_ACCEPTED);
        msg.setItemId(itemId);
        return msg;
    }

    /**
     * The server did not save the claim. Not the same as an admin rejecting a saved claim.
     */
    public static NetworkMessage claimRefused(String itemId, String reason) {
        NetworkMessage msg = new NetworkMessage(MessageType.CLAIM_REFUSED);
        msg.setItemId(itemId);
        msg.setMessage(reason);
        return msg;
    }

    public static NetworkMessage approveClaim(String senderName, String itemId, String claimId) {
        NetworkMessage msg = new NetworkMessage(MessageType.APPROVE_CLAIM);
        msg.setSenderName(senderName);
        msg.setItemId(itemId);
        msg.setClaimId(claimId);
        return msg;
    }

    public static NetworkMessage rejectClaim(String senderName, String itemId, String claimId) {
        NetworkMessage msg = new NetworkMessage(MessageType.REJECT_CLAIM);
        msg.setSenderName(senderName);
        msg.setItemId(itemId);
        msg.setClaimId(claimId);
        return msg;
    }

    public static NetworkMessage setQuestion(String senderName, String itemId, String question, String answer) {
        NetworkMessage msg = new NetworkMessage(MessageType.SET_QUESTION);
        msg.setSenderName(senderName);
        msg.setItemId(itemId);
        msg.secretQuestion = question;
        msg.secretAnswer = answer;
        return msg;
    }

    public static NetworkMessage completeHandover(String senderName, String itemId, String claimId, String pickupId) {
        NetworkMessage msg = new NetworkMessage(MessageType.COMPLETE_HANDOVER);
        msg.setSenderName(senderName);
        msg.setItemId(itemId);
        msg.setClaimId(claimId);
        msg.pickupId = pickupId;
        return msg;
    }

    public static NetworkMessage deleteItem(String senderName, String itemId) {
        NetworkMessage msg = new NetworkMessage(MessageType.DELETE_ITEM);
        msg.setSenderName(senderName);
        msg.setItemId(itemId);
        return msg;
    }

    public static NetworkMessage itemDeleted(String itemId, String info) {
        NetworkMessage msg = new NetworkMessage(MessageType.ITEM_DELETED);
        msg.setItemId(itemId);
        msg.setMessage(info);
        return msg;
    }

    public static NetworkMessage itemBroadcast(MessageType type, Item item, String info) {
        NetworkMessage msg = new NetworkMessage(type);
        msg.setItem(item);
        msg.setMessage(info);
        return msg;
    }

    public static NetworkMessage notification(String text) {
        NetworkMessage msg = new NetworkMessage(MessageType.NOTIFICATION);
        msg.setMessage(text);
        return msg;
    }

    public static NetworkMessage error(String errorText) {
        NetworkMessage msg = new NetworkMessage(MessageType.ERROR);
        msg.setMessage(errorText);
        return msg;
    }

    public MessageType getType() {
        return type;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public String getStudentId() {
        return studentId;
    }

    public String getPassword() {
        return password;
    }

    public boolean isAdminLogin() {
        return adminLogin;
    }

    public User getUser() {
        return user;
    }

    public UserRole getRole() {
        return role;
    }

    public String getSenderName() {
        return senderName;
    }

    public void setSenderName(String senderName) {
        this.senderName = senderName;
    }

    public String getItemId() {
        return itemId;
    }

    public void setItemId(String itemId) {
        this.itemId = itemId;
    }

    public String getClaimId() {
        return claimId;
    }

    public void setClaimId(String claimId) {
        this.claimId = claimId;
    }

    public String getSecretQuestion() {
        return secretQuestion;
    }

    public String getSecretAnswer() {
        return secretAnswer;
    }

    public String getPickupId() {
        return pickupId;
    }

    public ItemStatus getStatus() {
        return status;
    }

    public void setStatus(ItemStatus status) {
        this.status = status;
    }

    public Item getItem() {
        return item;
    }

    public void setItem(Item item) {
        this.item = item;
    }

    public OwnershipClaim getClaim() {
        return claim;
    }

    public void setClaim(OwnershipClaim claim) {
        this.claim = claim;
    }

    public List<Item> getItems() {
        return items;
    }

    public void setItems(List<Item> items) {
        this.items = items;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
