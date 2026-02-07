package ru.warmhouse.deviceservice.messaging;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {
    @Bean
    public Queue deviceRegisteredQueue() {
        return new Queue("device.registered", true);
    }

    @Bean
    public Queue deviceCommandSentQueue() {
        return new Queue("device.command_sent", true);
    }
}

