package com.notification.pipeline.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true", matchIfMissing = true)
public class RabbitConfig {

    @Bean
    Queue jobFanoutQueue(AppProperties properties) {
        return new Queue(properties.getQueues().getJobFanout(), true);
    }

    @Bean
    Queue pushDeliveryQueue(AppProperties properties) {
        return new Queue(properties.getQueues().getPushDelivery(), true);
    }

    @Bean
    Queue emailDeliveryQueue(AppProperties properties) {
        return new Queue(properties.getQueues().getEmailDelivery(), true);
    }

    @Bean
    Queue smsDeliveryQueue(AppProperties properties) {
        return new Queue(properties.getQueues().getSmsDelivery(), true);
    }

    @Bean
    Jackson2JsonMessageConverter jackson2JsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                  Jackson2JsonMessageConverter converter) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(converter);
        return rabbitTemplate;
    }

    @Bean
    SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer,
            ConnectionFactory connectionFactory,
            Jackson2JsonMessageConverter converter,
            AppProperties properties
    ) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setMessageConverter(converter);
        factory.setPrefetchCount(properties.getWorkers().getDeliveryPrefetch());
        factory.setConcurrentConsumers(properties.getWorkers().getDeliveryConsumerConcurrency());
        factory.setMaxConcurrentConsumers(properties.getWorkers().getDeliveryConsumerMaxConcurrency());
        return factory;
    }
}
