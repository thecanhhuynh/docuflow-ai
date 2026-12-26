import { useEffect, useState } from "react";
import { fetchJobDetail } from "../api/jobApi.js";
import { formatApiError } from "../utils/validation.js";

function formatPrettyJson(raw) {
  if (!raw) return "{}";
  try {
    return JSON.stringify(JSON.parse(raw), null, 2);
  } catch {
    return raw;
  }
}

function formatDateTime(iso) {
  if (!iso) return "—";
  try {
    return new Date(iso).toLocaleString("vi-VN");
  } catch {
    return iso;
  }
}

function JobDetailModal({ jobId, initialJob, onClose }) {
  const [job, setJob] = useState(initialJob || null);
  const [loading, setLoading] = useState(Boolean(jobId));
  const [error, setError] = useState(null);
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
            <h3>{job?.fileName || "Chi tiết tài liệu"}</h3>
            <div className="modal-meta">
              {job?.jobType && <span className="badge badge-type">{job.jobType}</span>}
              {job?.status && <span className={`badge badge-${job.status}`}>{job.status}</span>}
              {job?.processingTimeMs != null && (
                <span>Xử lý: {(job.processingTimeMs / 1000).toFixed(2)}s</span>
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
            <p>Đang tải chi tiết báo cáo từ máy chủ...</p>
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
            <div className="detail-meta-grid">
              <div>
                <span className="detail-meta-label">Mã Job</span>
                <span className="dlq-mono">{job.id}</span>
              </div>
              <div>
                <span className="detail-meta-label">Thời điểm tạo</span>
                <span>{formatDateTime(job.createdAt)}</span>
              </div>
              <div>
                <span className="detail-meta-label">Hoàn tất lúc</span>
                <span>{formatDateTime(job.completedAt)}</span>
              </div>
              <div>
                <span className="detail-meta-label">Tiến độ</span>
                <span>{job.progress ?? 0}%</span>
              </div>
            </div>

            {job.errorMessage && (
              <div className="alert-error" style={{ marginTop: 12 }}>
                <strong>Chi tiết lỗi:</strong> {job.errorMessage}
              </div>
            )}

            {job.report ? (
              <>
                <div className="report-score-banner">
                  <div>
                    <div className="report-score-label">Điểm đánh giá AI</div>
                    <div className="report-score-number">
                      {job.report.score ?? 0}
                      <span> / 100</span>
                    </div>
                  </div>
                  <div className="report-score-bar">
                    <div
                      className="progress-fill fill-success"
                      style={{ width: `${job.report.score ?? 0}%` }}
                    />
                  </div>
                </div>

                <div className="report-section">
                  <h4>Tóm tắt phân tích</h4>
                  <p className="report-summary">{job.report.summary}</p>
                </div>

                <div className="report-section">
                  <div className="label-row">
                    <h4>Dữ liệu trích xuất (JSON)</h4>
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={handleCopyJson}
                    >
                      {copied ? "Đã sao chép!" : "Sao chép JSON"}
                    </button>
                  </div>
                  <pre className="json-box">
                    {formatPrettyJson(job.report.extractedJson)}
                  </pre>
                </div>
              </>
            ) : (
              !loading && (
                <div className="empty-state" style={{ marginTop: 12, padding: "24px 16px" }}>
                  Tài liệu này chưa có báo cáo kết quả.
                </div>
              )
            )}
          </>
        )}
      </div>
    </div>
  );
}

export default JobDetailModal;
