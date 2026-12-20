package lhm.service;

import lhm.model.Notification;
import lhm.model.Patient;
import lhm.util.IdGenerator;

import java.util.Objects;

/** Implementation of {@link INotificationService} that sends through {@link Notification#send()}. */
public class NotificationService implements INotificationService {

    private final IdGenerator ids;

    public NotificationService(IdGenerator ids) {
        this.ids = Objects.requireNonNull(ids);
    }

    @Override
    public Notification send(Patient patient, String message, String channel) {
        Notification notification = new Notification(ids.next("N"), patient, message, channel);
        notification.send();
        return notification;
    }
}
