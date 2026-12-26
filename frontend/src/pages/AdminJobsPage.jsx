import { useMemo, useState } from "react";
import useAdminJobs from "../hooks/useAdminJobs.js";
import AppHeader from "../components/AppHeader.jsx";
import JobDetailModal from "../components/JobDetailModal.jsx";
import ConfirmDialog from "../components/ConfirmDialog.jsx";
import Toast from "../components/Toast.jsx";
import { formatApiError } from "../utils/validation.js";

const STATUS_FILTERS = [
  { value: "ALL", label: "Tất cả" },
  { value: "COMPLETED", label: "Hoàn tất" },
  { value: "FAILED", label: "Thất bại" },
  { value: "QUEUED", label: "Đang chờ" },
];

function AdminJobsPage({ user, currentPath, onNavigate, onLogout }) {
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState("");
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [detailTarget, setDetailTarget] = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [toast, setToast] = useState(null);

  const {
    jobs,
    pageSize,
    totalElements,
    totalPages,
    loading,
    error,
    deletingId,
    liveStats,
    wsConnected,
    refresh,
    removeJob,
  } = useAdminJobs({ enabled: user?.role === "ADMIN", page });

  const showToast = (message, type = "success") => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 3500);
  };

  const filteredJobs = useMemo(() => {
    const q = search.trim().toLowerCase();
    return jobs.filter((j) => {
      if (statusFilter !== "ALL" && j.status !== statusFilter) return false;
      if (q && !j.fileName?.toLowerCase().includes(q) && !j.id?.toLowerCase().includes(q)) {
        return false;
      }
      return true;
    });
  }, [jobs, search, statusFilter]);

  const completedInPage = jobs.filter((j) => j.status === "COMPLETED").length;
  const failedInPage = jobs.filter((j) => j.status === "FAILED").length;

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    try {
      await removeJob(deleteTarget.id);
      showToast(`Đã xóa job "${deleteTarget.fileName}".`, "success");
    } catch (err) {
      showToast(formatApiError(err), "error");
    } finally {
      setDeleteTarget(null);
    }
  };

  return (
    <div className="dashboard">
      <AppHeader
        user={user}
        currentPath={currentPath}
        onNavigate={onNavigate}
        onLogout={onLogout}
        wsConnected={wsConnected}
        subtitle={
          wsConnected
            ? "Admin Monitor · Live /topic/admin-stats"
            : "Admin Monitor · Đang kết nối..."
        }
      />

      <div className="metrics-grid">
        <div className="metric-card">
          <div className="metric-top">
            <span className="metric-label">Job đang chạy (Realtime)</span>
            <span className="tier-pill tier-PRO">LIVE</span>
          </div>
          <div className="metric-value">{liveStats.activeJobs}</div>
          <div className="metric-sub">
            {liveStats.timestamp
              ? `Cập nhật: ${new Date(liveStats.timestamp).toLocaleTimeString("vi-VN")}`
              : "Lắng nghe từ /topic/admin-stats"}
          </div>
        </div>

        <div className="metric-card">
          <div className="metric-top">
            <span className="metric-label">Tổng Jobs toàn hệ thống</span>
          </div>
          <div className="metric-value">{totalElements}</div>
          <div className="metric-sub">
            Trang {page + 1} / {Math.max(totalPages, 1)}
          </div>
        </div>

        <div className="metric-card">
          <div className="metric-top">
            <span className="metric-label">Hoàn tất (trang hiện tại)</span>
          </div>
          <div className="metric-value">{completedInPage}</div>
          <div className="metric-sub">Trên tổng {jobs.length} bản ghi trang này</div>
        </div>

        <div className="metric-card">
          <div className="metric-top">
            <span className="metric-label">Thất bại (trang hiện tại)</span>
          </div>
          <div className="metric-value">{failedInPage}</div>
          <div className="metric-sub">
            <button
              type="button"
              className="link-inline"
              onClick={() => onNavigate("/admin/dlq")}
            >
              Mở Hàng đợi lỗi (DLQ) →
            </button>
          </div>
        </div>
      </div>

      {error && (
        <div className="alert-error alert-with-action">
          <span>{error}</span>
          <button type="button" className="btn btn-secondary btn-sm" onClick={refresh}>
            Thử lại
          </button>
        </div>
      )}

      <section className="panel">
        <div className="board-header">
          <div>
            <h2>Toàn bộ Jobs hệ thống ({totalElements})</h2>
            <p className="panel-subtitle">
              Theo dõi, kiểm tra báo cáo chi tiết và quản lý toàn bộ tác vụ AI trên hệ thống.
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
            placeholder="Tìm theo tên file hoặc Job ID..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <div className="filter-tabs">
            {STATUS_FILTERS.map((tab) => (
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

        {loading && jobs.length === 0 ? (
          <div className="dlq-empty">
            <div className="spinner" />
            <p>Đang tải danh sách jobs toàn hệ thống...</p>
          </div>
        ) : filteredJobs.length === 0 ? (
          <div className="empty-state">
            <div className="empty-title">Không có job nào phù hợp</div>
            <p>Thử đổi bộ lọc trạng thái hoặc chuyển trang khác.</p>
          </div>
        ) : (
          <div className="dlq-table-wrapper">
            <table className="dlq-table">
              <thead>
                <tr>
                  <th>Job ID</th>
                  <th>Tài liệu</th>
                  <th>Loại</th>
                  <th>Trạng thái</th>
                  <th>Điểm</th>
                  <th>Thời gian xử lý</th>
                  <th>Tạo lúc</th>
                  <th>Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {filteredJobs.map((job) => (
                  <tr key={job.id}>
                    <td className="dlq-mono">{job.id.slice(0, 8)}…</td>
                    <td className="admin-filename">{job.fileName}</td>
                    <td>
                      <span className="dlq-tag">{job.jobType}</span>
                    </td>
                    <td>
                      <span className={`badge badge-${job.status}`}>
                        {job.status} ({job.progress ?? 0}%)
                      </span>
                    </td>
                    <td>
                      {job.report ? (
                        <strong>{job.report.score}/100</strong>
                      ) : (
                        <span className="dlq-mono">—</span>
                      )}
                    </td>
                    <td className="dlq-mono">
                      {job.processingTimeMs != null
                        ? `${(job.processingTimeMs / 1000).toFixed(2)}s`
                        : "—"}
                    </td>
                    <td className="dlq-mono">
                      {job.createdAt ? new Date(job.createdAt).toLocaleString("vi-VN") : "—"}
                    </td>
                    <td>
                      <div className="table-actions">
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          onClick={() => setDetailTarget(job)}
                        >
                          Chi tiết
                        </button>
                        <button
                          type="button"
                          className="btn btn-ghost-danger btn-sm"
                          disabled={deletingId === job.id}
                          onClick={() => setDeleteTarget(job)}
                        >
                          Xóa
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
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
              {pageSize > 0 ? ` · ${pageSize} mục/trang` : ""}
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

      <JobDetailModal
        jobId={detailTarget?.id}
        initialJob={detailTarget}
        onClose={() => setDetailTarget(null)}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Xác nhận xóa tài liệu"
        message={`Bạn có chắc muốn xóa vĩnh viễn job "${deleteTarget?.fileName}" (${deleteTarget?.id?.slice(0, 8)}…)?`}
        confirmLabel="Xóa job"
        loading={Boolean(deletingId)}
        onConfirm={handleConfirmDelete}
        onCancel={() => setDeleteTarget(null)}
      />

      <Toast toast={toast} onDismiss={() => setToast(null)} />
    </div>
  );
}

export default AdminJobsPage;
