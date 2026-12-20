import { useState } from "react";

const JOB_TYPES = [
  { value: "CV_SCORING", label: "CV Scoring (~1.5s)" },
  { value: "CONTRACT_AUDIT", label: "Contract Audit (~2.5s)" },
  { value: "INVOICE_OCR", label: "Invoice OCR (~2.0s)" },
];

function UploadForm({ onSubmit, onGenerateSamples, submitting }) {
  const [fileName, setFileName] = useState("resume_java_backend.pdf");
  const [jobType, setJobType] = useState("CV_SCORING");
  const [rawContent, setRawContent] = useState(
    "Senior Java Spring Boot developer with 4 years of experience in Microservices, MySQL, Docker, ReactJS and RabbitMQ."
  );
  const [localError, setLocalError] = useState(null);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLocalError(null);
    if (!fileName.trim()) {
      setLocalError("Tên file không được để trống.");
      return;
    }
    if (rawContent.trim().length < 20) {
      setLocalError("Nội dung tài liệu phải có tối thiểu 20 ký tự.");
      return;
    }
    try {
      await onSubmit({ fileName: fileName.trim(), rawContent: rawContent.trim(), jobType });
    } catch (err) {
      setLocalError(err.message);
    }
  };

  return (
    <div className="panel">
      <h2>Nộp tài liệu mới</h2>
      {localError && <div className="alert-error">{localError}</div>}

      <form onSubmit={handleSubmit}>
        <div className="form-group">
          <label htmlFor="fileName">Tên tài liệu (.pdf, .docx, .txt, .md, .json)</label>
          <input
            id="fileName"
            type="text"
            value={fileName}
            onChange={(e) => setFileName(e.target.value)}
            placeholder="vd: my_cv.pdf"
          />
        </div>

        <div className="form-group">
          <label htmlFor="jobType">Loại phân tích AI</label>
          <select
            id="jobType"
            value={jobType}
            onChange={(e) => setJobType(e.target.value)}
          >
            {JOB_TYPES.map((t) => (
              <option key={t.value} value={t.value}>
                {t.label}
              </option>
            ))}
          </select>
        </div>

        <div className="form-group">
          <label htmlFor="rawContent">Nội dung tài liệu (20 – 50,000 ký tự)</label>
          <textarea
            id="rawContent"
            value={rawContent}
            onChange={(e) => setRawContent(e.target.value)}
            placeholder="Dán nội dung CV, hợp đồng hoặc hóa đơn vào đây..."
          />
        </div>

        <div className="form-actions">
          <button type="submit" className="btn btn-primary" disabled={submitting}>
            {submitting ? "Đang xử lý AI..." : "Nộp tài liệu (Sync)"}
          </button>
          <button
            type="button"
            className="btn btn-secondary"
            disabled={submitting}
            onClick={() => onGenerateSamples(5)}
          >
            Tạo nhanh 5 Job mẫu
          </button>
        </div>
      </form>
    </div>
  );
}

export default UploadForm;
