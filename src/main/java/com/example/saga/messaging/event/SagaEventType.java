package com.example.saga.messaging.event;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum SagaEventType {
    STOCK_RESERVED("StockReserved"),
    STOCK_RESERVATION_FAILED("StockReservationFailed"),
    PAYMENT_COMPLETED("PaymentCompleted"),
    PAYMENT_FAILED("PaymentFailed"),
    STOCK_RELEASED("StockReleased"),
    STOCK_RELEASE_FAILED("StockReleaseFailed"),
    ORDER_CONFIRMED("OrderConfirmed"),
    ORDER_CONFIRMATION_FAILED("OrderConfirmationFailed"),
    PAYMENT_REFUNDED("PaymentRefunded"),
    PAYMENT_REFUND_FAILED("PaymentRefundFailed");

    private static final Map<String, SagaEventType> BY_WIRE_NAME = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(SagaEventType::wireName, Function.identity()));

    private final String wireName;

    SagaEventType(String wireName) {
        this.wireName = wireName;
    }

    public String wireName() {
        return wireName;
    }

    public static SagaEventType fromWireName(String wireName) {
        SagaEventType type = BY_WIRE_NAME.get(wireName);
        if (type == null) {
            throw new IllegalArgumentException("Unsupported Saga event type: " + wireName);
        }
        return type;
    }
}
