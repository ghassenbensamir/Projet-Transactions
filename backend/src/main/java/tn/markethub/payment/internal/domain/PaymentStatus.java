package tn.markethub.payment.internal.domain;

public enum PaymentStatus {
    CREATED,
    PENDING,
    SUCCEEDED,
    FAILED,
    CANCELLED,
    REFUNDED,
    AUTHORIZED,
    CAPTURED,
    RELEASED
}

