package tn.health.portal.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.health.portal.model.AmbulanceDispatch;
import tn.health.portal.repo.AmbulanceRepository;
import tn.health.portal.repo.PatientRepository;
import tn.health.portal.web.Dtos.AmbulanceRequest;
import tn.health.portal.security.PortalAccessControl;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping(value = "/ambulances", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
@RequiredArgsConstructor
@Tag(name = "Ambulances")
public class AmbulanceController {

    private final AmbulanceRepository ambulances;
    private final PatientRepository patients;

    @GetMapping
    public List<AmbulanceDispatch> list(@RequestHeader(name = "X-User-Roles", required = false) String roles) {
        PortalAccessControl.requireStaff(roles);
        return ambulances.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Déclencher l'envoi d'une ambulance au domicile du patient")
    public AmbulanceDispatch dispatch(@RequestBody AmbulanceRequest req,
                                      @RequestHeader(name = "X-User-Roles", required = false) String roles) {
        PortalAccessControl.requireStaff(roles);
        var patient = patients.findById(req.patientId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient introuvable : " + req.patientId()));
        AmbulanceDispatch d = new AmbulanceDispatch();
        d.setPatientId(patient.getId());
        d.setAdresse(patient.getAdresse());
        d.setMotif(req.motif());
        d.setStatus("DISPATCHED");
        d.setCreatedAt(LocalDateTime.now());
        return ambulances.save(d);
    }
}
