const JOB_TYPE_META = [
  { key: "CV_SCORING", label: "CV Scoring" },
  { key: "CONTRACT_AUDIT", label: "Contract Audit" },
  { key: "INVOICE_OCR", label: "Invoice OCR" },
];

function MetricsPanel({ user, jobsCount, activeCount = 0, stats }) {
  const avgScore =
    typeof stats?.overallAverageScore === "number" && stats.overallAverageScore > 0
      ? stats.overallAverageScore.toFixed(1)
      : "—";
  const etaMs = typeof stats?.estimatedTimeMs === "number" ? stats.estimatedTimeMs : 0;
  const etaDisplay = etaMs > 0 ? `${(etaMs / 1000).toFixed(1)}s` : "—";

  const quotaUsed = user.dailyQuotaUsed ?? 0;
  const quotaLimit = user.dailyQuotaLimit ?? 5;
  const quotaPct = Math.min(100, Math.round((quotaUsed / Math.max(quotaLimit, 1)) * 100));

  const countByType = stats?.countByJobType || {};
  const avgByType = stats?.averageScoreByJobType || {};
  const hasTypeBreakdown = JOB_TYPE_META.some((t) => (countByType[t.key] ?? 0) > 0);

  return (
    <div className="metrics-wrapper">
      <div className="metrics-grid">
        <div className="metric-card">
          <div className="metric-top">
            <span className="metric-label">Hạn mức hôm nay</span>
            <span className={`tier-pill tier-${user.tier}`}>{user.tier}</span>
          </div>
          <div className="metric-value">
            {quotaUsed} <span className="metric-denom">/ {quotaLimit}</span>
          </div>
          <div className="quota-bar">
            <div
              className={`quota-bar-fill ${quotaPct >= 90 ? "quota-warn" : ""}`}
              style={{ width: `${quotaPct}%` }}
            />
          </div>
        </div>

        <div className="metric-card">
          <div className="metric-top">
            <span className="metric-label">Tổng tài liệu</span>
          </div>
          <div className="metric-value">{jobsCount}</div>
          <div className="metric-sub">
            {activeCount > 0 ? `${activeCount} tài liệu đang xử lý` : "Tất cả đã cập nhật"}
          </div>
        </div>

        <div className="metric-card">
          <div className="metric-top">
            <span className="metric-label">Điểm AI trung bình</span>
          </div>
          <div className="metric-value">
            {avgScore}
            {avgScore !== "—" && <span className="metric-denom"> / 100</span>}
          </div>
          <div className="metric-sub">Đánh giá chất lượng tài liệu</div>
        </div>

        <div className="metric-card">
          <div className="metric-top">
            <span className="metric-label">Thời gian xử lý TB</span>
          </div>
          <div className="metric-value">{etaDisplay}</div>
          <div className="metric-sub">Ước tính từ các tài liệu gần nhất</div>
        </div>
      </div>

      {hasTypeBreakdown && (
        <div className="type-stats-strip">
          {JOB_TYPE_META.map((t) => {
            const count = countByType[t.key] ?? 0;
            const avg = avgByType[t.key];
            return (
              <div key={t.key} className="type-stat-pill">
                <span className="type-stat-name">{t.label}</span>
                <span className="type-stat-count">{count} job</span>
                <span className="type-stat-avg">
                  TB: {typeof avg === "number" ? `${avg.toFixed(1)}/100` : "—"}
                </span>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}

export default MetricsPanel;
