package com.docuflow.messaging;


import com.docuflow.config.RabbitMqConfig;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.dto.JobQueueMessage;
import org.springframework.stereotype.Component;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
@Component
public class JobQueueProducer {
    private final RabbitTemplate rabbitTemplate;

    public JobQueueProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publish(JobQueueMessage message){
        String routingKey = message.userTier() == UserTier.PRO ? RabbitMqConfig.PRO_ROUTING_KEY : RabbitMqConfig.FREE_ROUTING_KEY;
        rabbitTemplate.convertAndSend(RabbitMqConfig.JOBS_EXCHANGE, routingKey, message);
    }
}
