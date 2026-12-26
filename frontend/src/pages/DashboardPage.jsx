import { useCallback, useMemo, useRef, useState } from "react";
import useJobSocket from "../hooks/useJobSocket.js";
import AppHeader from "../components/AppHeader.jsx";
import MetricsPanel from "../components/MetricsPanel.jsx";
import UploadForm from "../components/UploadForm.jsx";
import JobCard from "../components/JobCard.jsx";
import JobDetailModal from "../components/JobDetailModal.jsx";
import ConfirmDialog from "../components/ConfirmDialog.jsx";
import Toast from "../components/Toast.jsx";
import { JOB_TYPE_OPTIONS } from "../constants/labels.js";
import { formatApiError } from "../utils/validation.js";

const STATUS_TABS = [
  { value: "ALL", label: "Tất cả" },
  { value: "IN_PROGRESS", label: "Đang phân tích" },
  { value: "COMPLETED", label: "Hoàn tất" },
  { value: "FAILED", label: "Xử lý thất bại" },
];

const TYPE_FILTER_OPTIONS = [
  { value: "ALL", label: "Mọi loại tài liệu" },
  ...JOB_TYPE_OPTIONS,
];

function DashboardPage({ user, currentPath, onNavigate, onLogout, onRefreshUser }) {
  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [typeFilter, setTypeFilter] = useState("ALL");
  const [searchQuery, setSearchQuery] = useState("");
  const [selectedJob, setSelectedJob] = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [deleting, setDeleting] = useState(false);
  const [toast, setToast] = useState(null);
  const fileNameInputRef = useRef(null);

  const {
    jobs,
    pageSize,
    totalElements,
    totalPages,
    stats,
    loading,
    error,
    submitting,
    wsConnected,
    submitJob,
    removeJob,
    refresh,
  } = useJobSocket({ enabled: true, page, statusFilter });

  const showToast = useCallback((message, type = "success") => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 3500);
  }, []);

  const activeCount = useMemo(
    () => jobs.filter((j) => j.status !== "COMPLETED" && j.status !== "FAILED").length,
    [jobs]
  );

  const filteredJobs = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return jobs.filter((j) => {
      if (statusFilter === "IN_PROGRESS") {
        if (j.status === "COMPLETED" || j.status === "FAILED") return false;
      }
      if (typeFilter !== "ALL" && j.jobType !== typeFilter) return false;
      if (q && !j.fileName?.toLowerCase().includes(q)) return false;
      return true;
    });
  }, [jobs, statusFilter, typeFilter, searchQuery]);

  const handleStatusChange = (nextStatus) => {
    setStatusFilter(nextStatus);
    setPage(0);
  };

  const handleSubmit = async (payload) => {
    const created = await submitJob(payload);
    await onRefreshUser();
    setPage(0);
    showToast(
      `Đã tiếp nhận "${created?.fileName || payload.fileName}" và bắt đầu phân tích.`,
      "success"
    );
  };

  const handleViewReport = useCallback((job) => {
    setSelectedJob(job);
  }, []);

  const handleRequestDelete = useCallback((job) => {
    setDeleteTarget(job);
  }, []);

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    try {
      await removeJob(deleteTarget.id);
      showToast(`Đã xóa tài liệu "${deleteTarget.fileName}".`, "success");
    } catch (err) {
      showToast(formatApiError(err), "error");
    } finally {
      setDeleting(false);
      setDeleteTarget(null);
    }
  };

  const handleFocusUpload = () => {
    fileNameInputRef.current?.focus();
    fileNameInputRef.current?.scrollIntoView({ behavior: "smooth", block: "center" });
  };

  const quotaExceeded =
    typeof user.dailyQuotaUsed === "number" &&
    typeof user.dailyQuotaLimit === "number" &&
    user.dailyQuotaUsed >= user.dailyQuotaLimit;

  return (
    <div className="dashboard">
      <AppHeader
        user={user}
        currentPath={currentPath}
        onNavigate={onNavigate}
        onLogout={onLogout}
        wsConnected={wsConnected}
      />

      <MetricsPanel
        user={user}
        jobsCount={totalElements}
        activeCount={activeCount}
        stats={stats}
      />

      {error && (
        <div className="alert-error alert-with-action">
          <span>{error}</span>
          <button type="button" className="btn btn-secondary btn-sm" onClick={refresh}>
            Thử lại
          </button>
        </div>
      )}

      <div className="dashboard-main">
        <UploadForm
          onSubmit={handleSubmit}
          submitting={submitting}
          quotaExceeded={quotaExceeded}
          fileNameInputRef={fileNameInputRef}
        />

        <section className="panel">
          <div className="board-header">
            <div>
              <h2>Danh sách tài liệu ({totalElements})</h2>
              <p className="panel-subtitle">
                Tiến độ và kết quả phân tích sẽ tự động cập nhật ngay khi có thay đổi.
              </p>
            </div>
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={refresh}
              disabled={loading}
            >
              {loading ? "Đang tải..." : "Làm mới"}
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
              {TYPE_FILTER_OPTIONS.map((opt) => (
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
                  onClick={() => handleStatusChange(tab.value)}
                >
                  {tab.label}
                </button>
              ))}
            </div>
          </div>

          {loading && jobs.length === 0 ? (
            <div className="dlq-empty">
              <div className="spinner" />
              <p>Đang tải danh sách tài liệu của bạn...</p>
            </div>
          ) : filteredJobs.length === 0 ? (
            <div className="empty-state">
              <div className="empty-title">
                {jobs.length === 0
                  ? "Chưa có tài liệu nào được phân tích"
                  : "Không tìm thấy tài liệu phù hợp"}
              </div>
              <p>
                {jobs.length === 0
                  ? "Hãy tải lên tài liệu đầu tiên hoặc chọn mẫu có sẵn để trải nghiệm ngay."
                  : "Thử thay đổi bộ lọc trạng thái, loại phân tích hoặc từ khóa tìm kiếm."}
              </p>
              {jobs.length === 0 && (
                <button
                  type="button"
                  className="btn btn-primary btn-sm"
                  style={{ marginTop: 14 }}
                  onClick={handleFocusUpload}
                >
                  Tải lên tài liệu đầu tiên
                </button>
              )}
            </div>
          ) : (
            <div className="jobs-grid">
              {filteredJobs.map((job) => (
                <JobCard
                  key={job.id}
                  job={job}
                  onViewReport={handleViewReport}
                  onDelete={handleRequestDelete}
                />
              ))}
            </div>
          )}

          {totalPages > 1 && (
            <div className="pagination-bar">
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                disabled={page <= 0 || loading}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
              >
                ← Trang trước
              </button>
              <span className="pagination-info">
                Trang {page + 1} / {totalPages}
                {pageSize > 0 ? ` · ${pageSize} tài liệu/trang` : ""}
              </span>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                disabled={page + 1 >= totalPages || loading}
                onClick={() => setPage((p) => p + 1)}
              >
                Trang sau →
              </button>
            </div>
          )}
        </section>
      </div>

      <JobDetailModal
        jobId={selectedJob?.id}
        initialJob={selectedJob}
        onClose={() => setSelectedJob(null)}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Xóa tài liệu này?"
        message={`Tài liệu "${deleteTarget?.fileName}" cùng báo cáo đánh giá đi kèm sẽ bị xóa vĩnh viễn và không thể khôi phục.`}
        confirmLabel="Xóa tài liệu"
        loading={deleting}
        onConfirm={handleConfirmDelete}
        onCancel={() => setDeleteTarget(null)}
      />

      <Toast toast={toast} onDismiss={() => setToast(null)} />
    </div>
  );
}

export default DashboardPage;
