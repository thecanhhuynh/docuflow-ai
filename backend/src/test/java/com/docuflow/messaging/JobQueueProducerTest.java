package com.docuflow.messaging;

import com.docuflow.config.RabbitMqConfig;
import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.dto.JobQueueMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class JobQueueProducerTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    private JobQueueProducer producer;

    @BeforeEach
    void setUp() {
        producer = new JobQueueProducer(rabbitTemplate);
    }

    @Test
    void publish_ProUser_ShouldRouteToProQueue() {
        JobQueueMessage message = new JobQueueMessage(
                "job-pro-1", 10L, "pro@docuflow.ai", JobType.CV_SCORING, UserTier.PRO
        );

        producer.publish(message);

        verify(rabbitTemplate).convertAndSend(
                RabbitMqConfig.JOBS_EXCHANGE,
                RabbitMqConfig.PRO_ROUTING_KEY,
                message
        );
    }

    @Test
    void publish_FreeUser_ShouldRouteToFreeQueue() {
        JobQueueMessage message = new JobQueueMessage(
                "job-free-1", 20L, "free@docuflow.ai", JobType.GENERAL_REVIEW, UserTier.FREE
        );

        producer.publish(message);

        verify(rabbitTemplate).convertAndSend(
                RabbitMqConfig.JOBS_EXCHANGE,
                RabbitMqConfig.FREE_ROUTING_KEY,
                message
        );
    }
}
