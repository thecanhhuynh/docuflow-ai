import { useRef, useState } from "react";

const JOB_TYPES = [
  { value: "CV_SCORING", label: "Chấm điểm CV (CV Scoring)" },
  { value: "CONTRACT_AUDIT", label: "Kiểm tra Hợp đồng (Contract Audit)" },
  { value: "INVOICE_OCR", label: "Trích xuất Hóa đơn (Invoice OCR)" },
];

const TEMPLATES = [
  {
    label: "CV mẫu",
    jobType: "CV_SCORING",
    fileName: "cv_backend_engineer.pdf",
    rawContent:
      "Senior Java Backend Engineer with 5 years of experience in Spring Boot, Microservices, MySQL, RabbitMQ, Docker, and ReactJS. Led high-throughput API optimization reducing latency by 80%.",
  },
  {
    label: "Hợp đồng mẫu",
    jobType: "CONTRACT_AUDIT",
    fileName: "service_agreement_2026.docx",
    rawContent:
      "Service Level Agreement between Party A and Party B. Payment terms: Net 30 days. Confidentiality clause applies for 3 years. Termination requires 30 days written notice. Liability capped at contract value.",
  },
  {
    label: "Hóa đơn mẫu",
    jobType: "INVOICE_OCR",
    fileName: "invoice_cloud_2026_04.pdf",
    rawContent:
      "Invoice #INV-2026-0412. Vendor: CloudCore Services Ltd. Items: Dedicated Kubernetes Cluster $420.00, Managed MySQL $180.00. Subtotal: $600.00. VAT (10%): $60.00. Total Due: $660.00.",
  },
];

const MAX_CONTENT_LEN = 50_000;

function UploadForm({ onSubmit, submitting }) {
  const [fileName, setFileName] = useState("");
  const [jobType, setJobType] = useState("CV_SCORING");
  const [rawContent, setRawContent] = useState("");
  const [localError, setLocalError] = useState(null);
  const [uploadNotice, setUploadNotice] = useState(null);
  const fileInputRef = useRef(null);

  const handleFileChange = (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setLocalError(null);
    setUploadNotice(null);
    setFileName(file.name);

    const ext = file.name.slice(file.name.lastIndexOf(".")).toLowerCase();
    if ([".txt", ".md", ".json"].includes(ext)) {
      const reader = new FileReader();
      reader.onload = () => {
        const text = typeof reader.result === "string" ? reader.result : "";
        setRawContent(text.slice(0, MAX_CONTENT_LEN));
        setUploadNotice(`Đã đọc nội dung từ ${file.name}`);
      };
      reader.readAsText(file);
    } else {
      setUploadNotice(`Đã chọn ${file.name}. Vui lòng dán nội dung văn bản vào ô bên dưới để AI phân tích.`);
    }
    e.target.value = "";
  };

  const applyTemplate = (tpl) => {
    setFileName(tpl.fileName);
    setJobType(tpl.jobType);
    setRawContent(tpl.rawContent);
    setLocalError(null);
    setUploadNotice(null);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLocalError(null);
    setUploadNotice(null);

    const trimmedName = fileName.trim();
    const trimmedContent = rawContent.trim();

    if (!trimmedName) {
      setLocalError("Vui lòng nhập hoặc chọn tên tài liệu.");
      return;
    }
    if (trimmedContent.length < 20) {
      setLocalError("Nội dung tài liệu phải có tối thiểu 20 ký tự.");
      return;
    }
    if (trimmedContent.length > MAX_CONTENT_LEN) {
      setLocalError("Nội dung tài liệu không được vượt quá 50,000 ký tự.");
      return;
    }

    try {
      await onSubmit({
        fileName: trimmedName,
        rawContent: trimmedContent,
        jobType,
      });
      setFileName("");
      setRawContent("");
    } catch (err) {
      setLocalError(err.message);
    }
  };

  return (
    <aside className="panel upload-panel">
      <div className="panel-heading">
        <h2>Nộp tài liệu mới</h2>
        <p className="panel-subtitle">Tải tệp văn bản hoặc dán nội dung để AI phân tích tức thì.</p>
      </div>

      <div className="template-chips">
        <span className="template-label">Điền nhanh:</span>
        {TEMPLATES.map((tpl) => (
          <button
            key={tpl.jobType}
            type="button"
            className="chip-btn"
            onClick={() => applyTemplate(tpl)}
          >
            {tpl.label}
          </button>
        ))}
      </div>

      {localError && <div className="alert-error">{localError}</div>}
      {uploadNotice && <div className="alert-info">{uploadNotice}</div>}

      <form onSubmit={handleSubmit}>
        <div className="form-group">
          <div className="dropzone" onClick={() => fileInputRef.current?.click()}>
            <input
              ref={fileInputRef}
              type="file"
              accept=".txt,.md,.json,.pdf,.docx"
              onChange={handleFileChange}
              hidden
            />
            <span className="dropzone-title">Chọn tệp từ máy tính</span>
            <span className="dropzone-hint">Hỗ trợ .txt, .md, .json (tự đọc nội dung) hoặc .pdf, .docx</span>
          </div>
        </div>

        <div className="form-group">
          <label htmlFor="fileName">Tên tài liệu</label>
          <input
            id="fileName"
            type="text"
            value={fileName}
            onChange={(e) => setFileName(e.target.value)}
            placeholder="vd: cv_nguyen_van_a.pdf"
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
          <div className="label-row">
            <label htmlFor="rawContent">Nội dung tài liệu</label>
            <span className={`char-count ${rawContent.length > MAX_CONTENT_LEN ? "char-over" : ""}`}>
              {rawContent.length.toLocaleString()} / {MAX_CONTENT_LEN.toLocaleString()}
            </span>
          </div>
          <textarea
            id="rawContent"
            value={rawContent}
            onChange={(e) => setRawContent(e.target.value)}
            placeholder="Dán nội dung CV, hợp đồng hoặc hóa đơn cần phân tích..."
          />
        </div>

        <button type="submit" className="btn btn-primary btn-block" disabled={submitting}>
          {submitting ? "Đang gửi vào hàng đợi..." : "Phân tích tài liệu"}
        </button>
      </form>
    </aside>
  );
}

export default UploadForm;
