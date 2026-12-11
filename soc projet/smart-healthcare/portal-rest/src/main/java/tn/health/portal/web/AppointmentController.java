package tn.health.portal.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import tn.health.portal.model.Appointment;
import tn.health.portal.repo.AppointmentRepository;
import tn.health.portal.service.AppointmentService;
import tn.health.portal.web.Dtos.*;
import tn.health.portal.security.PortalAccessControl;

import java.util.List;

@RestController
@RequestMapping(value = "/appointments", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
@RequiredArgsConstructor
@Tag(name = "Rendez-vous", description = "CRUD des rendez-vous médicaux")
public class AppointmentController {

    private final AppointmentService service;
    private final AppointmentRepository repository;

    @GetMapping
    @Operation(summary = "Rendez-vous d'un patient (ou tous si patientId absent)")
    public List<Appointment> list(@RequestParam(required = false) String patientId,
                                  @RequestHeader(name = "X-User-Roles", required = false) String roles,
                                  @RequestHeader(name = "X-Patient-Id", required = false) String tokenPatientId) {
        if (PortalAccessControl.isPatient(roles)) {
            if (patientId == null) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN, "Forbidden");
            PortalAccessControl.requirePatient(roles, tokenPatientId, patientId);
        }
        return patientId == null ? repository.findAll() : repository.findByPatientIdOrderByDateTime(patientId);
    }

    @GetMapping("/{id}")
    public Appointment get(@PathVariable Long id,
                           @RequestHeader(name = "X-User-Roles", required = false) String roles,
                           @RequestHeader(name = "X-Patient-Id", required = false) String tokenPatientId) {
        Appointment appointment = service.get(id);
        PortalAccessControl.requirePatient(roles, tokenPatientId, appointment.getPatientId());
        return appointment;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Prendre un rendez-vous sur un créneau disponible")
    public Appointment create(@RequestBody BookingRequest req,
                              @RequestHeader(name = "X-User-Roles", required = false) String roles,
                              @RequestHeader(name = "X-Patient-Id", required = false) String tokenPatientId) {
        PortalAccessControl.requirePatient(roles, tokenPatientId, req.patientId());
        return service.book(req.patientId(), req.slotId(), req.motif(), false);
    }

    @PostMapping("/urgent")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Réserver automatiquement un créneau d'urgence (utilisé par l'orchestrateur)")
    public Appointment urgent(@RequestBody UrgentRequest req,
                              @RequestHeader(name = "X-User-Roles", required = false) String roles) {
        PortalAccessControl.requireStaff(roles);
        return service.bookUrgent(req.patientId(), req.motif());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un rendez-vous (nouveau créneau et/ou motif)")
    public Appointment update(@PathVariable Long id, @RequestBody UpdateAppointmentRequest req,
                              @RequestHeader(name = "X-User-Roles", required = false) String roles,
                              @RequestHeader(name = "X-Patient-Id", required = false) String tokenPatientId) {
        PortalAccessControl.requirePatient(roles, tokenPatientId, service.get(id).getPatientId());
        return service.update(id, req.slotId(), req.motif());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Annuler un rendez-vous (libère le créneau)")
    public void cancel(@PathVariable Long id,
                       @RequestHeader(name = "X-User-Roles", required = false) String roles,
                       @RequestHeader(name = "X-Patient-Id", required = false) String tokenPatientId) {
        PortalAccessControl.requirePatient(roles, tokenPatientId, service.get(id).getPatientId());
        service.cancel(id);
    }
}
