package lhm.service;

import lhm.model.Notification;
import lhm.model.Patient;

/**
 * Provided interface of the NotificationService component.
 * Covers scenario step 6 (Send Notification).
 */
public interface INotificationService {

    /**
     * Creates and sends a notification to a client.
     *
     * @param patient the recipient
     * @param message the text to send
     * @param channel "SMS" or "EMAIL"
     * @return the notification, whose {@code isSent()} shows whether delivery worked
     */
    Notification send(Patient patient, String message, String channel);
}
