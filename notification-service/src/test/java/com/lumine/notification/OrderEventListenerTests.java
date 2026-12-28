package com.lumine.notification;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "eureka.client.enabled=false"
})
@EmbeddedKafka(partitions = 1, topics = "notificationTopic")
@ExtendWith(OutputCaptureExtension.class)
class OrderEventListenerTests {

    @Autowired
    private EmbeddedKafkaBroker broker;

    /**
     * Sends the same plain JSON as order-service, after a message that cannot be read
     */
    @Test
    void shouldSkipUnreadableMessageAndHandleOrderEvent(CapturedOutput output) {
        var producerFactory = new DefaultKafkaProducerFactory<String, String>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, broker.getBrokersAsString(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class));
        var template = new KafkaTemplate<>(producerFactory);

        template.send("notificationTopic", "not json");
        template.send("notificationTopic", "{\"orderNumber\":\"order-123\"}");

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(output).contains("Received Notification for Order - order-123"));
        producerFactory.destroy();
    }
}
