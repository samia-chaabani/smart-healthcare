package tn.health.orchestrator;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Point d'entrée commun des alertes, quelle que soit la source (gRPC ou RabbitMQ).
 * Une alerte critique lance le workflow, sauf si le patient a déjà été pris en charge récemment.
 */
@Slf4j
@Component
public class AlertDispatcher {

    private final WorkflowService workflow;

    /** Fenêtre pendant laquelle une nouvelle alerte critique d'un même patient ne relance pas le workflow
     *  (évite plusieurs ambulances ou rendez-vous pour une seule urgence). */
    @Value("${orchestrator.dedup-seconds:60}")
    private long dedupSeconds;

    private final Map<String, Long> lastWorkflowAt = new ConcurrentHashMap<>();

    public AlertDispatcher(WorkflowService workflow) {
        this.workflow = workflow;
    }

    public void process(AlertEvent event) {
        if ("CRITICAL".equals(event.severity()) && claim(event.patientId())) {
            workflow.handle(event);
        } else {
            workflow.recordOnly(event);
        }
    }

    /** Retourne true si aucun workflow n'a été lancé pour ce patient dans la fenêtre de dédoublonnage. */
    private boolean claim(String patientId) {
        long now = System.currentTimeMillis();
        boolean[] granted = {false};
        lastWorkflowAt.compute(patientId, (k, last) -> {
            if (last == null || now - last >= dedupSeconds * 1000) {
                granted[0] = true;
                return now;
            }
            return last;
        });
        if (!granted[0]) log.info("Alerte critique de {} déjà prise en charge récemment : workflow non relancé", patientId);
        return granted[0];
    }
}
