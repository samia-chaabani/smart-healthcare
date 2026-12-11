package tn.health.telemetry;

import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologie RabbitMQ des alertes : un exchange, une file durable pour l'orchestrateur.
 * La file est déclarée des deux côtés (déclaration idempotente) pour qu'elle existe avant le premier consommateur.
 */
@Configuration
@ConditionalOnProperty(name = "telemetry.rabbitmq.enabled", havingValue = "true")
public class AlertMessagingConfig {

    public static final String EXCHANGE = "health.alerts";
    public static final String QUEUE = "orchestrator.alerts";
    public static final String ROUTING_PATTERN = "alert.#";

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
