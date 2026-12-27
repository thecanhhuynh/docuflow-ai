package com.docuflow.engine;

import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.exception.InvalidDocumentException;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class ProcessorFactory {
    private final Map<JobType, AbstractAiProcessor> processors;

    public ProcessorFactory(){
        this(List.of(new CvScoringProcessor(),
                new ContractAuditProcessor(), new GeneralReviewProcessor()));
    }
    public ProcessorFactory(List<AbstractAiProcessor> processorList){
        if (processorList == null || processorList.isEmpty()) {
            throw new IllegalArgumentException("Processor list must not be null or empty");
        }
        processors = new EnumMap<>(JobType.class);
        for(AbstractAiProcessor p : processorList){
            if (p == null || p.getSupportedJobType() == null) {
                throw new IllegalArgumentException("Processor and its supported JobType must not be null");
            }
            if (processors.put(p.getSupportedJobType(), p) != null){
                throw new IllegalArgumentException("Duplicate processor for jobType: " + p.getSupportedJobType());
            }
        }

    }
    public AbstractAiProcessor getProcessor(JobType jobType){
        if (jobType == null || !processors.containsKey(jobType))
            throw new InvalidDocumentException("Unsupported jobType: " + jobType);
        return processors.get(jobType);
    }

    public boolean supports(JobType jobType){
        return jobType != null && processors.containsKey(jobType);
    }
}
