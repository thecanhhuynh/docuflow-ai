function MetricsPanel({ user, jobsCount, stats, pollCount }) {
  const avgScore =
    typeof stats?.overallAverageScore === "number"
      ? stats.overallAverageScore.toFixed(1)
      : "0.0";
  const etaMs = typeof stats?.estimatedTimeMs === "number" ? stats.estimatedTimeMs : 0;

  return (
    <div className="metrics-grid">
      <div className="metric-card">
        <div className="metric-label">Daily Quota ({user.tier})</div>
        <div className="metric-value">
          {user.dailyQuotaUsed} / {user.dailyQuotaLimit}
        </div>
        <div className="metric-sub">Giới hạn nộp trong ngày</div>
      </div>

      <div className="metric-card">
        <div className="metric-label">Tổng số Job</div>
        <div className="metric-value">{jobsCount}</div>
        <div className="metric-sub">Hiển thị trên Live Board</div>
      </div>

      <div className="metric-card">
        <div className="metric-label">Điểm trung bình</div>
        <div className="metric-value">{avgScore}</div>
        <div className="metric-sub">Thang điểm 0 – 100</div>
      </div>

      <div className="metric-card">
        <div className="metric-label">ETA ước tính</div>
        <div className="metric-value">{etaMs} ms</div>
        <div className="metric-sub">Sliding window 20 job</div>
      </div>

      <div className="metric-card">
        <div className="metric-label">HTTP Polling (1s)</div>
        <div className="metric-value">{pollCount}</div>
        <div className="metric-sub">Số lượt poll đã gửi</div>
      </div>
    </div>
  );
}

export default MetricsPanel;
