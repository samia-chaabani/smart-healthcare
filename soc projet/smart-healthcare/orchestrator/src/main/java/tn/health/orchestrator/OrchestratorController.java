package tn.health.orchestrator;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class OrchestratorController {

    public record SimulateRequest(String patientId, String type, String severity) {}

    private final InterventionStore store;
    private final WorkflowService workflow;

    @GetMapping("/interventions")
    public List<InterventionRecord> interventions() {
        return store.all();
    }

    /** Flux SSE : une fiche d'intervention est poussée dès qu'un workflow se termine. */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return store.register();
    }

    /** Déclenche le workflow sans passer par gRPC (démonstration et tests). */
    @PostMapping("/simulate")
    public InterventionRecord simulate(@RequestBody SimulateRequest req) {
        String type = req.type() == null ? "TACHYCARDIA" : req.type();
        String severity = req.severity() == null ? "CRITICAL" : req.severity();
        AlertEvent event = new AlertEvent("SIM-" + System.currentTimeMillis(), req.patientId(), type, severity,
                "Alerte simulée : " + type, 172, 91, 37.2, 135, 85, System.currentTimeMillis());
        return workflow.handle(event);
    }
}
