package com.docuflow.controller;


import com.docuflow.dto.JobResponse;
import com.docuflow.service.JobService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final JobService jobService;
    public AdminController(JobService jobService){
        this.jobService = jobService;
    }

    @GetMapping("/jobs")
    public ResponseEntity<Page<JobResponse>> getAllJob(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size){
        return ResponseEntity.ok(jobService.getAllJobs(PageRequest.of(page, size)));
    }

    @GetMapping("/dlq")
    public ResponseEntity<List<JobResponse>> getFailedJobs(){
        return ResponseEntity.ok(this.jobService.getFailedJobs());
    }

    @PostMapping("/dlq/{jobId}/requeue")
    public ResponseEntity<JobResponse> requeueJob(@PathVariable String jobId){
        return ResponseEntity.accepted().body(jobService.requeueFailedJob(jobId));
    }
}
