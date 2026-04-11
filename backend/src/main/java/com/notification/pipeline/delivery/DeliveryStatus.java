package com.notification.pipeline.delivery;

public enum DeliveryStatus {
    PENDING,
    PROCESSING,
    SENT,
    FAILED,
    RETRY,
    SKIPPED,
    DELAYED,
    DISCARDED
}
