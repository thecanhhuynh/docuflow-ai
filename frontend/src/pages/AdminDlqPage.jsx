import { useState } from "react";
import useAdminDlq from "../hooks/useAdminDlq.js";
import AppHeader from "../components/AppHeader.jsx";
import JobDetailModal from "../components/JobDetailModal.jsx";
import ConfirmDialog from "../components/ConfirmDialog.jsx";
import Toast from "../components/Toast.jsx";
import { formatShortDateTime, getJobTypeLabel } from "../constants/labels.js";

function AdminDlqPage({ user, currentPath, onNavigate, onLogout }) {
  const { failedJobs, loading, requeuingId, error, refreshDlq, requeueJob } = useAdminDlq({
    enabled: user?.role === "ADMIN",
  });

  const [detailTarget, setDetailTarget] = useState(null);
  const [confirmTarget, setConfirmTarget] = useState(null);
  const [confirmRetryAll, setConfirmRetryAll] = useState(false);
  const [retryingAll, setRetryingAll] = useState(false);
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
        `Đã gửi lại tài liệu "${confirmTarget.fileName}" để hệ thống phân tích lại.`,
        "success"
      );
    } catch (err) {
      showToast(err.message || "Chưa thể thử phân tích lại tài liệu này.", "error");
    } finally {
      setConfirmTarget(null);
    }
  };

  const handleConfirmRetryAll = async () => {
    setRetryingAll(true);
    let successCount = 0;
    let failCount = 0;
    const targets = [...failedJobs];

    for (const job of targets) {
      try {
        await requeueJob(job.id);
        successCount += 1;
      } catch {
        failCount += 1;
      }
    }

    setRetryingAll(false);
    setConfirmRetryAll(false);
    if (failCount === 0) {
      showToast(`Đã gửi lại thành công ${successCount} tài liệu để phân tích lại.`, "success");
    } else {
      showToast(
        `Đã gửi lại ${successCount} tài liệu, còn ${failCount} tài liệu gặp lỗi.`,
        "error"
      );
    }
  };

  return (
    <div className="dashboard">
      <AppHeader
        user={user}
        currentPath={currentPath}
        onNavigate={onNavigate}
        onLogout={onLogout}
        subtitle="Quản trị hệ thống · Danh sách cần xử lý lại"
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
            <h2>Danh sách tài liệu lỗi cần xử lý lại ({failedJobs.length})</h2>
            <p className="dlq-subtitle">
              Các tài liệu chưa thể phân tích sau nhiều lần thử tự động. Chọn{" "}
              <strong>Thử phân tích lại</strong> để hệ thống xử lý lại từ đầu.
            </p>
          </div>
          <div className="table-actions">
            {failedJobs.length > 1 && (
              <button
                type="button"
                className="btn btn-primary btn-sm"
                onClick={() => setConfirmRetryAll(true)}
                disabled={loading || retryingAll}
              >
                {retryingAll ? "Đang gửi lại..." : `Thử lại tất cả (${failedJobs.length})`}
              </button>
            )}
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={refreshDlq}
              disabled={loading || retryingAll}
            >
              {loading ? "Đang tải..." : "Làm mới"}
            </button>
          </div>
        </div>

        {loading && failedJobs.length === 0 ? (
          <div className="dlq-empty">
            <div className="spinner" />
            <p>Đang tải danh sách tài liệu cần xử lý lại...</p>
          </div>
        ) : failedJobs.length === 0 ? (
          <div className="empty-state">
            <div className="empty-title">Không có tài liệu nào bị lỗi</div>
            <p>Tất cả yêu cầu phân tích đều đang hoạt động ổn định.</p>
          </div>
        ) : (
          <div className="dlq-table-wrapper">
            <table className="dlq-table">
              <thead>
                <tr>
                  <th>Tài liệu</th>
                  <th>Loại phân tích</th>
                  <th>Nguyên nhân ghi nhận</th>
                  <th>Thời điểm gửi</th>
                  <th>Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {failedJobs.map((job) => {
                  const isRequeuing = requeuingId === job.id;
                  return (
                    <tr key={job.id}>
                      <td>
                        <div className="admin-filename">{job.fileName}</div>
                        <div className="dlq-mono" title={`Mã yêu cầu: ${job.id}`}>
                          Mã: {job.id.slice(0, 8)}…
                        </div>
                      </td>
                      <td>
                        <span className="dlq-tag">{getJobTypeLabel(job.jobType)}</span>
                      </td>
                      <td className="dlq-error-cell">
                        {job.errorMessage || "Lỗi gián đoạn khi phân tích"}
                      </td>
                      <td className="dlq-mono">{formatShortDateTime(job.createdAt)}</td>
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
                            disabled={isRequeuing || retryingAll}
                            onClick={() => setConfirmTarget(job)}
                          >
                            {isRequeuing ? "Đang gửi lại..." : "Thử phân tích lại"}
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
        isAdminView
        onClose={() => setDetailTarget(null)}
      />

      <ConfirmDialog
        open={Boolean(confirmTarget)}
        title="Thử phân tích lại tài liệu này?"
        message={`Hệ thống sẽ đưa tài liệu "${confirmTarget?.fileName}" vào xử lý lại từ đầu.`}
        confirmLabel="Thử phân tích lại"
        variant="primary"
        loading={Boolean(requeuingId)}
        onConfirm={handleConfirmRequeue}
        onCancel={() => setConfirmTarget(null)}
      />

      <ConfirmDialog
        open={confirmRetryAll}
        title="Thử phân tích lại toàn bộ tài liệu lỗi?"
        message={`Gửi lại tất cả ${failedJobs.length} tài liệu đang lỗi để hệ thống xử lý lại từ đầu?`}
        confirmLabel="Thử lại tất cả"
        variant="primary"
        loading={retryingAll}
        onConfirm={handleConfirmRetryAll}
        onCancel={() => setConfirmRetryAll(false)}
      />

      <Toast toast={toast} onDismiss={() => setToast(null)} />
    </div>
  );
}

export default AdminDlqPage;
