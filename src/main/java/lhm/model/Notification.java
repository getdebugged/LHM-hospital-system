package lhm.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * An appointment confirmation sent to a client.
 * <p>
 * In this console implementation {@link #send()} writes the message to the
 * console; a production system would call an SMS or e-mail gateway here.
 */
public class Notification {

    private final String notificationId;
    private final Patient recipient;
    private final String message;
    private final String channel;
    private LocalDateTime sentDate;

    /**
     * @param notificationId unique id
     * @param recipient      the client
     * @param message        text of the message
     * @param channel        "SMS" or "EMAIL"
     */
    public Notification(String notificationId, Patient recipient, String message, String channel) {
        this.notificationId = Objects.requireNonNull(notificationId);
        this.recipient = Objects.requireNonNull(recipient);
        this.message = Objects.requireNonNull(message);
        this.channel = Objects.requireNonNull(channel);
    }

    /**
     * Sends the notification and records the time it was sent.
     *
     * @return {@code true} if the message was delivered
     */
    public boolean send() {
        if (recipient.getContactNumber() == null || recipient.getContactNumber().isBlank()) {
            return false;
        }
        sentDate = LocalDateTime.now();
        recipient.receiveNotification(this);
        System.out.println("      >> " + channel + " to " + recipient.getName()
                + " (" + recipient.getContactNumber() + "): " + message);
        return true;
    }

    public boolean isSent() {
        return sentDate != null;
    }

    public String getNotificationId() {
        return notificationId;
    }

    public Patient getRecipient() {
        return recipient;
    }

    public String getMessage() {
        return message;
    }

    public String getChannel() {
        return channel;
    }

    public LocalDateTime getSentDate() {
        return sentDate;
    }
}
