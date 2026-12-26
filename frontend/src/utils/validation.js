export const ALLOWED_EXTENSIONS = [".txt", ".pdf", ".docx", ".md", ".json"];
export const MAX_FILE_NAME_LENGTH = 255;
export const MIN_CONTENT_LENGTH = 20;
export const MAX_CONTENT_LENGTH = 50_000;
export const VALID_JOB_TYPES = ["CV_SCORING", "CONTRACT_AUDIT", "INVOICE_OCR"];

export function validateCreateJob({ fileName, rawContent, jobType }) {
  const errors = {};
  const trimmedName = (fileName || "").trim();
  const trimmedContent = (rawContent || "").trim();

  if (!trimmedName) {
    errors.fileName = "Tên tài liệu không được để trống.";
  } else if (trimmedName.length > MAX_FILE_NAME_LENGTH) {
    errors.fileName = `Tên tài liệu không được vượt quá ${MAX_FILE_NAME_LENGTH} ký tự.`;
  } else {
    const lower = trimmedName.toLowerCase();
    const hasAllowedExt = ALLOWED_EXTENSIONS.some((ext) => lower.endsWith(ext));
    if (!hasAllowedExt) {
      errors.fileName = `Định dạng không hợp lệ. Chỉ chấp nhận: ${ALLOWED_EXTENSIONS.join(", ")}.`;
    }
  }

  if (!VALID_JOB_TYPES.includes(jobType)) {
    errors.jobType = "Vui lòng chọn loại phân tích hợp lệ.";
  }

  if (!trimmedContent) {
    errors.rawContent = "Nội dung tài liệu không được để trống.";
  } else if (trimmedContent.length < MIN_CONTENT_LENGTH) {
    errors.rawContent = `Nội dung tài liệu cần tối thiểu ${MIN_CONTENT_LENGTH} ký tự (hiện có ${trimmedContent.length}).`;
  } else if (trimmedContent.length > MAX_CONTENT_LENGTH) {
    errors.rawContent = `Nội dung tài liệu không được vượt quá ${MAX_CONTENT_LENGTH.toLocaleString()} ký tự.`;
  }

  return errors;
}

export function formatApiError(err) {
  if (!err) return "Đã xảy ra lỗi không xác định.";
  switch (err.status) {
    case 400:
      return err.message || "Dữ liệu đầu vào không hợp lệ. Vui lòng kiểm tra lại.";
    case 401:
      return "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.";
    case 403:
      return "Bạn không có quyền thực hiện thao tác này (403 Forbidden).";
    case 404:
      return err.message || "Không tìm thấy tài nguyên yêu cầu (404 Not Found).";
    case 409:
      return err.message || "Trạng thái job không hợp lệ để thực hiện thao tác này (409 Conflict).";
    case 429:
      return `Đã vượt giới hạn lượt nộp hôm nay (${err.message || "Quota Exceeded"}). Vui lòng thử lại vào ngày mai hoặc nâng cấp PRO.`;
    case 504:
      return "Hệ thống AI phản hồi quá thời gian chờ (504 Timeout). Vui lòng thử lại.";
    default:
      return err.message || "Không thể kết nối máy chủ. Vui lòng thử lại.";
  }
}
