package com.lumine.order.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderEventPublisher {

    private final KafkaTemplate<String, OrderPlacedEvent> kafkaTemplate;

    /**
     * Runs after the order is committed, so an order that was rolled back is never announced
     */
    @TransactionalEventListener
    public void publish(OrderPlacedEvent event) {
        kafkaTemplate.send("notificationTopic", event);
        log.info("Notification Sent for Order {}", event.getOrderNumber());
    }
}
