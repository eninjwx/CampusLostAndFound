package com.campus.lostandfound.network;

/**
 * Protocol message types exchanged between clients and the central server.
 */
public enum MessageType {
    LOGIN,
    LOGIN_SUCCESS,
    LOGIN_FAILED,
    SYNC_ALL,
    ALL_ITEMS_RESPONSE,
    REPORT_ITEM,
    UPDATE_STATUS,
    SUBMIT_CLAIM,
    CLAIM_ACCEPTED,
    CLAIM_REFUSED,
    APPROVE_CLAIM,
    REJECT_CLAIM,
    COMPLETE_HANDOVER,
    SET_QUESTION,
    DELETE_ITEM,
    ITEM_ADDED,
    ITEM_UPDATED,
    ITEM_DELETED,
    NOTIFICATION,
    ERROR
}
