package tn.health.orchestrator;

import io.grpc.stub.StreamObserver;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tn.health.grpc.Alert;
import tn.health.grpc.SubscribeRequest;
import tn.health.grpc.TelemetryServiceGrpc;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Source gRPC des alertes (alerts.source=grpc, valeur par défaut) : abonnement en server streaming,
 * avec reconnexion automatique. En production, la source rabbitmq est préférée (file durable).
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "alerts.source", havingValue = "grpc", matchIfMissing = true)
public class AlertSubscriber {

    @GrpcClient("telemetry")
    private TelemetryServiceGrpc.TelemetryServiceStub stub;

    private final AlertDispatcher dispatcher;
    private final ScheduledExecutorService executor = Executors.newScheduledThreadPool(4);

    public AlertSubscriber(AlertDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        subscribe();
    }

    private void subscribe() {
        try {
            stub.subscribeAlerts(SubscribeRequest.newBuilder().setSubscriberId("orchestrator").build(), new StreamObserver<Alert>() {
                @Override
                public void onNext(Alert a) {
                    AlertEvent event = toEvent(a);
                    executor.execute(() -> {
                        try {
                            dispatcher.process(event);
                        } catch (Exception e) {
                            log.error("Workflow en erreur", e);
                        }
                    });
                }

                @Override
                public void onError(Throwable t) {
                    log.warn("Abonnement gRPC interrompu ({}), nouvelle tentative dans 5 s", t.getMessage());
                    retry();
                }

                @Override
                public void onCompleted() {
                    retry();
                }
            });
            log.info("Abonnement aux alertes de télémétrie demandé (gRPC)");
        } catch (Exception e) {
            log.warn("Abonnement impossible : {}", e.getMessage());
            retry();
        }
    }

    private void retry() {
        executor.schedule(this::subscribe, 5, TimeUnit.SECONDS);
    }

    static AlertEvent toEvent(Alert a) {
        var v = a.getVital();
        return new AlertEvent(a.getAlertId(), a.getPatientId(),
                a.getType().name().replace("ALERT_TYPE_", ""),
                a.getSeverity().name().replace("SEVERITY_", ""),
                a.getMessage(), v.getHeartRate(), v.getSpo2(), v.getTemperature(), v.getSystolic(), v.getDiastolic(), a.getTimestamp());
    }
}
