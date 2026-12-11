package tn.health.orchestrator;

import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Topologie RabbitMQ identique à celle de la télémétrie (déclaration idempotente). */
@Configuration
@ConditionalOnProperty(name = "alerts.source", havingValue = "rabbitmq")
public class AlertMessagingConfig {

    public static final String EXCHANGE = "health.alerts";
    public static final String QUEUE = "orchestrator.alerts";

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
