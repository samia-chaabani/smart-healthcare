package tn.health.telemetry;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tn.health.grpc.Alert;
import tn.health.grpc.AlertType;
import tn.health.grpc.Severity;
import tn.health.grpc.VitalSign;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Détection des dépassements de seuils critiques. */
@Component
public class AlertDetector {

    @Value("${telemetry.alert-cooldown-seconds:20}")
    private long cooldownSeconds;

    private final Map<String, Long> lastAlertAt = new ConcurrentHashMap<>();

    public List<Alert> detect(VitalSign v) {
        List<Alert> alerts = new ArrayList<>();
        int hr = v.getHeartRate();

        if (v.getFallDetected()) {
            add(alerts, v, AlertType.ALERT_TYPE_FALL, Severity.SEVERITY_CRITICAL, "Chute détectée");
        }
        if (hr >= 180 || (hr > 0 && hr <= 30)) {
            add(alerts, v, AlertType.ALERT_TYPE_CARDIAC_ARREST_RISK, Severity.SEVERITY_CRITICAL,
                    "Risque d'arrêt cardiaque : fréquence cardiaque " + hr + " bpm");
        } else if (hr > 150) {
            add(alerts, v, AlertType.ALERT_TYPE_TACHYCARDIA, Severity.SEVERITY_CRITICAL, "Tachycardie sévère : " + hr + " bpm");
        } else if (hr > 0 && hr < 40) {
            add(alerts, v, AlertType.ALERT_TYPE_BRADYCARDIA, Severity.SEVERITY_CRITICAL, "Bradycardie sévère : " + hr + " bpm");
        }
        if (v.getSpo2() > 0 && v.getSpo2() < 90) {
            add(alerts, v, AlertType.ALERT_TYPE_RESPIRATORY_DISTRESS, Severity.SEVERITY_CRITICAL,
                    "Détresse respiratoire : SpO2 " + v.getSpo2() + " %");
        }
        if (v.getTemperature() >= 39.5) {
            add(alerts, v, AlertType.ALERT_TYPE_HIGH_FEVER, Severity.SEVERITY_MEDIUM, "Fièvre élevée : " + v.getTemperature() + " °C");
        }
        if (v.getSystolic() >= 180) {
            add(alerts, v, AlertType.ALERT_TYPE_HYPERTENSIVE_CRISIS, Severity.SEVERITY_MEDIUM,
                    "Crise hypertensive : " + v.getSystolic() + "/" + v.getDiastolic() + " mmHg");
        }
        return alerts;
    }

    private void add(List<Alert> out, VitalSign v, AlertType type, Severity severity, String message) {
        String key = v.getPatientId() + ":" + type;
        long now = System.currentTimeMillis();
        Long last = lastAlertAt.get(key);
        if (last != null && now - last < cooldownSeconds * 1000) {
            return;   // alerte déjà émise récemment
        }
        lastAlertAt.put(key, now);
        out.add(Alert.newBuilder()
                .setAlertId("ALR-" + UUID.randomUUID().toString().substring(0, 8))
                .setPatientId(v.getPatientId())
                .setType(type)
                .setSeverity(severity)
                .setMessage(message)
                .setVital(v)
                .setTimestamp(now)
                .build());
    }
}
