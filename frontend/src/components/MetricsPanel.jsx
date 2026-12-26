import {
  formatDuration,
  getTierLabel,
  JOB_TYPE_OPTIONS,
} from "../constants/labels.js";

function MetricsPanel({ user, jobsCount, activeCount = 0, stats }) {
  const avgScore =
    typeof stats?.overallAverageScore === "number" && stats.overallAverageScore > 0
      ? stats.overallAverageScore.toFixed(1)
      : "—";
  const etaDisplay = formatDuration(stats?.estimatedTimeMs);

  const quotaUsed = user.dailyQuotaUsed ?? 0;
  const quotaLimit = user.dailyQuotaLimit ?? 5;
  const quotaPct = Math.min(100, Math.round((quotaUsed / Math.max(quotaLimit, 1)) * 100));

  const countByType = stats?.countByJobType || {};
  const avgByType = stats?.averageScoreByJobType || {};
  const hasTypeBreakdown = JOB_TYPE_OPTIONS.some((t) => (countByType[t.value] ?? 0) > 0);

  return (
    <div className="metrics-wrapper">
      <div className="metrics-grid">
        <div className="metric-card">
          <div className="metric-top">
            <span className="metric-label">Lượt sử dụng hôm nay</span>
            <span className={`tier-pill tier-${user.tier}`}>{getTierLabel(user.tier)}</span>
          </div>
          <div className="metric-value">
            {quotaUsed} <span className="metric-denom">/ {quotaLimit} lượt</span>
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
            <span className="metric-label">Tổng số tài liệu</span>
          </div>
          <div className="metric-value">{jobsCount}</div>
          <div className="metric-sub">
            {activeCount > 0 ? `${activeCount} tài liệu đang phân tích` : "Tất cả đã cập nhật"}
          </div>
        </div>

        <div className="metric-card">
          <div className="metric-top">
            <span className="metric-label">Điểm đánh giá trung bình</span>
          </div>
          <div className="metric-value">
            {avgScore}
            {avgScore !== "—" && <span className="metric-denom"> / 100</span>}
          </div>
          <div className="metric-sub">Chất lượng chung của các tài liệu</div>
        </div>

        <div className="metric-card">
          <div className="metric-top">
            <span className="metric-label">Thời gian xử lý trung bình</span>
          </div>
          <div className="metric-value">{etaDisplay}</div>
          <div className="metric-sub">Ước tính cho mỗi tài liệu mới</div>
        </div>
      </div>

      {hasTypeBreakdown && (
        <div className="type-stats-strip">
          {JOB_TYPE_OPTIONS.map((t) => {
            const count = countByType[t.value] ?? 0;
            const avg = avgByType[t.value];
            return (
              <div key={t.value} className="type-stat-pill">
                <span className="type-stat-name">{t.label}</span>
                <span className="type-stat-count">{count} tài liệu</span>
                <span className="type-stat-avg">
                  Điểm TB: {typeof avg === "number" ? `${avg.toFixed(1)}/100` : "—"}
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
