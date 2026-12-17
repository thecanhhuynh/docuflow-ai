package com.docuflow.config;


import com.docuflow.cache.EtaCalculator;
import com.docuflow.cache.InMemoryJobTracker;
import com.docuflow.cache.JobStatsCalculator;
import com.docuflow.engine.ProcessorFactory;
import com.docuflow.engine.strategy.AiScoringStrategy;
import com.docuflow.engine.strategy.HeavyLlmMockStrategy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EngineConfig {

    @Bean
    public ProcessorFactory processorFactory(){
        return new ProcessorFactory();
    }

    @Bean
    public AiScoringStrategy aiScoringStrategy(@Value("${app.ai.mock-delay-ms:1500}") long delayMs){
        return new HeavyLlmMockStrategy(delayMs, 0.0);
    }

    @Bean
    public EtaCalculator etaCalculator(){
        return new EtaCalculator();
    }

    @Bean
    public InMemoryJobTracker inMemoryJobTracker(){
        return new InMemoryJobTracker();
    }

    @Bean
    public JobStatsCalculator jobStatsCalculator(){
        return new JobStatsCalculator();
    }
}
