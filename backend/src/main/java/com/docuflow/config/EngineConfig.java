package com.docuflow.config;

import com.docuflow.cache.EtaCalculator;
import com.docuflow.cache.InMemoryJobTracker;
import com.docuflow.cache.JobStatsCalculator;
import com.docuflow.engine.ProcessorFactory;
import com.docuflow.engine.strategy.AiScoringStrategy;
import com.docuflow.engine.strategy.GeminiScoringStrategy;
import com.docuflow.engine.strategy.HeavyLlmMockStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;

@Configuration
public class EngineConfig {

    private static final Logger log = LoggerFactory.getLogger(EngineConfig.class);

    @Bean
    public ProcessorFactory processorFactory() {
        return new ProcessorFactory();
    }

    @Bean
    public AiScoringStrategy aiScoringStrategy(
            ObjectMapper objectMapper,
            @Value("${app.ai.provider:mock}") String provider,
            @Value("${app.ai.mock-delay-ms:1500}") long delayMs,
            @Value("${app.ai.gemini.api-key:}") String geminiApiKey,
            @Value("${app.ai.gemini.model:gemini-4-hydrogen}") String geminiModel,
            @Value("${app.ai.gemini.base-url:https://generativelanguage.googleapis.com}") String geminiBaseUrl,
            @Value("${app.ai.gemini.timeout-seconds:60}") int timeoutSeconds) {

        if ("gemini".equalsIgnoreCase(provider)) {
            if (geminiApiKey == null || geminiApiKey.isBlank()) {
                log.warn("app.ai.provider=gemini nhưng thiếu GEMINI_API_KEY -> tự động fallback về HeavyLlmMockStrategy");
            } else {
                SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
                requestFactory.setConnectTimeout(Duration.ofSeconds(10));
                requestFactory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));

                RestClient restClient = RestClient.builder()
                        .baseUrl(geminiBaseUrl)
                        .requestFactory(requestFactory)
                        .build();

                log.info("Kích hoạt Real AI Strategy: Gemini ({})", geminiModel);
                return new GeminiScoringStrategy(restClient, objectMapper, geminiApiKey.trim(), geminiModel);
            }
        }

        log.info("Kích hoạt Mock AI Strategy: HeavyLlmMockStrategy (delay={}ms)", delayMs);
        return new HeavyLlmMockStrategy(delayMs, 0.0);
    }

    @Bean
    public EtaCalculator etaCalculator() {
        return new EtaCalculator();
    }

    @Bean
    public InMemoryJobTracker inMemoryJobTracker() {
        return new InMemoryJobTracker();
    }

    @Bean
    public JobStatsCalculator jobStatsCalculator() {
        return new JobStatsCalculator();
    }
}
