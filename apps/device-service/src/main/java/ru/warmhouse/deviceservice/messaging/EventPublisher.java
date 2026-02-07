package ru.warmhouse.deviceservice.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class EventPublisher {
    private final RabbitTemplate rabbitTemplate;

    public EventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publish(String routingKey, Object payload) {
        // MVP: publish to default exchange using queue name as routing key.
        rabbitTemplate.convertAndSend("", routingKey, payload);
    }
}

