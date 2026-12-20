package lhm.system;

import lhm.model.Notification;
import lhm.model.Patient;
import lhm.model.TreatmentCourse;
import lhm.report.HistoryReport;

/**
 * The result of running UC-01 once. On failure (alternative flow D3) the
 * report is {@code null} and the course is cancelled.
 *
 * @param successful   whether the use case ended in success
 * @param message      a short explanation of the result
 * @param patient      the client (found or newly registered)
 * @param course       the treatment course created for the request
 * @param notification the message sent to the client
 * @param report       the printed history report, or {@code null} on failure
 */
public record AppointmentOutcome(boolean successful, String message, Patient patient,
                                 TreatmentCourse course, Notification notification,
                                 HistoryReport report) {

    static AppointmentOutcome success(Patient patient, TreatmentCourse course, Notification notification,
                                      HistoryReport report) {
        return new AppointmentOutcome(true, "Appointment processed and history printed", patient, course,
                notification, report);
    }

    static AppointmentOutcome failure(String message, Patient patient, TreatmentCourse course,
                                      Notification notification) {
        return new AppointmentOutcome(false, message, patient, course, notification, null);
    }
}
