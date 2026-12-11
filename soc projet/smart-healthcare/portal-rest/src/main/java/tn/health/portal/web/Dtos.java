package tn.health.portal.web;

/** Corps de requêtes de l'API. */
public final class Dtos {
    private Dtos() {}

    public record BookingRequest(String patientId, Long slotId, String motif) {}
    public record UpdateAppointmentRequest(Long slotId, String motif) {}
    public record UrgentRequest(String patientId, String motif) {}
    public record AmbulanceRequest(String patientId, String motif) {}
}
