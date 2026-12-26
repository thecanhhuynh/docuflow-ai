import { memo } from "react";

const JOB_TYPE_LABELS = {
  CV_SCORING: "CV Scoring",
  CONTRACT_AUDIT: "Contract Audit",
  INVOICE_OCR: "Invoice OCR",
};

const STATUS_LABELS = {
  QUEUED: "Đang chờ",
  EXTRACTING: "Trích xuất",
  ANALYZING: "Đang phân tích",
  COMPLETED: "Hoàn tất",
  FAILED: "Thất bại",
};

function formatDateTime(iso) {
  if (!iso) return "";
  try {
    return new Date(iso).toLocaleString("vi-VN", {
      hour: "2-digit",
      minute: "2-digit",
      day: "2-digit",
      month: "2-digit",
    });
  } catch {
    return "";
  }
}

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
        <span className={`badge badge-${job.status}`}>
          {STATUS_LABELS[job.status] || job.status}
        </span>
      </div>

      <div className="job-meta-row">
        <span className="badge badge-type">{JOB_TYPE_LABELS[job.jobType] || job.jobType}</span>
        {job.createdAt && <span className="job-time">{formatDateTime(job.createdAt)}</span>}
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

      {isFailed && job.errorMessage && (
        <div className="job-error-msg" title={job.errorMessage}>
          {job.errorMessage}
        </div>
      )}

      {isCompleted && job.report?.summary && (
        <p className="job-summary-preview">{job.report.summary}</p>
      )}

      <div className="job-card-footer">
        <div className="job-score-wrap">
          {job.report ? (
            <span className="job-score">
              {job.report.score}
              <span className="job-score-max">/100</span>
            </span>
          ) : (
            <span className="job-pending-label">
              {isInProgress ? "AI đang xử lý..." : "Không có báo cáo"}
            </span>
          )}
          {job.processingTimeMs != null && job.processingTimeMs > 0 && (
            <span className="job-duration">{(job.processingTimeMs / 1000).toFixed(1)}s</span>
          )}
        </div>

        <div className="job-card-actions">
          <button
            type="button"
            className={`btn ${job.report ? "btn-primary" : "btn-secondary"} btn-sm`}
            onClick={() => onViewReport(job)}
          >
            {job.report ? "Xem báo cáo" : "Chi tiết"}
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
