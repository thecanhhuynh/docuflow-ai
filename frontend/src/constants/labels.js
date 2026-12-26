export const JOB_TYPE_LABELS = {
  CV_SCORING: "Chấm điểm CV",
  CONTRACT_AUDIT: "Rà soát hợp đồng",
  INVOICE_OCR: "Trích xuất hóa đơn",
};

export const JOB_TYPE_OPTIONS = [
  { value: "CV_SCORING", label: JOB_TYPE_LABELS.CV_SCORING },
  { value: "CONTRACT_AUDIT", label: JOB_TYPE_LABELS.CONTRACT_AUDIT },
  { value: "INVOICE_OCR", label: JOB_TYPE_LABELS.INVOICE_OCR },
];

export const STATUS_LABELS = {
  QUEUED: "Đang chờ xử lý",
  EXTRACTING: "Đang đọc tài liệu",
  ANALYZING: "Đang phân tích",
  COMPLETED: "Hoàn tất",
  FAILED: "Xử lý thất bại",
  DEAD_LETTER: "Cần xử lý lại",
};

export const TIER_LABELS = {
  FREE: "Gói Miễn phí",
  PRO: "Gói Nâng cao",
};

export const ROLE_LABELS = {
  USER: "Thành viên",
  ADMIN: "Quản trị viên",
};

export function getJobTypeLabel(type) {
  return JOB_TYPE_LABELS[type] || "Tài liệu khác";
}

export function getStatusLabel(status) {
  return STATUS_LABELS[status] || "Đang cập nhật";
}

export function getTierLabel(tier) {
  return TIER_LABELS[tier] || "Gói Tiêu chuẩn";
}

export function getRoleLabel(role) {
  return ROLE_LABELS[role] || "Thành viên";
}

export function getScoreRating(score) {
  if (typeof score !== "number") return "";
  if (score >= 85) return "Xuất sắc";
  if (score >= 70) return "Tốt";
  if (score >= 50) return "Khá";
  return "Cần cải thiện";
}

export function formatShortDateTime(iso) {
  if (!iso) return "—";
  try {
    return new Date(iso).toLocaleString("vi-VN", {
      hour: "2-digit",
      minute: "2-digit",
      day: "2-digit",
      month: "2-digit",
    });
  } catch {
    return "—";
  }
}

export function formatFullDateTime(iso) {
  if (!iso) return "—";
  try {
    return new Date(iso).toLocaleString("vi-VN");
  } catch {
    return "—";
  }
}

export function formatDuration(ms) {
  if (ms == null || ms <= 0) return "—";
  return `${(ms / 1000).toFixed(1)} giây`;
}
