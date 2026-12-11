package tn.health.orchestrator;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Source RabbitMQ des alertes (alerts.source=rabbitmq). Les alertes publiées pendant un arrêt de l'orchestrateur
 * restent dans la file durable et sont traitées au redémarrage. Le message est acquitté une fois le workflow terminé.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "alerts.source", havingValue = "rabbitmq")
public class RabbitAlertListener {

    private final AlertDispatcher dispatcher;

    public RabbitAlertListener(AlertDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @RabbitListener(queues = AlertMessagingConfig.QUEUE)
    public void onAlert(AlertEvent event) {
        log.info("Alerte reçue de RabbitMQ : {} patient={}", event.type(), event.patientId());
        dispatcher.process(event);
    }
}
