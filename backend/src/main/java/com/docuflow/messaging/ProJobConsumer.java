package com.docuflow.messaging;


import com.docuflow.config.RabbitMqConfig;
import com.docuflow.dto.JobQueueMessage;
import com.docuflow.service.AiJobWorkerService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class ProJobConsumer {
    private final AiJobWorkerService aiJobWorkerService;

    public ProJobConsumer(AiJobWorkerService aiJobWorkerService) {
        this.aiJobWorkerService = aiJobWorkerService;
    }

    @RabbitListener(queues = RabbitMqConfig.PRO_QUEUE, concurrency = "3-6")
    public void consume(JobQueueMessage message){
        this.aiJobWorkerService.processMessage(message);
    }
}
