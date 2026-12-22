package com.docuflow.messaging;


import com.docuflow.config.RabbitMqConfig;
import com.docuflow.dto.JobQueueMessage;
import com.docuflow.service.AiJobWorkerService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class FreeJobConsumer {
    private final AiJobWorkerService aiJobWorkerService;

    public FreeJobConsumer(AiJobWorkerService aiJobWorkerService) {
        this.aiJobWorkerService = aiJobWorkerService;
    }

    @RabbitListener(queues = RabbitMqConfig.FREE_QUEUE, concurrency = "1-2")
    public void consume(JobQueueMessage message){
        this.aiJobWorkerService.processMessage(message);
    }
}
