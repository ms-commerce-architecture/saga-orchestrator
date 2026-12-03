package com.example.saga.messaging.command;

public enum CommandType {
    RESERVE_STOCK("ReserveStock"),
    RELEASE_STOCK("ReleaseStock"),
    PROCESS_PAYMENT("ProcessPayment"),
    CONFIRM_ORDER("ConfirmOrder"),
    REJECT_ORDER("RejectOrder"),
    REFUND_OR_VOID_PAYMENT("RefundOrVoidPayment");

    private final String wireName;
    CommandType(String wireName) {
        this.wireName = wireName;
    }
    public String getWireName() {
        return wireName;
    }

}
