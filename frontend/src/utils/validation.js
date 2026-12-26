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
    errors.fileName = "Vui lòng nhập tên tài liệu hoặc chọn tệp từ máy trước khi bắt đầu.";
  } else if (trimmedName.length > MAX_FILE_NAME_LENGTH) {
    errors.fileName = `Tên tài liệu quá dài (tối đa ${MAX_FILE_NAME_LENGTH} ký tự).`;
  } else {
    const lower = trimmedName.toLowerCase();
    const hasAllowedExt = ALLOWED_EXTENSIONS.some((ext) => lower.endsWith(ext));
    if (!hasAllowedExt) {
      errors.fileName = `Định dạng tệp chưa được hỗ trợ. Vui lòng chọn tệp: ${ALLOWED_EXTENSIONS.join(", ")}.`;
    }
  }

  if (!VALID_JOB_TYPES.includes(jobType)) {
    errors.jobType = "Vui lòng chọn loại phân tích phù hợp với tài liệu của bạn.";
  }

  if (!trimmedContent) {
    errors.rawContent = "Vui lòng tải tệp hoặc dán nội dung tài liệu trước khi bắt đầu.";
  } else if (trimmedContent.length < MIN_CONTENT_LENGTH) {
    errors.rawContent = `Nội dung tài liệu hơi ngắn — vui lòng nhập ít nhất ${MIN_CONTENT_LENGTH} ký tự (hiện có ${trimmedContent.length}).`;
  } else if (trimmedContent.length > MAX_CONTENT_LENGTH) {
    errors.rawContent = `Nội dung vượt quá giới hạn ${MAX_CONTENT_LENGTH.toLocaleString()} ký tự. Vui lòng rút gọn bớt.`;
  }

  return errors;
}

export function formatApiError(err) {
  if (!err) return "Hệ thống đang bận, vui lòng thử lại sau ít phút.";
  switch (err.status) {
    case 400:
      return "Thông tin gửi lên chưa hợp lệ. Vui lòng kiểm tra lại nội dung và thử lại.";
    case 401:
      return "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.";
    case 403:
      return "Bạn không có quyền truy cập hoặc thực hiện thao tác này.";
    case 404:
      return "Không tìm thấy tài liệu yêu cầu. Có thể tài liệu đã bị xóa.";
    case 409:
      return "Tài liệu hiện không ở trạng thái phù hợp để thực hiện thao tác này.";
    case 429:
      return "Bạn đã dùng hết lượt phân tích cho phép trong hôm nay. Vui lòng quay lại vào ngày mai hoặc nâng cấp gói sử dụng.";
    case 504:
      return "Quá trình phân tích mất nhiều thời gian hơn dự kiến. Vui lòng thử lại sau ít phút.";
    default:
      return "Hệ thống đang bận hoặc kết nối gián đoạn, vui lòng thử lại sau.";
  }
}
