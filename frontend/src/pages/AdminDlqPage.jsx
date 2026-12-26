import { useState } from "react";
import useAdminDlq from "../hooks/useAdminDlq.js";
import AppHeader from "../components/AppHeader.jsx";
import JobDetailModal from "../components/JobDetailModal.jsx";
import ConfirmDialog from "../components/ConfirmDialog.jsx";
import Toast from "../components/Toast.jsx";

function AdminDlqPage({ user, currentPath, onNavigate, onLogout }) {
  const { failedJobs, loading, requeuingId, error, refreshDlq, requeueJob } = useAdminDlq({
    enabled: user?.role === "ADMIN",
  });

  const [detailTarget, setDetailTarget] = useState(null);
  const [confirmTarget, setConfirmTarget] = useState(null);
  const [toast, setToast] = useState(null);

  const showToast = (message, type = "success") => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 3500);
  };

  const handleConfirmRequeue = async () => {
    if (!confirmTarget) return;
    try {
      await requeueJob(confirmTarget.id);
      showToast(
        `Đã đẩy lại job "${confirmTarget.fileName}" vào RabbitMQ để xử lý lại.`,
        "success"
      );
    } catch (err) {
      showToast(err.message || "Không thể re-queue job.", "error");
    } finally {
      setConfirmTarget(null);
    }
  };

  return (
    <div className="dashboard">
      <AppHeader
        user={user}
        currentPath={currentPath}
        onNavigate={onNavigate}
        onLogout={onLogout}
        subtitle="Quản trị Dead Letter Queue (DLQ)"
      />

      {error && (
        <div className="alert-error alert-with-action">
          <span>{error}</span>
          <button type="button" className="btn btn-secondary btn-sm" onClick={refreshDlq}>
            Thử lại
          </button>
        </div>
      )}

      <section className="panel">
        <div className="board-header">
          <div>
            <h2>Hàng đợi lỗi – Dead Letter Queue ({failedJobs.length})</h2>
            <p className="dlq-subtitle">
              Các job thất bại sau 3 lần thử. Bấm <strong>Re-queue</strong> để reset{" "}
              <code>retryCount = 0</code> và đẩy ngược lại vào RabbitMQ.
            </p>
          </div>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={refreshDlq}
            disabled={loading}
          >
            {loading ? "Đang tải..." : "Làm mới"}
          </button>
        </div>

        {loading && failedJobs.length === 0 ? (
          <div className="dlq-empty">
            <div className="spinner" />
            <p>Đang tải danh sách job lỗi...</p>
          </div>
        ) : failedJobs.length === 0 ? (
          <div className="empty-state">
            <div className="empty-title">Hàng đợi lỗi trống</div>
            <p>Không có job nào trong Dead Letter Queue. Hệ thống đang hoạt động ổn định!</p>
          </div>
        ) : (
          <div className="dlq-table-wrapper">
            <table className="dlq-table">
              <thead>
                <tr>
                  <th>Job ID</th>
                  <th>Tài liệu</th>
                  <th>Loại</th>
                  <th>Lỗi cuối cùng</th>
                  <th>Thời điểm tạo</th>
                  <th>Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {failedJobs.map((job) => {
                  const isRequeuing = requeuingId === job.id;
                  return (
                    <tr key={job.id}>
                      <td className="dlq-mono">{job.id.slice(0, 8)}…</td>
                      <td className="admin-filename">{job.fileName}</td>
                      <td>
                        <span className="dlq-tag">{job.jobType}</span>
                      </td>
                      <td className="dlq-error-cell">{job.errorMessage || "Unknown error"}</td>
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
                            className="btn btn-primary btn-sm"
                            disabled={isRequeuing}
                            onClick={() => setConfirmTarget(job)}
                          >
                            {isRequeuing ? "Đang đẩy..." : "Re-queue"}
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <JobDetailModal
        jobId={detailTarget?.id}
        initialJob={detailTarget}
        onClose={() => setDetailTarget(null)}
      />

      <ConfirmDialog
        open={Boolean(confirmTarget)}
        title="Xác nhận chạy lại job (Re-queue)"
        message={`Đẩy lại job "${confirmTarget?.fileName}" vào hàng đợi RabbitMQ và đặt lại bộ đếm thử lại về 0?`}
        confirmLabel="Chạy lại ngay"
        variant="primary"
        loading={Boolean(requeuingId)}
        onConfirm={handleConfirmRequeue}
        onCancel={() => setConfirmTarget(null)}
      />

      <Toast toast={toast} onDismiss={() => setToast(null)} />
    </div>
  );
}

export default AdminDlqPage;
