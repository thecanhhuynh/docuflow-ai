import useAdminDlq from "../hooks/useAdminDlq.js";

function AdminDlqPage({ user, onBack, onLogout }) {
  const { failedJobs, loading, requeuingId, error, refreshDlq, requeueJob } = useAdminDlq({
    enabled: user?.role === "ADMIN",
  });

  return (
    <div className="dashboard">
      <header className="topbar">
        <div className="brand">
          <span className="login-badge" style={{ marginBottom: 0 }}>DocuFlow AI</span>
          <h1>Admin Dead Letter Queue (DLQ)</h1>
        </div>

        <div className="user-bar">
          <button type="button" className="btn btn-secondary btn-sm" onClick={onBack}>
            ← Quay lại Dashboard
          </button>
          <div className="user-info">
            <div className="user-email">{user.fullName || user.email}</div>
            <div className="user-meta">
              {user.email} · {user.role} · {user.tier}
            </div>
          </div>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onLogout}>
            Logout
          </button>
        </div>
      </header>

      {error && <div className="alert-error">DLQ Error: {error}</div>}

      <section className="panel">
        <div className="board-header">
          <div>
            <h2>Failed Jobs trong DLQ ({failedJobs.length})</h2>
            <p className="dlq-subtitle">
              Các job thất bại sau 3 lần thử. Bấm <strong>Re-queue</strong> để reset <code>retryCount = 0</code> và đẩy lại vào RabbitMQ.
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
          <div className="dlq-empty">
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
                      <td>{job.fileName}</td>
                      <td>
                        <span className="dlq-tag">{job.jobType}</span>
                      </td>
                      <td className="dlq-error-cell">{job.errorMessage || "Unknown error"}</td>
                      <td className="dlq-mono">
                        {job.createdAt ? new Date(job.createdAt).toLocaleString() : "—"}
                      </td>
                      <td>
                        <button
                          type="button"
                          className="btn btn-primary btn-sm"
                          disabled={isRequeuing}
                          onClick={() => requeueJob(job.id)}
                        >
                          {isRequeuing ? "Đang đẩy..." : "Re-queue"}
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}

export default AdminDlqPage;
