import { memo } from "react";
import {
  formatDuration,
  formatShortDateTime,
  getJobTypeLabel,
  getScoreRating,
  getStatusLabel,
} from "../constants/labels.js";

function JobCard({ job, onViewReport, onDelete }) {
  const isCompleted = job.status === "COMPLETED";
  const isFailed = job.status === "FAILED";
  const isInProgress = !isCompleted && !isFailed;
  const progress = job.progress ?? 0;

  return (
    <article className={`job-card ${isFailed ? "job-card-failed" : ""}`}>
      <div className="job-card-top">
        <div className="job-filename" title={job.fileName}>
          {job.fileName}
        </div>
        <span className={`badge badge-${job.status}`}>{getStatusLabel(job.status)}</span>
      </div>

      <div className="job-meta-row">
        <span className="badge badge-type">{getJobTypeLabel(job.jobType)}</span>
        {job.createdAt && <span className="job-time">{formatShortDateTime(job.createdAt)}</span>}
      </div>

      <div className="progress-wrap">
        <div className="progress-track">
          <div
            className={`progress-fill ${
              isCompleted ? "fill-success" : isFailed ? "fill-danger" : "fill-active"
            }`}
            style={{ width: `${progress}%` }}
          />
        </div>
        <span className="progress-text">{progress}%</span>
      </div>

      {isFailed && (
        <div className="job-error-msg">
          Không thể hoàn tất phân tích tài liệu này. Mở chi tiết để xem thêm thông tin.
        </div>
      )}

      {isCompleted && job.report?.summary && (
        <p className="job-summary-preview">{job.report.summary}</p>
      )}

      <div className="job-card-footer">
        <div className="job-score-wrap">
          {job.report ? (
            <>
              <span className="job-score">
                {job.report.score}
                <span className="job-score-max">/100</span>
              </span>
              <span className="score-rating-tag">{getScoreRating(job.report.score)}</span>
            </>
          ) : (
            <span className="job-pending-label">
              {isInProgress ? "Đang phân tích..." : "Chưa có kết quả"}
            </span>
          )}
          {job.processingTimeMs != null && job.processingTimeMs > 0 && (
            <span className="job-duration">{formatDuration(job.processingTimeMs)}</span>
          )}
        </div>

        <div className="job-card-actions">
          <button
            type="button"
            className={`btn ${job.report ? "btn-primary" : "btn-secondary"} btn-sm`}
            onClick={() => onViewReport(job)}
          >
            {job.report ? "Xem kết quả" : "Chi tiết"}
          </button>
          <button
            type="button"
            className="btn btn-ghost-danger btn-sm"
            onClick={() => onDelete(job)}
          >
            Xóa
          </button>
        </div>
      </div>
    </article>
  );
}

export default memo(JobCard);
