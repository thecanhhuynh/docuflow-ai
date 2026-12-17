package com.docuflow.controller;


import com.docuflow.domain.enums.JobStatus;
import com.docuflow.dto.CreateJobRequest;
import com.docuflow.dto.JobResponse;
import com.docuflow.dto.JobStatsResponse;
import com.docuflow.service.JobService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api/jobs")
public class JobController {
    private final JobService jobService;
    public JobController(JobService jobService){
        this.jobService = jobService;
    }

    @GetMapping
    public ResponseEntity<Page<JobResponse>> getJobs(@RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
                                                     @RequestParam(required = false)JobStatus status,
                                                     @RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "20") int size){
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(jobService.getJobByUserId(userId, status, pageable));
    }

    @PostMapping
    public ResponseEntity<JobResponse> createJob(
            @RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId,
            @Valid @RequestBody CreateJobRequest request) {
        return ResponseEntity.ok(jobService.createJobSync(userId, request));
    }

    @GetMapping("/stats")
    public ResponseEntity<JobStatsResponse> getStats(@RequestHeader(value = "X-User-Id", defaultValue = "1") Long userId){
        return ResponseEntity.ok(jobService.getStatsByUser(userId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<JobResponse> getJobDetail(@PathVariable String id){
        return ResponseEntity.ok(jobService.getJobById(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteJob(@PathVariable String id){
        this.jobService.deleteJob(id);
        return ResponseEntity.noContent().build();
    }
}
