package tn.health.orchestrator;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Historique des interventions + diffusion temps réel (SSE) vers le client web. */
@Slf4j
@Component
public class InterventionStore {

    private final List<InterventionRecord> records = new CopyOnWriteArrayList<>();
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    public void publish(InterventionRecord r) {
        records.add(r);
        if (records.size() > 100) records.remove(0);
        for (SseEmitter e : emitters) {
            try {
                e.send(SseEmitter.event().name("intervention").data(r));
            } catch (Exception ex) {
                emitters.remove(e);
            }
        }
    }

    public List<InterventionRecord> all() {
        List<InterventionRecord> copy = new ArrayList<>(records);
        Collections.reverse(copy);
        return copy;
    }

    public SseEmitter register() {
        SseEmitter e = new SseEmitter(0L);
        emitters.add(e);
        e.onCompletion(() -> emitters.remove(e));
        e.onTimeout(() -> emitters.remove(e));
        e.onError(t -> emitters.remove(e));
        return e;
    }

    @Scheduled(fixedRate = 20000)
    void heartbeat() {
        for (SseEmitter e : emitters) {
            try {
                e.send(SseEmitter.event().comment("ping"));
            } catch (Exception ex) {
                emitters.remove(e);
            }
        }
    }
}
