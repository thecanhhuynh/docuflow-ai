package com.docuflow.controller;


import com.docuflow.domain.enums.JobStatus;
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
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api/jobs")
public class JobController {
    private final boolean asyncEnabled;
    private final JobService jobService;
    public JobController(@Value("${app.mode.async-enabled:false}") boolean asyncEnabled, JobService jobService){
        this.asyncEnabled = asyncEnabled;
        this.jobService = jobService;
    }

    @GetMapping
    public ResponseEntity<Page<JobResponse>> getJobs(@AuthenticationPrincipal UserPrincipal principal,
                                                     @RequestParam(required = false)JobStatus status,
                                                     @RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "20") int size){
        Pageable pageable = PageRequest.of(page, size);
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
