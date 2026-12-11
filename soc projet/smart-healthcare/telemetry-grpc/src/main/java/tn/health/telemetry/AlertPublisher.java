package tn.health.telemetry;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.health.grpc.Alert;
import tn.health.grpc.VitalSign;

import java.util.LinkedHashMap;
import java.util.Map;

/** Publie chaque alerte dans RabbitMQ au format JSON attendu par l'orchestrateur (champs de AlertEvent). */
@Slf4j
@Component
@ConditionalOnProperty(name = "telemetry.rabbitmq.enabled", havingValue = "true")
public class AlertPublisher {

    private final RabbitTemplate rabbit;

    public AlertPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    public void publish(Alert alert) {
        VitalSign v = alert.getVital();
        String severity = alert.getSeverity().name().replace("SEVERITY_", "");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("alertId", alert.getAlertId());
        body.put("patientId", alert.getPatientId());
        body.put("type", alert.getType().name().replace("ALERT_TYPE_", ""));
        body.put("severity", severity);
        body.put("message", alert.getMessage());
        body.put("heartRate", v.getHeartRate());
        body.put("spo2", v.getSpo2());
        body.put("temperature", v.getTemperature());
        body.put("systolic", v.getSystolic());
        body.put("diastolic", v.getDiastolic());
        body.put("timestamp", alert.getTimestamp());
        try {
            rabbit.convertAndSend(AlertMessagingConfig.EXCHANGE, "alert." + severity.toLowerCase(), body);
        } catch (AmqpException e) {
            // La détection et le flux gRPC continuent même si RabbitMQ est indisponible.
            log.warn("Alerte {} non publiée dans RabbitMQ : {}", alert.getAlertId(), e.getMessage());
        }
    }
}
