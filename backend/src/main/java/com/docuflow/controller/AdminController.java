package com.docuflow.controller;


import com.docuflow.dto.JobResponse;
import com.docuflow.service.JobService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final JobService jobService;
    private final int adminJobsPageSize;

    public AdminController(
            JobService jobService,
            @Value("${app.pagination.admin-jobs-page-size:15}") int adminJobsPageSize) {
        this.jobService = jobService;
        this.adminJobsPageSize = adminJobsPageSize;
    }

    @GetMapping("/jobs")
    public ResponseEntity<Page<JobResponse>> getAllJob(@RequestParam(defaultValue = "0") int page){
        if (page < 0) {
            throw new IllegalArgumentException("Page index must not be negative");
        }
        return ResponseEntity.ok(jobService.getAllJobs(PageRequest.of(page, adminJobsPageSize)));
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
