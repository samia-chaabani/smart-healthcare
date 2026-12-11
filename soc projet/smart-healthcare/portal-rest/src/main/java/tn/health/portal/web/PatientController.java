package tn.health.portal.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.health.portal.model.Patient;
import tn.health.portal.model.Prescription;
import tn.health.portal.repo.PatientRepository;
import tn.health.portal.repo.PrescriptionRepository;
import tn.health.portal.security.PortalAccessControl;

import java.util.List;

@RestController
@RequestMapping(value = "/patients", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
@RequiredArgsConstructor
@Tag(name = "Patients", description = "Profil patient et ordonnances")
public class PatientController {

    private final PatientRepository patients;
    private final PrescriptionRepository prescriptions;

    @GetMapping
    @Operation(summary = "Liste des patients")
    public List<Patient> list(@RequestHeader(name = "X-User-Roles", required = false) String roles) {
        PortalAccessControl.requirePatientListingRole(roles);
        return patients.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Profil d'un patient")
    public Patient get(@PathVariable String id,
                       @RequestHeader(name = "X-User-Roles", required = false) String roles,
                       @RequestHeader(name = "X-Patient-Id", required = false) String tokenPatientId) {
        PortalAccessControl.requirePatient(roles, tokenPatientId, id);
        return patients.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient introuvable : " + id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Mise à jour du profil et des coordonnées")
    public Patient update(@PathVariable String id, @RequestBody Patient body,
                          @RequestHeader(name = "X-User-Roles", required = false) String roles,
                          @RequestHeader(name = "X-Patient-Id", required = false) String tokenPatientId) {
        PortalAccessControl.requirePatient(roles, tokenPatientId, id);
        Patient p = patients.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient introuvable"));
        if (body.getEmail() != null) p.setEmail(body.getEmail());
        if (body.getTelephone() != null) p.setTelephone(body.getTelephone());
        if (body.getAdresse() != null) p.setAdresse(body.getAdresse());
        if (roles == null || !PortalAccessControl.isPatient(roles)) {
            if (body.getNom() != null) p.setNom(body.getNom());
            if (body.getPrenom() != null) p.setPrenom(body.getPrenom());
        }
        return patients.save(p);
    }

    @GetMapping("/{id}/prescriptions")
    @Operation(summary = "Historique des prescriptions et ordonnances")
    public List<Prescription> prescriptions(@PathVariable String id,
                                             @RequestHeader(name = "X-User-Roles", required = false) String roles,
                                             @RequestHeader(name = "X-Patient-Id", required = false) String tokenPatientId) {
        PortalAccessControl.requirePatient(roles, tokenPatientId, id);
        get(id, roles, tokenPatientId);
        return prescriptions.findByPatientIdOrderByDateDesc(id);
    }
}
