import {useCallback, useMemo, useState} from "react";
import useJobPolling from "../hooks/useJobPolling.js";
import useJobSocket from "../hooks/useJobSocket.js";
import MetricsPanel from "../components/MetricsPanel.jsx";
import UploadForm from "../components/UploadForm.jsx";
import JobCard from "../components/JobCard.jsx";

const STATUS_FILTERS = ["ALL", "COMPLETED", "QUEUED", "EXTRACTING", "ANALYZING", "FAILED"];

function DashboardPage({ user, pollingEnabled = true, onLogout, onRefreshUser, onOpenAdminDlq }) {
  // Mặc định dùng WebSocket STOMP (Giai đoạn 5), có nút chuyển về Polling 1s để đo so sánh Thí nghiệm A
  const [transportMode, setTransportMode] = useState("websocket");

  const socketState = useJobSocket({
    enabled: pollingEnabled && transportMode === "websocket",
  });
  const pollingState = useJobPolling({
    enabled: pollingEnabled && transportMode === "polling",
    intervalMs: 1000,
  });

  const activeFeed = transportMode === "websocket" ? socketState : pollingState;
  const {
    jobs,
    stats,
    error,
    submitting,
    submitJob,
    removeJob,
    generateSampleJobs,
  } = activeFeed;

  const [statusFilter, setStatusFilter] = useState("ALL");
  const [selectedJob, setSelectedJob] = useState(null);

  // Dữ liệu giả lập local phục vụ thí nghiệm React.memo (30-50 card) ở Bước 4.4
  const [mockJobs, setMockJobs] = useState([]);

  const allJobs = mockJobs.length > 0 ? mockJobs : jobs;

  const filteredJobs = useMemo(
      () => statusFilter === "ALL"
          ? allJobs
          : allJobs.filter((j) => j.status === statusFilter),
      [allJobs, statusFilter]
  )


  const handleSubmit = async (payload) => {
    await submitJob(payload);
    await onRefreshUser();
  };

  const handleGenerateSamples = async (count) => {
    await generateSampleJobs(count);
    await onRefreshUser();
  };

  const handleViewReport = useCallback((job) => {
    setSelectedJob(job);
  }, [])

  const handleDelete = useCallback(
      (jobId) => {
        if (jobId.startsWith("mock-")) {
          setMockJobs((prev) => prev.filter((j) => j.id !== jobId));
          return;
        }
        void removeJob(jobId);
      },
      [removeJob]
  );

  // Nút tạo 30 Job local để quan sát re-render ngay trên UI (không tốn quota DB)
  const handleSpawnMock30 = () => {
    const types = ["CV_SCORING", "CONTRACT_AUDIT", "INVOICE_OCR"];
    const created = Array.from({ length: 30 }, (_, i) => ({
      id: `mock-${i + 1}`,
      fileName: `benchmark_doc_${i + 1}.pdf`,
      jobType: types[i % types.length],
      status: i === 0 ? "QUEUED" : "COMPLETED",
      progress: i === 0 ? 0 : 100,
      report:
        i === 0
          ? null
          : {
              score: 70 + (i % 30),
              summary: `Mock analysis summary for document #${i + 1}`,
              extractedJson: JSON.stringify({ docIndex: i + 1 }),
            },
    }));
    setMockJobs(created);
  };

  // Cập nhật tiến độ CHỈ 1 job đầu tiên (0% -> 30% -> 70% -> 100%) để đo số lần re-render 29 card còn lại
  const handleStepFirstMockJob = () => {
    const steps = [
      { progress: 0, status: "QUEUED" },
      { progress: 30, status: "EXTRACTING" },
      { progress: 70, status: "ANALYZING" },
      { progress: 100, status: "COMPLETED" },
    ];
    setMockJobs((prev) => {
      if (prev.length === 0) return prev;
      const first = prev[0];
      const currentIdx = steps.findIndex((s) => s.progress === first.progress);
      const next = steps[(currentIdx + 1) % steps.length];
      return [{ ...first, ...next }, ...prev.slice(1)];
    });
  };

  return (
    <div className="dashboard">
      <header className="topbar">
        <div className="brand">
          <span className="login-badge" style={{ marginBottom: 0 }}>DocuFlow AI</span>
          <h1>Live Job Dashboard</h1>
        </div>

        <div className="user-bar">
          <div className="filter-tabs" title="Chuyển đổi chế độ để so sánh Thí nghiệm A">
            <button
              type="button"
              className={`filter-tab ${transportMode === "websocket" ? "active" : ""}`}
              onClick={() => setTransportMode("websocket")}
            >
              WebSocket (STOMP)
            </button>
            <button
              type="button"
              className={`filter-tab ${transportMode === "polling" ? "active" : ""}`}
              onClick={() => setTransportMode("polling")}
            >
              HTTP Polling (1s)
            </button>
          </div>
          <div className="user-info">
            <div className="user-email">{user.fullName || user.email}</div>
            <div className="user-meta">
              {user.email} · {user.role} · {user.tier}
            </div>
          </div>
          {user.role === "ADMIN" && onOpenAdminDlq && (
            <button type="button" className="btn btn-danger btn-sm" onClick={onOpenAdminDlq}>
              Admin DLQ
            </button>
          )}
          <button type="button" className="btn btn-secondary btn-sm" onClick={onLogout}>
            Logout
          </button>
        </div>
      </header>

      <MetricsPanel
        user={user}
        jobsCount={allJobs.length}
        stats={stats}
        transportMode={transportMode}
        pollCount={pollingState.pollCount}
        wsConnected={socketState.wsConnected}
        wsEventCount={socketState.wsEventCount}
      />

      {error && <div className="alert-error">API Error: {error}</div>}

      <div className="dashboard-main">
        <UploadForm
          onSubmit={handleSubmit}
          onGenerateSamples={handleGenerateSamples}
          submitting={submitting}
        />

        <section className="panel">
          <div className="board-header">
            <h2>Live Job Board ({filteredJobs.length})</h2>
            <div className="filter-tabs">
              {STATUS_FILTERS.map((st) => (
                <button
                  key={st}
                  type="button"
                  className={`filter-tab ${statusFilter === st ? "active" : ""}`}
                  onClick={() => setStatusFilter(st)}
                >
                  {st}
                </button>
              ))}
            </div>
          </div>

          <div className="benchmark-bar">
            <span>Thí nghiệm React.memo:</span>
            <button type="button" className="btn btn-secondary btn-sm" onClick={handleSpawnMock30}>
              Tạo 30 Job mẫu (Local)
            </button>
            {mockJobs.length > 0 && (
              <>
                <button
                  type="button"
                  className="btn btn-primary btn-sm"
                  onClick={handleStepFirstMockJob}
                >
                  Cập nhật tiến độ Job #1
                </button>
                <button
                  type="button"
                  className="btn btn-danger btn-sm"
                  onClick={() => setMockJobs([])}
                >
                  Quay lại dữ liệu thật
                </button>
              </>
            )}
          </div>

          {filteredJobs.length === 0 ? (
            <div className="empty-state">
              Chưa có job nào. Hãy nộp tài liệu ở cột bên trái hoặc bấm &quot;Tạo 30 Job mẫu (Local)&quot;.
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
              <h3>Báo cáo AI: {selectedJob.fileName}</h3>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={() => setSelectedJob(null)}
              >
                Đóng
              </button>
            </div>
            <p>
              <strong>Điểm:</strong> {selectedJob.report?.score}/100 ·{" "}
              <strong>Loại:</strong> {selectedJob.jobType}
            </p>
            <p style={{ marginTop: 8, color: "var(--text-muted)" }}>
              {selectedJob.report?.summary}
            </p>
            <h4 style={{ margin: "16px 0 8px" }}>Extracted JSON</h4>
            <pre className="json-box">{selectedJob.report?.extractedJson}</pre>
          </div>
        </div>
      )}
    </div>
  );
}

export default DashboardPage;
