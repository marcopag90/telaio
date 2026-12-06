package com.paganbit.telaio.showcase.dal.notification;

/**
 * The delivery channel of a {@link Notification}.
 */
public enum NotificationChannel {
    /**
     * Email.
     */
    EMAIL,
    /**
     * Text message.
     */
    SMS,
    /**
     * Webhook call.
     */
    WEBHOOK
}
