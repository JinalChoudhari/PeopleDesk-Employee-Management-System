package com.peopledesk.notification;

/**
 * Outcome of one SMS/email attempt.
 * status: SUBMITTED (provider accepted it), MOCK (test mode, nothing sent) or FAILED.
 * "Delivered" is not reported because that needs provider webhooks.
 */
public record DeliveryResult(String status, String response) {
}
