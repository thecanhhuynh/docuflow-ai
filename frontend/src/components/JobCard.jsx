import {memo, useEffect, useRef} from "react";

function JobCard({ job, onViewReport, onDelete }) {
  const badgeRef = useRef(null);
  const renderCount = useRef(0);

  useEffect(() =>{
      renderCount.current += 1;
      if (badgeRef.current){
          badgeRef.current.textContent = `renders: ${renderCount.current}`;
      }
  });
    return (
    <div className="job-card">
      <div className="job-card-top">
        <div className="job-filename">{job.fileName}</div>
          <span ref={badgeRef} className="render-badge">renders: 1</span>
      </div>

      <div className="job-tags">
        <span className="badge">{job.jobType}</span>
        <span className={`badge badge-${job.status}`}>{job.status}</span>
      </div>

      <div className="progress-wrap">
        <div className="progress-track">
          <div className="progress-fill" style={{ width: `${job.progress ?? 0}%` }} />
        </div>
        <span className="progress-text">{job.progress ?? 0}%</span>
      </div>

      <div className="job-card-footer">
        <span className="job-score">
          {job.report ? `Score: ${job.report.score}/100` : "Chưa có điểm"}
        </span>

        <div className="job-card-actions">
          {job.report && (
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => onViewReport(job)}
            >
              Báo cáo
            </button>
          )}
          <button
            type="button"
            className="btn btn-danger btn-sm"
            onClick={() => onDelete(job.id)}
          >
            Xóa
          </button>
        </div>
      </div>
    </div>
  );
}

export default memo(JobCard);
