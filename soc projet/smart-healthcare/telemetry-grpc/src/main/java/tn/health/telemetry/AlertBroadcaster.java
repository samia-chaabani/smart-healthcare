package tn.health.telemetry;

import io.grpc.stub.ServerCallStreamObserver;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import tn.health.grpc.Alert;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Diffuse chaque alerte à tous les abonnés (SubscribeAlerts). */
@Slf4j
@Component
public class AlertBroadcaster {

    private final List<ServerCallStreamObserver<Alert>> subscribers = new CopyOnWriteArrayList<>();
    private final ObjectProvider<AlertPublisher> publisher;

    public AlertBroadcaster(ObjectProvider<AlertPublisher> publisher) {
        this.publisher = publisher;
    }

    public void add(ServerCallStreamObserver<Alert> s) {
        subscribers.add(s);
        log.info("Nouvel abonné aux alertes ({} au total)", subscribers.size());
    }

    public void remove(ServerCallStreamObserver<Alert> s) {
        subscribers.remove(s);
        log.info("Abonné retiré ({} restants)", subscribers.size());
    }

    public void publish(Alert alert) {
        publisher.ifAvailable(p -> p.publish(alert));   // file RabbitMQ durable (si activée)
        for (ServerCallStreamObserver<Alert> s : subscribers) {
            try {
                synchronized (s) {
                    s.onNext(alert);
                }
            } catch (Exception e) {
                subscribers.remove(s);
            }
        }
    }
}
