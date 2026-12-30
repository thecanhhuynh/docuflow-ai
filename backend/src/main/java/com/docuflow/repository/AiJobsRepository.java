package com.docuflow.repository;

import com.docuflow.domain.enums.JobStatus;
import com.docuflow.pojo.AiJobs;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AiJobsRepository extends JpaRepository<AiJobs, String> {
    @Query(
            value = "SELECT j FROM AiJobs j LEFT JOIN FETCH j.report WHERE j.user.id = :userId ORDER BY j.createdAt DESC",
            countQuery = "SELECT COUNT(j) FROM AiJobs j WHERE j.user.id = :userId"
    )
    Page<AiJobs> findByUserIdOrderByCreatedAtDesc(@Param("userId") Long userId, Pageable pageable);

    @Query(
            value = "SELECT j FROM AiJobs j LEFT JOIN FETCH j.report WHERE j.user.id = :userId and j.status = :jobStatus ORDER BY j.createdAt DESC",
            countQuery = "SELECT COUNT(j) FROM AiJobs j WHERE j.user.id = :userId AND j.status = :jobStatus"
    )
    Page<AiJobs> findByUserIdAndStatusOrderByCreatedAtDesc(@Param("userId") Long userId, @Param("jobStatus") JobStatus jobStatus, Pageable pageable);
    List<AiJobs> findByStatusOrderByCreatedAtDesc(JobStatus jobStatus);
    List<AiJobs> findByUserIdAndStatus(Long userId, JobStatus jobStatus);

    @Query(
            value = "SELECT j FROM AiJobs j LEFT JOIN FETCH j.report ORDER BY j.createdAt DESC",
            countQuery = "SELECT COUNT(j) FROM AiJobs j"
    )
    Page<AiJobs> findAllWithReport(Pageable pageable);

    @Query("SELECT j from AiJobs j JOIN FETCH j.user WHERE j.id = :id")
    Optional<AiJobs> findByIdWithUser(@Param("id") String s);

    long countByUserIdAndStatusIn(Long userId, Collection<JobStatus> statuses);
}
