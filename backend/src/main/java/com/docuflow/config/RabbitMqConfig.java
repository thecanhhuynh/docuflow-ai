package com.docuflow.config;


import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {
    public static final String JOBS_EXCHANGE = "ai.jobs.exchange";
    public static final String PRO_QUEUE = "ai.jobs.pro";
    public static final String PRO_ROUTING_KEY = "job.pro";
    public static final String FREE_QUEUE = "ai.jobs.free";
    public static final String FREE_ROUTING_KEY = "job.free";
    public static final String DLX_EXCHANGE = "ai.jobs.dlx";
    public static final String DLQ_QUEUE = "ai.jobs.dlq";
    public static final String DLQ_ROUTING_KEY = "job.dlq";

    @Bean
    public DirectExchange jobsExchange(){
        return new DirectExchange(JOBS_EXCHANGE);
    }

    @Bean
    public DirectExchange dlxExchange(){
        return new DirectExchange(DLX_EXCHANGE);
    }

    @Bean
    public Queue proQueue(){
        return QueueBuilder.durable(PRO_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue freeQueue() {
        return QueueBuilder.durable(FREE_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue dlqQueue(){
        return QueueBuilder.durable(DLQ_QUEUE).build();
    }

    @Bean
    public Binding proBinding(Queue proQueue, DirectExchange jobsExchange) {
        return BindingBuilder.bind(proQueue).to(jobsExchange).with(PRO_ROUTING_KEY);
    }

    @Bean
    public Binding freeBinding(Queue freeQueue, DirectExchange jobsExchange) {
        return BindingBuilder.bind(freeQueue).to(jobsExchange).with(FREE_ROUTING_KEY);
    }

    @Bean
    public Binding dlqBinding(Queue dlqQueue, DirectExchange dlxExchange) {
        return BindingBuilder.bind(dlqQueue).to(dlxExchange).with(DLQ_ROUTING_KEY);
    }

    @Bean
    public MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }


}
