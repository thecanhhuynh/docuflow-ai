import { useEffect, useState } from "react";
import { fetchJobDetail } from "../api/jobApi.js";
import {
  formatDuration,
  formatFullDateTime,
  getJobTypeLabel,
  getScoreRating,
  getStatusLabel,
} from "../constants/labels.js";
import { formatApiError } from "../utils/validation.js";

function formatPrettyJson(raw) {
  if (!raw) return "{}";
  try {
    return JSON.stringify(JSON.parse(raw), null, 2);
  } catch {
    return raw;
  }
}

function JobDetailModal({ jobId, initialJob, isAdminView = false, onClose }) {
  const [job, setJob] = useState(initialJob || null);
  const [loading, setLoading] = useState(Boolean(jobId));
  const [error, setError] = useState(null);
  const [showTechnical, setShowTechnical] = useState(isAdminView);
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    if (!jobId) return;
    let cancelled = false;

    const loadDetail = async () => {
      try {
        const fresh = await fetchJobDetail(jobId);
        if (!cancelled) {
          setJob(fresh);
          setError(null);
        }
      } catch (err) {
        if (!cancelled) setError(formatApiError(err));
      } finally {
        if (!cancelled) setLoading(false);
      }
    };

    void loadDetail();
    return () => {
      cancelled = true;
    };
  }, [jobId]);

  if (!jobId) return null;

  const handleCopyJson = async () => {
    if (!job?.report?.extractedJson) return;
    try {
      await navigator.clipboard.writeText(formatPrettyJson(job.report.extractedJson));
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      setCopied(false);
    }
  };

  const handleRetryFetch = async () => {
    setLoading(true);
    setError(null);
    try {
      const fresh = await fetchJobDetail(jobId);
      setJob(fresh);
    } catch (err) {
      setError(formatApiError(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-card" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <div>
            <h3>{job?.fileName || "Kết quả phân tích tài liệu"}</h3>
            <div className="modal-meta">
              {job?.jobType && <span className="badge badge-type">{getJobTypeLabel(job.jobType)}</span>}
              {job?.status && (
                <span className={`badge badge-${job.status}`}>{getStatusLabel(job.status)}</span>
              )}
              {job?.processingTimeMs != null && job.processingTimeMs > 0 && (
                <span>Thời gian xử lý: {formatDuration(job.processingTimeMs)}</span>
              )}
            </div>
          </div>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onClose}>
            Đóng
          </button>
        </div>

        {loading && !job?.report?.extractedJson && (
          <div className="dlq-empty" style={{ padding: "24px 0" }}>
            <div className="spinner" />
            <p>Đang tải báo cáo chi tiết...</p>
          </div>
        )}

        {error && (
          <div className="alert-error alert-with-action">
            <span>{error}</span>
            <button type="button" className="btn btn-secondary btn-sm" onClick={handleRetryFetch}>
              Thử lại
            </button>
          </div>
        )}

        {job && (
          <>
            {job.status === "FAILED" && (
              <div className="alert-error" style={{ marginBottom: 16 }}>
                <strong>Không thể hoàn tất phân tích.</strong>{" "}
                {isAdminView && job.errorMessage
                  ? `Chi tiết hệ thống: ${job.errorMessage}`
                  : "Vui lòng kiểm tra lại nội dung tài liệu hoặc gửi phân tích lại sau."}
              </div>
            )}

            {job.report ? (
              <>
                <div className="report-score-banner">
                  <div className="report-score-head">
                    <div>
                      <div className="report-score-label">Kết quả đánh giá</div>
                      <div className="report-score-number">
                        {job.report.score ?? 0}
                        <span> / 100 điểm</span>
                      </div>
                    </div>
                    <span className="score-rating-pill">
                      {getScoreRating(job.report.score)}
                    </span>
                  </div>
                  <div className="report-score-bar">
                    <div
                      className="progress-fill fill-success"
                      style={{ width: `${job.report.score ?? 0}%` }}
                    />
                  </div>
                </div>

                <div className="report-section">
                  <h4>Nhận xét tổng quan</h4>
                  <p className="report-summary">{job.report.summary}</p>
                </div>
              </>
            ) : (
              !loading && (
                <div className="empty-state" style={{ marginBottom: 16, padding: "24px 16px" }}>
                  {job.status === "FAILED"
                    ? "Tài liệu chưa có báo cáo đánh giá."
                    : "Tài liệu đang trong quá trình xử lý. Kết quả sẽ tự động hiển thị khi hoàn tất."}
                </div>
              )
            )}

            {/* Progressive Disclosure: Chi tiết kỹ thuật & dữ liệu trích xuất */}
            <div className="tech-disclosure">
              <button
                type="button"
                className="tech-toggle-btn"
                onClick={() => setShowTechnical((v) => !v)}
              >
                <span>{showTechnical ? "Ẩn chi tiết kỹ thuật" : "Xem chi tiết kỹ thuật"}</span>
                <span>{showTechnical ? "▲" : "▼"}</span>
              </button>

              {showTechnical && (
                <div className="tech-disclosure-body">
                  <div className="detail-meta-grid">
                    <div>
                      <span className="detail-meta-label">Mã yêu cầu</span>
                      <span className="dlq-mono">{job.id}</span>
                    </div>
                    <div>
                      <span className="detail-meta-label">Thời điểm gửi</span>
                      <span>{formatFullDateTime(job.createdAt)}</span>
                    </div>
                    <div>
                      <span className="detail-meta-label">Hoàn tất lúc</span>
                      <span>{formatFullDateTime(job.completedAt)}</span>
                    </div>
                    <div>
                      <span className="detail-meta-label">Tiến độ</span>
                      <span>{job.progress ?? 0}%</span>
                    </div>
                  </div>

                  {job.errorMessage && !isAdminView && (
                    <div className="alert-warn" style={{ marginBottom: 12 }}>
                      <strong>Thông tin lỗi kỹ thuật:</strong> {job.errorMessage}
                    </div>
                  )}

                  {job.report?.extractedJson && (
                    <div className="report-section" style={{ marginBottom: 0 }}>
                      <div className="label-row">
                        <h4>Dữ liệu trích xuất chi tiết</h4>
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          onClick={handleCopyJson}
                        >
                          {copied ? "Đã sao chép!" : "Sao chép dữ liệu chi tiết"}
                        </button>
                      </div>
                      <pre className="json-box">
                        {formatPrettyJson(job.report.extractedJson)}
                      </pre>
                    </div>
                  )}
                </div>
              )}
            </div>
          </>
        )}
      </div>
    </div>
  );
}

export default JobDetailModal;
