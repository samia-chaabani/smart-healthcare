package tn.health.dashboard.web;

import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.health.dashboard.model.Models.*;
import tn.health.dashboard.service.DashboardService;

import java.util.List;

@Controller
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    // ------------------------------------------------------------------ Queries

    @QueryMapping
    public List<Patient> patients(@Argument("service") String serviceName, @Argument String pathologie, @Argument String risk,
                                  @ContextValue(name = "userRoles", required = false) String roles,
                                  @ContextValue(name = "patientId", required = false) String patientId) {
        if (hasRole(roles, "PATIENT")) {
            Patient patient = service.patient(patientId);
            return patient == null ? List.of() : List.of(patient);
        }
        requireStaff(roles);
        return this.service.patients(serviceName, pathologie, risk);
    }

    @QueryMapping
    public Patient patientById(@Argument String id,
                               @ContextValue(name = "userRoles", required = false) String roles,
                               @ContextValue(name = "patientId", required = false) String patientId) {
        requirePatientAccess(roles, patientId, id);
        return service.patient(id);
    }

    @QueryMapping
    public List<CareEvent> careHistory(@Argument String patientId, @Argument Integer limit, @Argument String type,
                                       @ContextValue(name = "userRoles", required = false) String roles,
                                       @ContextValue(name = "patientId", required = false) String tokenPatientId) {
        requirePatientAccess(roles, tokenPatientId, patientId);
        return service.history(patientId, limit, type);
    }

    @QueryMapping
    public List<Intervention> interventions(@ContextValue(name = "userRoles", required = false) String roles) {
        requireStaff(roles);
        return service.interventions();
    }

    @QueryMapping
    public Intervention intervention(@Argument String id,
                                     @ContextValue(name = "userRoles", required = false) String roles) {
        requireStaff(roles);
        return service.intervention(id);
    }

    // ------------------------------------------------------------------ Champs imbriqués (chargés uniquement si demandés)

    @SchemaMapping(typeName = "Patient")
    public List<VitalSign> vitals(Patient p, @Argument Integer last) {
        return service.latestVitals(p.id(), last == null ? 1 : last);
    }

    @SchemaMapping(typeName = "Patient")
    public List<Alert> alerts(Patient p, @Argument Integer last) {
        return service.alerts(p.id(), last == null ? 5 : last);
    }

    @SchemaMapping(typeName = "Patient")
    public List<Medication> treatment(Patient p) {
        return service.treatment(p.id());
    }

    @SchemaMapping(typeName = "Patient", field = "history")
    public List<CareEvent> patientHistory(Patient p, @Argument Integer limit) {
        return service.history(p.id(), limit == null ? 5 : limit, null);
    }

    @SchemaMapping(typeName = "Intervention")
    public Patient patient(Intervention i) {
        return service.patient(i.patientId());
    }

    @SchemaMapping(typeName = "Intervention")
    public Alert alert(Intervention i) {
        return service.alert(i.alertId());
    }

    @SchemaMapping(typeName = "Intervention")
    public VitalSign latestVitals(Intervention i) {
        List<VitalSign> v = service.latestVitals(i.patientId(), 1);
        return v.isEmpty() ? null : v.get(0);
    }

    @SchemaMapping(typeName = "Intervention")
    public List<Medication> treatment(Intervention i) {
        return service.treatment(i.patientId());
    }

    // ------------------------------------------------------------------ Mutations

    @MutationMapping
    public Alert recordAlert(@Argument AlertInput input,
                             @ContextValue(name = "userRoles", required = false) String roles) {
        requireStaff(roles);
        return service.recordAlert(input);
    }

    @MutationMapping
    public Intervention createIntervention(@Argument InterventionInput input,
                                           @ContextValue(name = "userRoles", required = false) String roles) {
        requireStaff(roles);
        return service.createIntervention(input);
    }

    private static void requirePatientAccess(String roles, String tokenPatientId, String requestedPatientId) {
        if (hasRole(roles, "PATIENT") && !java.util.Objects.equals(tokenPatientId, requestedPatientId)) {
            throw forbidden();
        }
        if (!hasRole(roles, "PATIENT")) requireStaff(roles);
    }

    private static void requireStaff(String roles) {
        if (hasRole(roles, "PATIENT")) throw forbidden();
        if (!hasRole(roles, "PRATICIEN") && !hasRole(roles, "ADMIN") && !hasRole(roles, "SYSTEM")) {
            throw forbidden();
        }
    }

    private static boolean hasRole(String roles, String expected) {
        if (roles == null) return false;
        return java.util.Arrays.stream(roles.split(",")).map(String::trim).anyMatch(expected::equals);
    }

    private static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Forbidden");
    }
}
