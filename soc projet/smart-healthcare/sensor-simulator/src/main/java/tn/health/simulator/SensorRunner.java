package tn.health.simulator;

import io.grpc.stub.StreamObserver;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import tn.health.grpc.Alert;
import tn.health.grpc.TelemetryServiceGrpc;
import tn.health.grpc.VitalSign;

import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;

/** Capteur IoT virtuel : simple script qui diffuse des constantes biométriques en continu. */
@Slf4j
@Component
public class SensorRunner implements CommandLineRunner {

    @GrpcClient("telemetry")
    private TelemetryServiceGrpc.TelemetryServiceStub stub;

    @Value("${simulator.patients:P001,P002,P003,P004}")
    private List<String> patients;
    @Value("${simulator.interval-ms:1000}")
    private long intervalMs;
    @Value("${simulator.anomaly-every:30}")
    private int anomalyEvery;

    private final Random rnd = new Random();

    @Override
    public void run(String... args) throws Exception {
        while (true) {
            CountDownLatch closed = new CountDownLatch(1);
            StreamObserver<VitalSign> out = stub.streamVitals(new StreamObserver<Alert>() {
                @Override public void onNext(Alert a) {
                    log.warn("Alerte renvoyée par la centrale : {} - {}", a.getPatientId(), a.getMessage());
                }
                @Override public void onError(Throwable t) {
                    log.error("Connexion à la centrale perdue : {}", t.getMessage());
                    closed.countDown();
                }
                @Override public void onCompleted() { closed.countDown(); }
            });
            try {
                long tick = 0;
                while (closed.getCount() > 0) {
                    tick++;
                    String anomalous = (anomalyEvery > 0 && tick % anomalyEvery == 0)
                            ? patients.get(rnd.nextInt(patients.size())) : null;
                    int kind = rnd.nextInt(4);
                    for (String p : patients) {
                        out.onNext(reading(p, p.equals(anomalous) ? kind : -1));
                    }
                    Thread.sleep(intervalMs);
                }
            } catch (IllegalStateException e) {
                log.warn("Flux fermé, nouvelle tentative...");
            }
            Thread.sleep(5000);
        }
    }

    /** kind : -1 normal, 0 tachycardie, 1 hypoxie, 2 chute, 3 arrêt cardiaque (risque). */
    private VitalSign reading(String patientId, int kind) {
        int hr = 65 + rnd.nextInt(30);
        int spo2 = 95 + rnd.nextInt(5);
        double temp = 36.5 + rnd.nextDouble() * 0.8;
        int sys = 115 + rnd.nextInt(20);
        int dia = 75 + rnd.nextInt(10);
        boolean fall = false;
        switch (kind) {
            case 0 -> hr = 160 + rnd.nextInt(15);
            case 1 -> spo2 = 80 + rnd.nextInt(8);
            case 2 -> fall = true;
            case 3 -> hr = 185 + rnd.nextInt(10);
            default -> { }
        }
        if (kind >= 0) log.info("Anomalie injectée pour {} (type {})", patientId, kind);
        return VitalSign.newBuilder()
                .setPatientId(patientId).setHeartRate(hr).setSpo2(spo2)
                .setTemperature(Math.round(temp * 10) / 10.0)
                .setSystolic(sys).setDiastolic(dia).setFallDetected(fall)
                .setTimestamp(System.currentTimeMillis())
                .build();
    }
}
