import { useCallback, useMemo, useState } from "react";
import useJobSocket from "../hooks/useJobSocket.js";
import MetricsPanel from "../components/MetricsPanel.jsx";
import UploadForm from "../components/UploadForm.jsx";
import JobCard from "../components/JobCard.jsx";

const STATUS_TABS = [
  { value: "ALL", label: "Tất cả" },
  { value: "IN_PROGRESS", label: "Đang xử lý" },
  { value: "COMPLETED", label: "Hoàn tất" },
  { value: "FAILED", label: "Thất bại" },
];

const TYPE_OPTIONS = [
  { value: "ALL", label: "Mọi loại tài liệu" },
  { value: "CV_SCORING", label: "CV Scoring" },
  { value: "CONTRACT_AUDIT", label: "Contract Audit" },
  { value: "INVOICE_OCR", label: "Invoice OCR" },
];

function formatPrettyJson(raw) {
  if (!raw) return "{}";
  try {
    return JSON.stringify(JSON.parse(raw), null, 2);
  } catch {
    return raw;
  }
}

function DashboardPage({ user, onLogout, onRefreshUser, onOpenAdminDlq }) {
  const {
    jobs,
    stats,
    error,
    submitting,
    wsConnected,
    submitJob,
    removeJob,
    refresh,
  } = useJobSocket({ enabled: true });

  const [statusFilter, setStatusFilter] = useState("ALL");
  const [typeFilter, setTypeFilter] = useState("ALL");
  const [searchQuery, setSearchQuery] = useState("");
  const [selectedJob, setSelectedJob] = useState(null);
  const [copied, setCopied] = useState(false);

  const activeCount = useMemo(
    () => jobs.filter((j) => j.status !== "COMPLETED" && j.status !== "FAILED").length,
    [jobs]
  );

  const filteredJobs = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return jobs.filter((j) => {
      if (statusFilter === "IN_PROGRESS") {
        if (j.status === "COMPLETED" || j.status === "FAILED") return false;
      } else if (statusFilter !== "ALL" && j.status !== statusFilter) {
        return false;
      }
      if (typeFilter !== "ALL" && j.jobType !== typeFilter) return false;
      if (q && !j.fileName?.toLowerCase().includes(q)) return false;
      return true;
    });
  }, [jobs, statusFilter, typeFilter, searchQuery]);

  const handleSubmit = async (payload) => {
    await submitJob(payload);
    await onRefreshUser();
  };

  const handleViewReport = useCallback((job) => {
    setCopied(false);
    setSelectedJob(job);
  }, []);

  const handleDelete = useCallback(
    (jobId) => {
      void removeJob(jobId);
    },
    [removeJob]
  );

  const handleCopyJson = async () => {
    if (!selectedJob?.report?.extractedJson) return;
    try {
      await navigator.clipboard.writeText(formatPrettyJson(selectedJob.report.extractedJson));
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      setCopied(false);
    }
  };

  const initials = (user.fullName || user.email || "U").slice(0, 2).toUpperCase();

  return (
    <div className="dashboard">
      <header className="topbar">
        <div className="brand">
          <div className="brand-logo" aria-hidden="true">DF</div>
          <div>
            <h1>DocuFlow AI</h1>
            <div className="live-indicator">
              <span className={`live-dot ${wsConnected ? "online" : "offline"}`} />
              <span>{wsConnected ? "Kết nối thời gian thực" : "Đang kết nối lại..."}</span>
            </div>
          </div>
        </div>

        <div className="user-bar">
          {user.role === "ADMIN" && onOpenAdminDlq && (
            <button type="button" className="btn btn-danger btn-sm" onClick={onOpenAdminDlq}>
              Quản trị DLQ
            </button>
          )}
          <div className="user-chip">
            <div className="user-avatar" aria-hidden="true">{initials}</div>
            <div className="user-info">
              <div className="user-email">{user.fullName || user.email}</div>
              <div className="user-meta">
                {user.email} · <span className={`tier-inline tier-${user.tier}`}>{user.tier}</span>
              </div>
            </div>
          </div>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onLogout}>
            Đăng xuất
          </button>
        </div>
      </header>

      <MetricsPanel
        user={user}
        jobsCount={jobs.length}
        activeCount={activeCount}
        stats={stats}
      />

      {error && <div className="alert-error">Không thể đồng bộ dữ liệu: {error}</div>}

      <div className="dashboard-main">
        <UploadForm onSubmit={handleSubmit} submitting={submitting} />

        <section className="panel">
          <div className="board-header">
            <div>
              <h2>Tài liệu của bạn ({filteredJobs.length})</h2>
              <p className="panel-subtitle">
                Tiến độ xử lý và báo cáo AI được cập nhật tự động không cần tải lại trang.
              </p>
            </div>
            <button type="button" className="btn btn-secondary btn-sm" onClick={refresh}>
              Làm mới
            </button>
          </div>

          <div className="board-toolbar">
            <input
              type="search"
              className="search-input"
              placeholder="Tìm theo tên tài liệu..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
            />
            <select
              className="type-select"
              value={typeFilter}
              onChange={(e) => setTypeFilter(e.target.value)}
            >
              {TYPE_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
            <div className="filter-tabs">
              {STATUS_TABS.map((tab) => (
                <button
                  key={tab.value}
                  type="button"
                  className={`filter-tab ${statusFilter === tab.value ? "active" : ""}`}
                  onClick={() => setStatusFilter(tab.value)}
                >
                  {tab.label}
                </button>
              ))}
            </div>
          </div>

          {filteredJobs.length === 0 ? (
            <div className="empty-state">
              <div className="empty-title">
                {jobs.length === 0 ? "Chưa có tài liệu nào" : "Không tìm thấy tài liệu phù hợp"}
              </div>
              <p>
                {jobs.length === 0
                  ? "Hãy tải tệp hoặc dán nội dung ở cột bên trái để bắt đầu phân tích bằng AI."
                  : "Thử thay đổi bộ lọc trạng thái, loại tài liệu hoặc từ khóa tìm kiếm."}
              </p>
            </div>
          ) : (
            <div className="jobs-grid">
              {filteredJobs.map((job) => (
                <JobCard
                  key={job.id}
                  job={job}
                  onViewReport={handleViewReport}
                  onDelete={handleDelete}
                />
              ))}
            </div>
          )}
        </section>
      </div>

      {selectedJob && (
        <div className="modal-backdrop" onClick={() => setSelectedJob(null)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <div>
                <h3>{selectedJob.fileName}</h3>
                <div className="modal-meta">
                  <span className="badge badge-type">{selectedJob.jobType}</span>
                  {selectedJob.processingTimeMs != null && (
                    <span>Thời gian xử lý: {(selectedJob.processingTimeMs / 1000).toFixed(2)}s</span>
                  )}
                </div>
              </div>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={() => setSelectedJob(null)}
              >
                Đóng
              </button>
            </div>

            <div className="report-score-banner">
              <div>
                <div className="report-score-label">Điểm đánh giá AI</div>
                <div className="report-score-number">
                  {selectedJob.report?.score ?? 0}
                  <span> / 100</span>
                </div>
              </div>
              <div className="report-score-bar">
                <div
                  className="progress-fill fill-success"
                  style={{ width: `${selectedJob.report?.score ?? 0}%` }}
                />
              </div>
            </div>

            <div className="report-section">
              <h4>Tóm tắt phân tích</h4>
              <p className="report-summary">{selectedJob.report?.summary}</p>
            </div>

            <div className="report-section">
              <div className="label-row">
                <h4>Dữ liệu trích xuất (JSON)</h4>
                <button type="button" className="btn btn-secondary btn-sm" onClick={handleCopyJson}>
                  {copied ? "Đã sao chép!" : "Sao chép JSON"}
                </button>
              </div>
              <pre className="json-box">{formatPrettyJson(selectedJob.report?.extractedJson)}</pre>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

export default DashboardPage;
