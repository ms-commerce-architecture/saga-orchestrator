package com.example.saga.domain.Enum;

public enum SagaStep {
    RESERVE_STOCK,
    PROCESS_PAYMENT,
    CONFIRM_ORDER,
    RELEASE_STOCK,
    RETRY_RELEASE_STOCK,
    PAYMENT_RECONCILIATION_REQUIRED,
    COMPLETED
}
