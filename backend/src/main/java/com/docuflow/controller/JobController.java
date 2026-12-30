package com.docuflow.controller;


import com.docuflow.domain.enums.JobStatus;
import com.docuflow.domain.enums.JobType;
import com.docuflow.dto.CreateJobRequest;
import com.docuflow.dto.JobResponse;
import com.docuflow.dto.JobStatsResponse;
import com.docuflow.security.UserPrincipal;
import com.docuflow.service.JobService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;


@RestController
@RequestMapping("/api/jobs")
public class JobController {
    private final boolean asyncEnabled;
    private final int jobsPageSize;
    private final JobService jobService;

    public JobController(
            @Value("${app.mode.async-enabled:false}") boolean asyncEnabled,
            @Value("${app.pagination.jobs-page-size:12}") int jobsPageSize,
            JobService jobService) {
        this.asyncEnabled = asyncEnabled;
        this.jobsPageSize = jobsPageSize;
        this.jobService = jobService;
    }

    @GetMapping
    public ResponseEntity<Page<JobResponse>> getJobs(@AuthenticationPrincipal UserPrincipal principal,
                                                     @RequestParam(required = false) JobStatus status,
                                                     @RequestParam(defaultValue = "0") int page){
        if (page < 0) {
            throw new IllegalArgumentException("Page index must not be negative");
        }
        Pageable pageable = PageRequest.of(page, jobsPageSize);
        return ResponseEntity.ok(jobService.getJobByUserId(principal.userId(), status, pageable));
    }

    @PostMapping
    public ResponseEntity<JobResponse> createJob(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateJobRequest request) {
        if (asyncEnabled){
            JobResponse response = this.jobService.createJobAsync(principal.userId(), request);
            return ResponseEntity.accepted().body(response);
        }
        return ResponseEntity.ok(jobService.createJobSync(principal.userId(), request));
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<JobResponse> uploadJob(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam("file") MultipartFile file,
            @RequestParam("jobType") JobType jobType,
            @RequestParam(value = "referenceContext", required = false) String referenceContext) {
        CreateJobRequest request = this.jobService.prepareUploadRequest(
                principal.userId(), file, jobType, referenceContext
        );
        if (asyncEnabled) {
            JobResponse response = this.jobService.createJobAsync(principal.userId(), request);
            return ResponseEntity.accepted().body(response);
        }
        return ResponseEntity.ok(jobService.createJobSync(principal.userId(), request));
    }

    @GetMapping("/stats")
    public ResponseEntity<JobStatsResponse> getStats(@AuthenticationPrincipal UserPrincipal principal){
        return ResponseEntity.ok(jobService.getStatsByUser(principal.userId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<JobResponse> getJobDetail(@PathVariable String id, @AuthenticationPrincipal UserPrincipal principal){
        return ResponseEntity.ok(jobService.getJobById(id, principal.userId(), principal.isAdmin()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteJob(@PathVariable String id, @AuthenticationPrincipal UserPrincipal principal){
        this.jobService.deleteJob(id, principal.userId(), principal.isAdmin());
        return ResponseEntity.noContent().build();
    }

}
