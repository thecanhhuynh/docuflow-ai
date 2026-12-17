package com.docuflow.repository;

import com.docuflow.pojo.JobReports;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JobReportsRepository extends JpaRepository<JobReports, Long> {
    Optional<JobReports> findByJobId(String jobId);
    @Query("SELECT r FROM JobReports r JOIN FETCH r.job j WHERE j.user.id = :userId")
    List<JobReports> findByJobUserId(@Param("userId") Long userId);
}
