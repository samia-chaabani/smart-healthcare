package tn.health.soap.endpoint;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.ws.context.MessageContext;
import org.springframework.ws.transport.context.TransportContext;
import org.springframework.ws.transport.context.TransportContextHolder;
import org.springframework.ws.transport.http.HttpServletConnection;
import tn.health.soap.model.Messages.*;
import tn.health.soap.service.CnamService;

import static tn.health.soap.WebServiceConfig.NS;

@Endpoint
@RequiredArgsConstructor
@Slf4j
public class PatientRecordEndpoint {

    private final CnamService service;

    @PayloadRoot(namespace = NS, localPart = "verifierDroitsCNAMRequest")
    @ResponsePayload
    public VerifierDroitsResponse verifierDroitsCNAM(@RequestPayload VerifierDroitsRequest req, MessageContext context) {
        authorize(context, req.getPatientId(), true);
        return service.verifier(req.getPatientId(), req.getCodeVignetteCNAM(), req.getCodeActe());
    }

    @PayloadRoot(namespace = NS, localPart = "emettreFeuilleDeSoinsRequest")
    @ResponsePayload
    public EmettreFeuilleResponse emettreFeuilleDeSoins(@RequestPayload EmettreFeuilleRequest req, MessageContext context) {
        authorize(context, req.getPatientId(), false);
        var transport = TransportContextHolder.getTransportContext();
        var request = ((HttpServletConnection) transport.getConnection()).getHttpServletRequest();
        log.info("audit.care-sheet.issued user={} patientId={} at={}",
                request.getHeader("X-User-Id"), req.getPatientId(), java.time.Instant.now());
        return service.emettre(req.getPatientId(), req.getCodeActe(), req.getMedecinId(), req.getDateActe());
    }

    @PayloadRoot(namespace = NS, localPart = "consulterHistoriqueRequest")
    @ResponsePayload
    public ConsulterHistoriqueResponse consulterHistorique(@RequestPayload ConsulterHistoriqueRequest req, MessageContext context) {
        authorize(context, req.getPatientId(), true);
        return service.historique(req.getPatientId());
    }

    @PayloadRoot(namespace = NS, localPart = "comparerGarantiesRequest")
    @ResponsePayload
    public ComparerGarantiesResponse comparerGaranties(@RequestPayload ComparerGarantiesRequest req, MessageContext context) {
        authorize(context, req.getPatientId(), true);
        return service.comparer(req.getPatientId(), req.getCodeActeA(), req.getCodeActeB());
    }

    private static void authorize(MessageContext context, String requestedPatientId, boolean readOnly) {
        TransportContext transport = TransportContextHolder.getTransportContext();
        if (transport == null || !(transport.getConnection() instanceof HttpServletConnection connection)) {
            throw forbidden();
        }
        var request = connection.getHttpServletRequest();
        String roles = request.getHeader("X-User-Roles");
        if (roles == null || roles.isBlank()) {
            log.info("audit.patient-record.access user=orchestrator patientId={} at={}",
                    requestedPatientId, java.time.Instant.now());
            return;
        }
        boolean patient = java.util.Arrays.stream(roles.split(",")).map(String::trim).anyMatch("PATIENT"::equals);
        if (patient) {
            if (!readOnly || !java.util.Objects.equals(request.getHeader("X-Patient-Id"), requestedPatientId)) {
                log.warn("audit.access.denied user={} patientId={} at={}",
                        request.getHeader("X-User-Id"), requestedPatientId, java.time.Instant.now());
                throw forbidden();
            }
            log.info("audit.patient-record.access user={} patientId={} at={}",
                    request.getHeader("X-User-Id"), requestedPatientId, java.time.Instant.now());
            return;
        }
        boolean staff = java.util.Arrays.stream(roles.split(",")).map(String::trim)
                .anyMatch(role -> "PRATICIEN".equals(role) || "ADMIN".equals(role));
        if (!staff) {
            log.warn("audit.access.denied user={} patientId={} at={}",
                    request.getHeader("X-User-Id"), requestedPatientId, java.time.Instant.now());
            throw forbidden();
        }
        log.info("audit.patient-record.access user={} patientId={} at={}",
                request.getHeader("X-User-Id"), requestedPatientId, java.time.Instant.now());
    }

    private static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Forbidden");
    }
}
