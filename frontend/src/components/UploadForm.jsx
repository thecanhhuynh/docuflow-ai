import { useRef, useState } from "react";
import { JOB_TYPE_OPTIONS } from "../constants/labels.js";
import {
  ALLOWED_EXTENSIONS,
  MAX_CONTENT_LENGTH,
  validateCreateJob,
} from "../utils/validation.js";

const TEMPLATES = [
  {
    label: "CV mẫu",
    jobType: "CV_SCORING",
    fileName: "cv_ky_su_phan_mem.pdf",
    rawContent:
      "Senior Java Backend Engineer with 5 years of experience in Spring Boot, Microservices, MySQL, RabbitMQ, Docker, and ReactJS. Led high-throughput API optimization reducing latency by 80%.",
  },
  {
    label: "Hợp đồng mẫu",
    jobType: "CONTRACT_AUDIT",
    fileName: "hop_dong_dich_vu_2026.docx",
    rawContent:
      "Service Level Agreement between Party A and Party B. Payment terms: Net 30 days. Confidentiality clause applies for 3 years. Termination requires 30 days written notice. Liability capped at contract value.",
  },
  {
    label: "Hóa đơn mẫu",
    jobType: "INVOICE_OCR",
    fileName: "hoa_don_thang_04_2026.pdf",
    rawContent:
      "Invoice #INV-2026-0412. Vendor: CloudCore Services Ltd. Items: Dedicated Kubernetes Cluster $420.00, Managed MySQL $180.00. Subtotal: $600.00. VAT (10%): $60.00. Total Due: $660.00.",
  },
];

function UploadForm({ onSubmit, submitting, quotaExceeded = false, fileNameInputRef }) {
  const [fileName, setFileName] = useState("");
  const [jobType, setJobType] = useState("CV_SCORING");
  const [rawContent, setRawContent] = useState("");
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState(null);
  const [uploadNotice, setUploadNotice] = useState(null);
  const fileInputRef = useRef(null);

  const clearFieldError = (field) => {
    setFieldErrors((prev) => {
      if (!prev[field]) return prev;
      const next = { ...prev };
      delete next[field];
      return next;
    });
  };

  const handleFileChange = (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setSubmitError(null);
    setUploadNotice(null);
    setFileName(file.name);
    clearFieldError("fileName");

    const lower = file.name.toLowerCase();
    const isSupported = ALLOWED_EXTENSIONS.some((ext) => lower.endsWith(ext));
    if (!isSupported) {
      setFieldErrors((prev) => ({
        ...prev,
        fileName: `Định dạng tệp chưa được hỗ trợ. Vui lòng chọn tệp: ${ALLOWED_EXTENSIONS.join(", ")}.`,
      }));
      e.target.value = "";
      return;
    }

    if ([".txt", ".md", ".json"].some((ext) => lower.endsWith(ext))) {
      const reader = new FileReader();
      reader.onload = () => {
        const text = typeof reader.result === "string" ? reader.result : "";
        setRawContent(text.slice(0, MAX_CONTENT_LENGTH));
        clearFieldError("rawContent");
        setUploadNotice(`Đã nạp nội dung từ tệp "${file.name}".`);
      };
      reader.readAsText(file);
    } else {
      setUploadNotice(
        `Đã chọn tệp "${file.name}". Vui lòng dán nội dung văn bản vào ô bên dưới để bắt đầu phân tích.`
      );
    }
    e.target.value = "";
  };

  const applyTemplate = (tpl) => {
    setFileName(tpl.fileName);
    setJobType(tpl.jobType);
    setRawContent(tpl.rawContent);
    setFieldErrors({});
    setSubmitError(null);
    setUploadNotice(null);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitError(null);
    setUploadNotice(null);

    const errors = validateCreateJob({ fileName, rawContent, jobType });
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }

    setFieldErrors({});
    try {
      await onSubmit({
        fileName: fileName.trim(),
        rawContent: rawContent.trim(),
        jobType,
      });
      setFileName("");
      setRawContent("");
    } catch (err) {
      setSubmitError(err.message);
    }
  };

  return (
    <aside className="panel upload-panel">
      <div className="panel-heading">
        <h2>Gửi tài liệu phân tích</h2>
        <p className="panel-subtitle">Tải tệp từ máy hoặc dán nội dung để nhận báo cáo đánh giá.</p>
      </div>

      {quotaExceeded && (
        <div className="alert-warn">
          Bạn đã dùng hết lượt phân tích cho phép trong hôm nay. Lượt sử dụng sẽ tự động làm mới vào ngày mai.
        </div>
      )}

      <div className="template-chips">
        <span className="template-label">Thử nhanh:</span>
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

      {submitError && <div className="alert-error">{submitError}</div>}
      {uploadNotice && <div className="alert-info">{uploadNotice}</div>}

      <form onSubmit={handleSubmit} noValidate>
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
            <span className="dropzone-hint">
              Tự động đọc tệp văn bản (.txt, .md) hoặc chọn tên tệp .pdf, .docx
            </span>
          </div>
        </div>

        <div className="form-group">
          <label htmlFor="fileName">Tên tài liệu</label>
          <input
            ref={fileNameInputRef}
            id="fileName"
            type="text"
            className={fieldErrors.fileName ? "input-error" : ""}
            value={fileName}
            onChange={(e) => {
              setFileName(e.target.value);
              clearFieldError("fileName");
            }}
            placeholder="Ví dụ: cv_nguyen_van_a.pdf"
          />
          {fieldErrors.fileName && <div className="field-error">{fieldErrors.fileName}</div>}
        </div>

        <div className="form-group">
          <label htmlFor="jobType">Mục đích phân tích</label>
          <select
            id="jobType"
            className={fieldErrors.jobType ? "input-error" : ""}
            value={jobType}
            onChange={(e) => {
              setJobType(e.target.value);
              clearFieldError("jobType");
            }}
          >
            {JOB_TYPE_OPTIONS.map((t) => (
              <option key={t.value} value={t.value}>
                {t.label}
              </option>
            ))}
          </select>
          {fieldErrors.jobType && <div className="field-error">{fieldErrors.jobType}</div>}
        </div>

        <div className="form-group">
          <div className="label-row">
            <label htmlFor="rawContent">Nội dung tài liệu</label>
            <span className={`char-count ${rawContent.length > MAX_CONTENT_LENGTH ? "char-over" : ""}`}>
              {rawContent.length.toLocaleString()} / {MAX_CONTENT_LENGTH.toLocaleString()} ký tự
            </span>
          </div>
          <textarea
            id="rawContent"
            className={fieldErrors.rawContent ? "input-error" : ""}
            value={rawContent}
            onChange={(e) => {
              setRawContent(e.target.value);
              clearFieldError("rawContent");
            }}
            placeholder="Dán nội dung CV, hợp đồng hoặc hóa đơn tại đây (tối thiểu 20 ký tự)..."
          />
          {fieldErrors.rawContent && <div className="field-error">{fieldErrors.rawContent}</div>}
        </div>

        <button
          type="submit"
          className="btn btn-primary btn-block"
          disabled={submitting || quotaExceeded}
        >
          {submitting
            ? "Đang gửi tài liệu..."
            : quotaExceeded
              ? "Đã hết lượt sử dụng hôm nay"
              : "Bắt đầu phân tích"}
        </button>
      </form>
    </aside>
  );
}

export default UploadForm;
