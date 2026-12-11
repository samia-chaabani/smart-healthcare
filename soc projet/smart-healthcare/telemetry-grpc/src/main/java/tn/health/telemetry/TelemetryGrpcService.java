package tn.health.telemetry;

import io.grpc.Status;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;
import tn.health.grpc.Alert;
import tn.health.grpc.PatientRef;
import tn.health.grpc.SubscribeRequest;
import tn.health.grpc.TelemetryServiceGrpc;
import tn.health.grpc.VitalSign;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@GrpcService
@RequiredArgsConstructor
public class TelemetryGrpcService extends TelemetryServiceGrpc.TelemetryServiceImplBase {

    private final AlertDetector detector;
    private final AlertBroadcaster broadcaster;
    private final Map<String, VitalSign> latest = new ConcurrentHashMap<>();

    /** Streaming bidirectionnel : constantes en entrée, alertes immédiates en sortie. */
    @Override
    public StreamObserver<VitalSign> streamVitals(StreamObserver<Alert> responseObserver) {
        return new StreamObserver<>() {
            @Override
            public void onNext(VitalSign v) {
                latest.put(v.getPatientId(), v);
                for (Alert alert : detector.detect(v)) {
                    log.warn("ALERTE {} patient={} : {}", alert.getSeverity(), alert.getPatientId(), alert.getMessage());
                    broadcaster.publish(alert);
                    try {
                        responseObserver.onNext(alert);
                    } catch (RuntimeException e) {
                        log.debug("Capteur déconnecté, alerte non renvoyée : {}", e.getMessage());
                    }
                }
            }

            @Override
            public void onError(Throwable t) {
                log.info("Flux capteur interrompu : {}", t.getMessage());
            }

            @Override
            public void onCompleted() {
                responseObserver.onCompleted();
            }
        };
    }

    /** Server streaming : le flux reste ouvert tant que l'abonné ne se déconnecte pas. */
    @Override
    public void subscribeAlerts(SubscribeRequest request, StreamObserver<Alert> responseObserver) {
        ServerCallStreamObserver<Alert> observer = (ServerCallStreamObserver<Alert>) responseObserver;
        observer.setOnCancelHandler(() -> broadcaster.remove(observer));
        broadcaster.add(observer);
    }

    @Override
    public void getLatestVital(PatientRef request, StreamObserver<VitalSign> responseObserver) {
        VitalSign v = latest.get(request.getPatientId());
        if (v == null) {
            responseObserver.onError(Status.NOT_FOUND.withDescription("Aucune mesure pour " + request.getPatientId()).asRuntimeException());
            return;
        }
        responseObserver.onNext(v);
        responseObserver.onCompleted();
    }
}
